package de.apollon.server.monitor;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Nationen;
import de.apollon.domain.monitor.Laufleiste;
import de.apollon.domain.monitor.Monitoransicht;
import de.apollon.domain.monitor.Platzverlauf;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.finale.Finalmatch;
import de.apollon.server.finale.FinalmatchRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.turnier.Durchgang;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import de.apollon.domain.mannschaft.Mannschaftswertung;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Live-Anzeige für Beamer oder Fernseher (ersetzt Apollon Monitor, 07 Phase C). Liefert die Ansicht, die der Monitor
 * zeigt, den Vorlauf mit dem Scheibenplan und die Zwischenstände. Die Zeit kommt vom Laptop, nicht vom Fernseher.
 */
@Service
@Transactional(readOnly = true)
public class MonitorService {

    /**
     * @param trend             Positionswechsel seit der vorherigen vollständigen Passe (07 C2), null = kein Zeichen
     * @param plaetzeVeraendert um wie viele Plätze
     * @param vorlaeufig        true, solange ein Ergebnis noch nicht amtlich ist (07 D1 Punkt 6)
     */
    public record Zeile(Integer platz, String name, String verein, int ringe, int zaehler1, int zaehler2,
                        List<Integer> distanzen, boolean vollstaendig, int zaehler3,
                        Platzverlauf.Trend trend, int plaetzeVeraendert, String nation, String flagge,
                        boolean vorlaeufig, String rekord) {
    }

    /** @param nummer Nummer der Klasse, damit ein Handy mit ?klasse=3 nur seine Klasse zeigt (07 D5) */
    public record KlassenTabelle(String klasse, List<Zeile> zeilen, int nummer) {
    }

    /** Eine Zeile im Vorlauf: wer wo schießt, alphabetisch. */
    public record VorlaufZeile(String name, String verein, String klasse, Integer scheibe, Character position,
                               String nation, String flagge) {
    }

    /**
     * @param ansicht    was der Monitor zeigen soll
     * @param serverzeit Uhrzeit des Laptops, danach rechnet der Countdown
     * @param startgruppe die Startgruppe, um die es geht (gewählt oder die laufende)
     * @param startzeit  Beginn dieser Startgruppe oder null
     * @param tempo      Laufgeschwindigkeit in Pixel je Sekunde (C3)
     * @param laufleiste Texte der Laufleiste (C4): laufende Finals, Meldung des Büros, nächste Startgruppe. Leer = ausblenden
     * @param schiessleitung LINKS oder RECHTS, der Vorlauf zeigt die Seite der Schießleitung (09 K6), sonst null
     */
    public record Monitor(String turnier, Integer durchgang, int durchgaenge, String zaehler1, String zaehler2,
                          long erfasst, long gesamt, List<KlassenTabelle> klassen, String zaehler3,
                          Monitoransicht ansicht, LocalDateTime serverzeit, int startgruppe, String startgruppeTitel,
                          LocalDateTime startzeit, List<VorlaufZeile> vorlauf, String meldung, int tempo,
                          List<String> laufleiste, String schiessleitung) {

        /** Derselbe Stand ohne die Uhrzeit. Danach entscheidet der Strom, ob er etwas schicken muss. */
        public Monitor ohneZeit() {
            return new Monitor(turnier, durchgang, durchgaenge, zaehler1, zaehler2, erfasst, gesamt, klassen, zaehler3,
                    ansicht, null, startgruppe, startgruppeTitel, startzeit, vorlauf, meldung, tempo, laufleiste,
                    schiessleitung);
        }
    }

    private final TurnierRepository turniere;
    private final Auswertung auswertung;
    private final FinalmatchRepository finalmatches;
    private final de.apollon.server.finale.FinaleService finale;
    private final de.apollon.server.rekord.RekordpruefungService rekordpruefung;
    private final de.apollon.server.teilnehmer.MannschaftRepository mannschaften;
    /** Bei „Nur Summen“: die letzten beiden verschiedenen Platzlisten je Monitor und Startgruppe (07 C2.4). */
    private final Map<String, Verlauf> gedaechtnis = new ConcurrentHashMap<>();

    /** Teilnehmer-ID zu Platz, vorher und jetzt. */
    private record Verlauf(Map<Long, Integer> vorher, Map<Long, Integer> jetzt) {
    }

    public MonitorService(TurnierRepository turniere, Auswertung auswertung, FinalmatchRepository finalmatches,
                          de.apollon.server.finale.FinaleService finale,
                          de.apollon.server.rekord.RekordpruefungService rekordpruefung,
                          de.apollon.server.teilnehmer.MannschaftRepository mannschaften) {
        this.mannschaften = mannschaften;
        this.rekordpruefung = rekordpruefung;
        this.finale = finale;
        this.turniere = turniere;
        this.auswertung = auswertung;
        this.finalmatches = finalmatches;
    }

    public Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }

    /**
     * Stand für den Monitor.
     *
     * @param durchgang null = alle Startgruppen, der Vorlauf zeigt dann die laufende
     */
    public Monitor monitor(long turnierId, Integer durchgang) {
        Turnier t = turnier(turnierId);
        Map<Long, Auswertung.Stand> alle = auswertung.staende(turnierId);
        Map<Long, Auswertung.Stand> staende = new HashMap<>(alle);
        if (durchgang != null) staende.values().removeIf(s -> s.teilnehmer().getDurchgang() != durchgang);
        int gruppe = durchgang != null ? durchgang : laufendeStartgruppe(t, alle);
        List<Auswertung.Stand> inGruppe = alle.values().stream().filter(s -> s.teilnehmer().getDurchgang() == gruppe).toList();

        Map<Klasse, List<Auswertung.Rang>> ranglisten = new java.util.LinkedHashMap<>();
        // Reines Mannschaftsturnier (07 H2): keine Einzelplätze, die Tabellen zeigen Mannschaften
        if (!t.isNurMannschaften()) for (Klasse k : t.getKlassen()) ranglisten.put(k, auswertung.rangliste(t, k, staende, false));
        Map<Long, Integer> jetzt = plaetze(ranglisten);
        Map<Long, Platzverlauf.Wechsel> wechsel = Platzverlauf.vergleiche(
                vorherigePlaetze(t, staende, inGruppe, jetzt, turnierId + "|" + durchgang + "|" + gruppe), jetzt);

        List<KlassenTabelle> klassen = new ArrayList<>();
        // 07 F2: Rekord nur bei vollständigem Ergebnis, Zwischenstände zeigen keinen „Rekord möglich“
        var rekorde = rekordpruefung.pruefer(t);
        // Nur das beste Ergebnis im ganzen Turnier trägt das Kürzel (04 Nr. 82)
        var beste = rekorde == null ? null : rekorde.beste(alle.values());
        ranglisten.forEach((k, rangliste) -> {
            List<Zeile> zeilen = rangliste.stream().map(r -> {
                Ergebnis s = r.stand().summe();
                Platzverlauf.Wechsel w = wechsel.get(r.stand().teilnehmer().getId());
                return new Zeile(r.platzierung().platz(), r.stand().teilnehmer().anzeigename(),
                        r.stand().teilnehmer().vereinsname(), s.ringe(), s.zaehler1(), s.zaehler2(),
                        (r.stand().begonnen() ? r.stand().alleDurchgaenge() : List.<Ergebnis>of()).stream().map(Ergebnis::ringe).toList(), r.stand().vollstaendig(), s.zaehler3(),
                        w == null ? null : w.trend(), w == null ? 0 : w.plaetze(),
                        t.nation(r.stand().teilnehmer()), Nationen.flagge(t.nation(r.stand().teilnehmer())),
                        r.stand().vorlaeufig(), rekord(rekorde, beste, r.stand()));
            }).toList();
            // Klassen ohne jedes Ergebnis (z. B. die erst am nächsten Tag schießen) nicht anzeigen
            if (zeilen.stream().anyMatch(z -> !z.distanzen().isEmpty())) klassen.add(new KlassenTabelle(k.getName(), zeilen, k.getNummer()));
        });
        if (t.isNurMannschaften()) klassen.addAll(mannschaftstabellen(t, staende));
        long gesamt = staende.values().stream().mapToLong(Auswertung.Stand::soll).sum();
        long erfasst = staende.values().stream().mapToLong(s -> s.distanzen().size()).sum();

        boolean hatErgebnis = inGruppe.stream().anyMatch(Auswertung.Stand::begonnen);
        Set<Klasse> klassenDerGruppe = inGruppe.stream().map(s -> s.teilnehmer().getKlasse()).collect(Collectors.toSet());
        boolean fertig = inGruppe.stream().allMatch(Auswertung.Stand::vollstaendig);
        Monitoransicht ansicht = Monitoransicht.ermittle(t.getMonitorAnsicht(), hatErgebnis, zeigeFinale(turnierId, klassenDerGruppe, fertig));
        Durchgang d = t.getDurchgangsplan().stream().filter(x -> x.getNummer() == gruppe).findFirst().orElse(null);
        List<VorlaufZeile> vorlauf = inGruppe.stream().map(Auswertung.Stand::teilnehmer)
                .sorted(Comparator.comparing((Teilnehmer x) -> x.nachname().toLowerCase())
                        .thenComparing(x -> x.vorname().toLowerCase()))
                .map(x -> new VorlaufZeile(x.anzeigename(), x.vereinsname(), x.getKlasse().getName(),
                        x.getScheibe(), x.getPosition(),
                        t.nation(x), Nationen.flagge(t.nation(x)))).toList();
        return new Monitor(t.getName(), durchgang, t.getDurchgaenge(), t.gleichstand().bezeichnung(1),
                t.gleichstand().bezeichnung(2), erfasst, gesamt, klassen, t.gleichstand().bezeichnung(3),
                ansicht, LocalDateTime.now().withNano(0), gruppe, d == null ? gruppe + ". Startgruppe" : d.getTitel(),
                d == null ? null : d.getStartzeit(), vorlauf, t.getMonitorMeldung(), t.getMonitorTempo(),
                laufleiste(t, gruppe, durchgang == null ? null : klassenDerGruppe), t.schiessleitung().sortiert() ? t.schiessleitung().name() : null);
    }

    /**
     * Zwischenstand der Mannschaften je Klasse (07 H2). Es zählen die besten Ergebnisse derer, die schon begonnen haben.
     * An der Stelle des Vereins stehen die Schützen, denn die Mannschaft heißt meist wie ihr Verein.
     */
    private List<KlassenTabelle> mannschaftstabellen(Turnier t, Map<Long, Auswertung.Stand> staende) {
        record Team(de.apollon.server.teilnehmer.Mannschaft m, List<Auswertung.Stand> mitglieder, Ergebnis summe) {
        }
        Map<Klasse, List<Team>> jeKlasse = new java.util.LinkedHashMap<>();
        t.getKlassen().forEach(k -> jeKlasse.put(k, new ArrayList<>()));
        for (var m : mannschaften.alleImTurnier(t.getId())) {
            if (m.isAutomatisch()) continue;
            List<Auswertung.Stand> mitglieder = m.getMitglieder().stream().filter(x -> !x.isAbmeldungMannschaft())
                    .map(x -> staende.get(x.getId())).filter(java.util.Objects::nonNull).toList();
            if (mitglieder.isEmpty()) continue;
            Ergebnis summe = Mannschaftswertung.zwischenstand(mitglieder.stream().map(s -> new Mannschaftswertung.Mitglied(
                    String.valueOf(s.teilnehmer().getId()), s.begonnen() && !s.beanstandet() ? s.summe() : null)).toList(),
                    t.mannschaftsregel(), t.gleichstand());
            jeKlasse.computeIfAbsent(m.getKlasse(), k -> new ArrayList<>()).add(new Team(m, mitglieder, summe));
        }
        List<KlassenTabelle> out = new ArrayList<>();
        jeKlasse.forEach((k, teams) -> {
            if (teams.stream().allMatch(x -> x.summe() == null)) return;
            Map<String, Team> nachId = teams.stream().collect(Collectors.toMap(x -> String.valueOf(x.m().getId()), x -> x));
            List<Zeile> zeilen = de.apollon.domain.wertung.Rangliste.berechne(t.gleichstand(), teams.stream()
                    .map(x -> new de.apollon.domain.wertung.Wertungseintrag(String.valueOf(x.m().getId()), x.summe(), 0, 0)).toList())
                    .stream().map(p -> {
                        Team x = nachId.get(p.eintrag().id());
                        Ergebnis s = x.summe() == null ? Ergebnis.NULL : x.summe();
                        return new Zeile(p.platz(), x.m().getName(), x.mitglieder().stream().map(y -> y.teilnehmer().anzeigename())
                                .collect(Collectors.joining(", ")), s.ringe(), s.zaehler1(), s.zaehler2(), List.of(),
                                !x.mitglieder().isEmpty() && x.mitglieder().stream().allMatch(Auswertung.Stand::vollstaendig),
                                s.zaehler3(), null, 0, null, null,
                                x.mitglieder().stream().anyMatch(Auswertung.Stand::vorlaeufig), null);
                    }).toList();
            out.add(new KlassenTabelle(t.regeln().mannschaftsname(t.runde(), k.kennung(), k.getName()), zeilen, k.getNummer()));
        });
        return out;
    }

    private static String rekord(de.apollon.server.rekord.RekordpruefungService.Pruefer rekorde,
                                 Map<de.apollon.domain.rekord.Rekord.Schluessel, Integer> beste, Auswertung.Stand s) {
        var treffer = rekorde == null ? null : rekorde.einzel(s);
        return treffer == null ? null : treffer.kuerzel(s.nurEigene().summe().ringe(), beste);
    }

    /**
     * Laufleiste (07 C4): laufende Finals, die Meldung des Büros und auf Wunsch die nächste Startgruppe.
     *
     * @param klassen nur Finals dieser Klassen (Monitor einer Startgruppe), null = alle
     */
    private List<String> laufleiste(Turnier t, int gruppe, Set<Klasse> klassen) {
        List<String> out = new ArrayList<>();
        for (var r : finale.laufendeRunden(t.getId(), klassen)) {
            out.add(Laufleiste.finale(r.name(), r.runde(), r.scheiben(),
                    r.beginn() == null ? null : r.beginn().toLocalTime(), r.laeuft()));
        }
        if (t.getMonitorMeldung() != null) out.add(t.getMonitorMeldung());
        if (t.isMonitorNaechste()) {
            t.getDurchgangsplan().stream().filter(x -> x.getNummer() == gruppe + 1).findFirst()
                    .ifPresent(n -> out.add(Laufleiste.naechsteStartgruppe(n.getTitel(), n.getStartzeit())));
        }
        return out;
    }

    private static Map<Long, Integer> plaetze(Map<Klasse, List<Auswertung.Rang>> ranglisten) {
        Map<Long, Integer> out = new HashMap<>();
        ranglisten.values().forEach(rl -> rl.forEach(r -> {
            if (r.platzierung().platz() != null) out.put(r.stand().teilnehmer().getId(), r.platzierung().platz());
        }));
        return out;
    }

    /**
     * Plätze, gegen die der Monitor die Positionswechsel zeigt (07 C2). Mit Pfeilen der Stand nach der vorherigen
     * vollständigen Passe der Startgruppe: Haben alle, die schon begonnen haben, mindestens n Passen fertig, gilt der
     * Stand nach n minus 1 Passen. Wer in einer anderen Startgruppe schießt, geht mit seinem ganzen Stand ein.
     * Hat jemand der Startgruppe nur Summen, gilt die vorige abweichende Platzliste aus dem Speicher.
     */
    private Map<Long, Integer> vorherigePlaetze(Turnier t, Map<Long, Auswertung.Stand> staende, List<Auswertung.Stand> inGruppe,
                                                Map<Long, Integer> jetzt, String schluessel) {
        List<Auswertung.Stand> begonnen = inGruppe.stream().filter(s -> staende.containsKey(s.teilnehmer().getId()))
                .filter(Auswertung.Stand::begonnen).toList();
        if (begonnen.isEmpty()) return Map.of();
        Auswertung.Pfeilstand p = auswertung.pfeile(t.getId());
        if (begonnen.stream().anyMatch(s -> p.nurSummen().contains(s.teilnehmer().getId()))) {
            Verlauf v = gedaechtnis.compute(schluessel, (k, alt) -> {
                if (alt == null) return new Verlauf(Map.of(), jetzt);
                return alt.jetzt().equals(jetzt) ? alt : new Verlauf(alt.jetzt(), jetzt);
            });
            return v.vorher();
        }
        int passen = begonnen.stream().mapToInt(s -> Platzverlauf.vollstaendigePassen(
                de.apollon.server.teilnehmer.Auflagen.rundenvorgabe(s.teilnehmer()),
                p.pfeile().getOrDefault(s.teilnehmer().getId(), Map.of()))).min().orElse(0);
        if (passen < 1) return Map.of();
        Map<Long, Auswertung.Stand> vorher = new HashMap<>(staende);
        for (Auswertung.Stand s : begonnen) {
            long id = s.teilnehmer().getId();
            vorher.put(id, Auswertung.nachPassen(s, p.pfeile().getOrDefault(id, Map.of()), passen - 1));
        }
        Map<Klasse, List<Auswertung.Rang>> ranglisten = new HashMap<>();
        for (Klasse k : t.getKlassen()) ranglisten.put(k, auswertung.rangliste(t, k, vorher, false));
        return plaetze(ranglisten);
    }

    /** Die erste Startgruppe, in der noch nicht alle fertig sind. Sind alle fertig, die letzte. */
    static int laufendeStartgruppe(Turnier t, Map<Long, Auswertung.Stand> staende) {
        for (int g = 1; g <= t.getDurchgaenge(); g++) {
            final int n = g;
            boolean offen = staende.values().stream().anyMatch(s -> s.teilnehmer().getDurchgang() == n && !s.vollstaendig());
            if (offen) return g;
        }
        return Math.max(1, t.getDurchgaenge());
    }

    /**
     * Ein Finale einer Klasse der Startgruppe hat begonnen (erste Passe eingetragen). Ist es zu Ende, bleibt es stehen,
     * wenn auch die Startgruppe fertig ist. Sonst stünde nach der Siegerehrung wieder der Beste der Qualifikation oben.
     */
    private boolean zeigeFinale(long turnierId, Set<Klasse> klassen, boolean gruppeFertig) {
        Map<String, List<Finalmatch>> jeFinale = finalmatches.imTurnier(turnierId).stream()
                .filter(m -> de.apollon.server.finale.FinaleService.betrifft(m.getKlasse(), m.getWettbewerb(), klassen))
                .collect(Collectors.groupingBy(m -> m.getKlasse().getNummer() + "|" + m.getWettbewerb()));
        return jeFinale.values().stream().anyMatch(ms -> ms.stream().anyMatch(Finalmatch::begonnen)
                && (gruppeFertig || ms.stream().anyMatch(m -> m.hatA() && m.hatB() && m.getSieger() == null)));
    }
}
