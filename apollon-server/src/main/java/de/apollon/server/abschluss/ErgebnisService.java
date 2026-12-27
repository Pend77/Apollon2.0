package de.apollon.server.abschluss;

import de.apollon.domain.export.CsvExport;
import de.apollon.domain.export.ExportVorlage;
import de.apollon.domain.finale.Endplatzierung;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.server.ergebnis.Teamauswertung;
import de.apollon.domain.mannschaft.Mannschaftsergebnis;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.mannschaft.Mannschaftswertung;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Wertungsschema;
import de.apollon.domain.wertung.Platzierung;
import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.finale.FinaleService;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Wizard 8 "Abschluss": Ergebnislisten, Siegerehrung, Export, Quali, Archivieren. */
@Service
@Transactional
public class ErgebnisService {

    public record Zeile(Integer platz, long teilnehmerId, String vorname, String nachname, String verein, int durchgang,
                        List<Integer> distanzen, int ringe, int zaehler1, int zaehler2, String kennzeichen,
                        boolean ausFinale, boolean vollstaendig, int zaehler3, boolean gaststarter,
                        String nation, String flagge, String rekord) {
    }

    public record KlassenListe(int nummer, String name, String spoZiffer, boolean mitFinale, List<Zeile> zeilen) {
    }

    public record Mitglied(String name, Integer ringe, boolean gestrichen) {
    }

    /** @param ausFinale Platz aus dem Mannschafts- oder Mixed-Finale */
    public record MannschaftZeile(Integer platz, String name, String verein, List<Mitglied> mitglieder, Integer ringe,
                                  Integer zaehler1, Integer zaehler2, boolean geplatzt, Long id, boolean ausFinale,
                                  Integer zaehler3, String rekord) {
        MannschaftZeile mitPlatz(Integer neu, boolean finale) {
            return new MannschaftZeile(neu, name, verein, mitglieder, ringe, zaehler1, zaehler2, geplatzt, id, finale, zaehler3, rekord);
        }
    }

    public record MannschaftListe(String titel, List<MannschaftZeile> zeilen) {
    }

    /**
     * Weitermeldung einer Klasse (07 E1, 04_Offene_Fragen Nr. 41 bis 43).
     *
     * @param qualiAnzahl verfügbare Plätze der nächsten Meisterschaft, nur zur Information
     * @param namen       wer weitergeht (qualifiziert oder ohne Limitzahl gemeldet)
     * @param meldungen   alle Starts der Klasse mit Status, in der Reihenfolge der Ergebnisliste
     */
    public record Quali(String klasse, Integer qualiRinge, Integer qualiAnzahl, List<String> namen,
                        List<Meldezeile> meldungen, int nummer) {
    }

    /** @param status Schlüssel aus {@link de.apollon.domain.meldung.Weitermeldung.Status}, statusText für die Anzeige */
    public record Meldezeile(Integer platz, long teilnehmerId, String vorname, String nachname, String verein,
                             String passnummer, int ringe, String status, String statusText, boolean weiter) {
    }

    /** Platz im Finale aller Bogenklassen (DBSV Parcours, WKO 7.5). */
    /** Ein neuer Rekord der Ergebnisliste (07 F3). Inhaber ist der Schütze oder die Mannschaft mit Mitgliedern. */
    public record Rekordfund(String inhaber, String verein, int ringe,
                             de.apollon.server.rekord.RekordpruefungService.Treffer treffer) {
    }

    public record GesamtPlatz(int platz, String name, String verein, String klasse) {
    }

    /**
     * @param geaendertNachAbschluss letzte Änderung nach dem ersten Abschluss, Vermerk auf der Ergebnisliste (07 A2)
     * @param einspruchMinuten       Einspruchsfrist nach dem ersten Aushang laut Regelwerk, null ohne Frist (DBSV WKO 1.10.4)
     * @param einspruchBis           Ende der Frist, null solange die Liste nicht ausgehängt ist
     * @param gesamtfinale           Plätze im Finale aller Bogenklassen, leer ohne dieses Finale
     * @param amtlich                true, wenn alle Ergebnisse der Liste da und amtlich sind. Sonst heißt sie
     *                               „Vorläufige Ergebnisliste“ (07 D1 Punkt 6)
     */
    public record Ergebnisse(String turnier, String gesamttitel, String typBezeichnung, java.time.LocalDate datum, String ort,
                             String zaehler1, String zaehler2, int durchgaenge, boolean meisterschaft, boolean abgeschlossen,
                             List<KlassenListe> klassen, List<MannschaftListe> mannschaften, List<Quali> qualifikation,
                             java.time.LocalDateTime geaendertNachAbschluss, String zaehler3,
                             Integer einspruchMinuten, java.time.LocalDateTime einspruchBis, List<GesamtPlatz> gesamtfinale,
                             boolean amtlich, String rekordlegende, boolean nurMannschaften) {
    }

    private final TurnierRepository turniere;
    private final Auswertung auswertung;
    private final FinaleService finale;
    private final MannschaftRepository mannschaften;
    private final de.apollon.server.teilnehmer.TeilnehmerRepository teilnehmer;
    private final JdbcTemplate jdbc;
    private final AenderungService protokoll;
    private final de.apollon.server.protokoll.AushangRepository aushaenge;
    private final de.apollon.server.rekord.RekordpruefungService rekordpruefung;

    public ErgebnisService(TurnierRepository turniere, Auswertung auswertung, FinaleService finale,
                           MannschaftRepository mannschaften, JdbcTemplate jdbc, AenderungService protokoll,
                           de.apollon.server.protokoll.AushangRepository aushaenge,
                           de.apollon.server.rekord.RekordpruefungService rekordpruefung,
                           de.apollon.server.teilnehmer.TeilnehmerRepository teilnehmer) {
        this.teilnehmer = teilnehmer;
        this.rekordpruefung = rekordpruefung;
        this.aushaenge = aushaenge;
        this.protokoll = protokoll;
        this.turniere = turniere;
        this.auswertung = auswertung;
        this.finale = finale;
        this.mannschaften = mannschaften;
        this.jdbc = jdbc;
    }

    /** @param durchgang null = gesamt, sonst nur die Schützen dieses Durchgangs */
    @Transactional(readOnly = true)
    public Ergebnisse ergebnisse(long turnierId, Integer durchgang) {
        return ergebnisse(turnierId, durchgang, null);
    }

    /**
     * Neue Rekorde der Gesamtliste mit Inhaber und Ringen, für die Übernahme in den Stamm (07 F3). Gleiche Prüfung wie
     * die Markierung in der Ergebnisliste.
     */
    @Transactional(readOnly = true)
    public List<Rekordfund> rekordfunde(long turnierId) {
        List<Rekordfund> funde = new ArrayList<>();
        ergebnisse(turnierId, null, funde);
        return funde;
    }

    private Ergebnisse ergebnisse(long turnierId, Integer durchgang, List<Rekordfund> funde) {
        Turnier t = turnier(turnierId);
        Map<Long, Auswertung.Stand> staende = new HashMap<>(auswertung.staende(turnierId));
        if (durchgang != null) staende.values().removeIf(s -> s.teilnehmer().getDurchgang() != durchgang);

        List<KlassenListe> klassen = new ArrayList<>();
        List<Quali> quali = new ArrayList<>();
        // 07 F2: neue Rekorde markieren, nur vollständige Ergebnisse
        var rekorde = rekordpruefung.pruefer(t);
        // Reines Mannschaftsturnier (07 H2): keine Einzelplätze, damit auch keine Urkunden, Weitermeldung und Einzelrekorde
        for (Klasse k : t.isNurMannschaften() ? List.<Klasse>of() : t.getKlassen()) {
            List<Auswertung.Rang> rangliste = auswertung.rangliste(t, k, staende, true);
            if (rangliste.isEmpty()) continue;
            Map<String, Auswertung.Stand> nachId = rangliste.stream()
                    .collect(Collectors.toMap(r -> r.platzierung().eintrag().id(), Auswertung.Rang::stand));
            boolean mitFinale = t.isFinale() && k.getFinalEinzel() > 0 && durchgang == null;
            Map<String, Integer> finalPlaetze = new HashMap<>();
            if (mitFinale) finale.finalPlaetze(k).forEach((id, p) -> finalPlaetze.put(String.valueOf(id), p));
            List<Platzierung> platzierungen = rangliste.stream().map(Auswertung.Rang::platzierung).toList();
            List<Zeile> zeilen = Endplatzierung.zusammenfuehren(platzierungen, finalPlaetze).stream().map(z -> {
                Auswertung.Stand s = nachId.get(z.quali().eintrag().id());
                Teilnehmer x = s.teilnehmer();
                Ergebnis summe = s.summe();
                return new Zeile(z.platz(), x.getId(), x.vorname(), x.nachname(),
                        x.vereinsname(), x.getDurchgang(),
                        s.distanzen().values().stream().map(Ergebnis::ringe).toList(), summe.ringe(), summe.zaehler1(),
                        summe.zaehler2(), z.quali().kennzeichen(), z.ausFinale(), s.vollstaendig(), summe.zaehler3(), x.isGaststarter(),
                        t.nation(x), de.apollon.domain.model.Nationen.flagge(t.nation(x)),
                        rekordtext(gefunden(funde, rekorde == null ? null : rekorde.einzel(s),
                                x.vorname() + " " + x.nachname(), x.vereinsname(), summe.ringe())));
            }).toList();
            klassen.add(new KlassenListe(k.getNummer(), k.getName(), k.getSpoZiffer(), !finalPlaetze.isEmpty(), zeilen));
            if (durchgang == null && de.apollon.server.teilnehmer.TeilnehmerService.weitermeldungFragen(t)) quali.add(quali(k, zeilen, staende));
        }
        // Frist auf der Liste, wenn das Regelwerk sie verlangt (DBSV WKO 1.10.4). Das Büro kann sie ändern (07 D1).
        java.time.Duration frist = t.regeln().einspruchsfrist().isPresent() ? t.aushangfrist() : null;
        boolean amtlich = !staende.isEmpty() && staende.values().stream()
                .allMatch(s -> s.beanstandet() || (s.vollstaendig() && !s.vorlaeufig()));
        // Finalmatches ohne unterschriebenen Zettel machen die Liste ebenfalls vorläufig (07 D3)
        amtlich = amtlich && finale.finalsAmtlich(t.getId());
        List<MannschaftListe> teams = t.isMannschaften() ? mannschaftslisten(t, staende, durchgang == null, rekorde, funde) : List.of();
        return new Ergebnisse(t.getName(), t.getGesamttitel(), t.runde().name(), t.getDatum(), t.getOrt(),
                t.gleichstand().bezeichnung(1), t.gleichstand().bezeichnung(2), t.getDurchgaenge(), t.isMeisterschaft(),
                t.isAbgeschlossen(), klassen, teams, quali,
                t.getGeaendertNachAbschluss(), t.gleichstand().bezeichnung(3),
                frist == null ? null : (int) frist.toMinutes(), einspruchBis(t, durchgang, frist),
                durchgang == null ? gesamtfinale(t, staende) : List.of(), amtlich, rekordlegende(klassen, teams), t.isNurMannschaften());
    }

    /**
     * Erklärung der Rekordkürzel, die in der Liste vorkommen (07 F2), z. B. „Neue Rekorde: DR = Deutscher Rekord,
     * LR = Landesrekord.“ Null ohne neuen Rekord. Für Druckansicht und PDF.
     */
    static String rekordlegende(List<KlassenListe> klassen, List<MannschaftListe> teams) {
        java.util.Set<String> woerter = new java.util.HashSet<>();
        klassen.forEach(k -> k.zeilen().forEach(z -> { if (z.rekord() != null) woerter.addAll(List.of(z.rekord().split(" "))); }));
        teams.forEach(m -> m.zeilen().forEach(z -> { if (z.rekord() != null) woerter.addAll(List.of(z.rekord().split(" "))); }));
        if (woerter.isEmpty()) return null;
        List<String> teile = new ArrayList<>();
        List<de.apollon.domain.rekord.Rekordebene> ebenen = new ArrayList<>(List.of(de.apollon.domain.rekord.Rekordebene.values()));
        java.util.Collections.reverse(ebenen);
        for (var r : ebenen) {
            if (woerter.contains(r.kuerzel())) teile.add(r.kuerzel() + " = " + r.bezeichnung());
        }
        boolean andereKlasse = woerter.stream().anyMatch(w -> w.startsWith("("));
        return "Neue Rekorde: " + String.join(", ", teile) + "."
                + (andereKlasse ? " In Klammern die Klasse des Rekords, wenn sie nicht die eigene ist." : "");
    }

    private static String rekordtext(de.apollon.server.rekord.RekordpruefungService.Treffer t) {
        return t == null ? null : t.text();
    }

    /** Merkt einen neuen Rekord für die Übernahme, wenn gesammelt wird. Gibt den Treffer zurück. */
    private static de.apollon.server.rekord.RekordpruefungService.Treffer gefunden(List<Rekordfund> funde,
            de.apollon.server.rekord.RekordpruefungService.Treffer t, String inhaber, String verein, int ringe) {
        if (t != null && funde != null) funde.add(new Rekordfund(inhaber, verein, ringe, t));
        return t;
    }

    /** Ende der Einspruchsfrist: Frist nach dem ersten Aushang genau dieser Liste (gesamt oder eine Startgruppe). */
    private java.time.LocalDateTime einspruchBis(Turnier t, Integer durchgang, java.time.Duration frist) {
        if (frist == null) return null;
        return aushaenge.findByTurnierIdOrderByZeitpunkt(t.getId()).stream()
                .filter(a -> java.util.Objects.equals(a.getDurchgang(), durchgang))
                .findFirst().map(a -> a.getZeitpunkt().plus(frist)).orElse(null);
    }

    /** Plätze aus dem Finale aller Bogenklassen, sobald es fertig ist. */
    private List<GesamtPlatz> gesamtfinale(Turnier t, Map<Long, Auswertung.Stand> staende) {
        if (!t.gesamtfinale() || t.getKlassen().isEmpty()) return List.of();
        Klasse anker = de.apollon.server.ergebnis.Gesamtfinale.anker(t);
        return finale.finalPlaetze(anker, de.apollon.domain.finale.Wettbewerb.GESAMT).entrySet().stream()
                .filter(e -> staende.containsKey(e.getKey()))
                .sorted(Map.Entry.comparingByValue())
                .map(e -> {
                    Teilnehmer x = staende.get(e.getKey()).teilnehmer();
                    return new GesamtPlatz(e.getValue(), x.anzeigename(), x.vereinsname(), x.getKlasse().getName());
                }).toList();
    }

    /**
     * Weitermeldung zur nächsten Meisterschaft (Funktionslandkarte 18.3, 07 E1): nur nach Ringen. Qualifiziert ist, wer
     * die Limitzahl erreicht und nicht verzichtet, bei gleichen Ringen alle (04_Offene_Fragen Nr. 41). Die Zahl der
     * Quali-Plätze schneidet nichts ab (Nr. 43). Ohne Limitzahl wird jeder mit Ergebnis gemeldet, der nicht verzichtet.
     */
    private static Quali quali(Klasse k, List<Zeile> zeilen, Map<Long, Auswertung.Stand> staende) {
        List<de.apollon.domain.meldung.Weitermeldung.Eintrag> eintraege = zeilen.stream()
                .map(z -> new de.apollon.domain.meldung.Weitermeldung.Eintrag(String.valueOf(z.teilnehmerId()), z.platz(),
                        z.ringe(), z.vollstaendig(), staende.get(z.teilnehmerId()).teilnehmer().getWeitermeldung()))
                .toList();
        List<de.apollon.domain.meldung.Weitermeldung.Meldung> meldungen =
                de.apollon.domain.meldung.Weitermeldung.ermittle(eintraege, k.getQualiRinge());
        List<Meldezeile> liste = new ArrayList<>();
        for (int i = 0; i < zeilen.size(); i++) {
            Zeile z = zeilen.get(i);
            var status = meldungen.get(i).status();
            Teilnehmer x = staende.get(z.teilnehmerId()).teilnehmer();
            liste.add(new Meldezeile(z.platz(), z.teilnehmerId(), z.vorname(), z.nachname(), z.verein(),
                    x.getSchuetze().getPassnummer(), z.ringe(), status.name(), status.text(), status.weiter()));
        }
        List<String> namen = liste.stream().filter(Meldezeile::weiter).map(m -> m.vorname() + " " + m.nachname()).toList();
        return new Quali(k.getName(), k.getQualiRinge(), k.getQualiAnzahl(), namen, liste, k.getNummer());
    }

    /** Zeilen einer Mannschaftsliste mit Klasse und Wettbewerb, damit die Plätze aus dem Finale passen. */
    private record Gruppe(Klasse klasse, Wettbewerb wettbewerb, List<MannschaftZeile> zeilen) {
    }

    /**
     * Mannschaftswertung je Klasse. Automatische Vereinsmannschaften bilden eine eigene Liste je Bogenart,
     * Mixed-Teams eine je Bogenart und Altersklasse. Gibt es ein Mannschafts- oder Mixed-Finale, kommen die Plätze
     * daraus wie beim Einzel (docs/02_Wizards.md W7).
     *
     * @param mitFinale false für Listen einer einzelnen Startgruppe
     */
    private List<MannschaftListe> mannschaftslisten(Turnier t, Map<Long, Auswertung.Stand> staende, boolean mitFinale,
                                                    de.apollon.server.rekord.RekordpruefungService.Pruefer rekorde,
                                                    List<Rekordfund> funde) {
        var schema = t.gleichstand();
        Map<String, Gruppe> gruppen = new LinkedHashMap<>();
        List<Mannschaft> alle = new ArrayList<>(mannschaften.alleImTurnier(t.getId()));
        alle.addAll(mannschaften.mixedImTurnier(t.getId()));
        for (Mannschaft m : alle) {
            boolean mixed = m.getArt() == Mannschaft.Art.MIXED;
            Mannschaftsregel regel = mixed ? Mannschaftsregel.MIXED
                    : m.isAutomatisch() ? Mannschaftsregel.SPO : t.mannschaftsregel();
            List<Teilnehmer> mitglieder = m.getMitglieder().stream().filter(x -> !x.isAbmeldungMannschaft()).toList();
            if (mitglieder.isEmpty() || mitglieder.size() > regel.maxSchuetzen()) continue;
            if (mitglieder.stream().noneMatch(x -> staende.containsKey(x.getId()))) continue;
            Mannschaftsergebnis e = mitglieder.size() < regel.minSchuetzen()
                    ? new Mannschaftsergebnis(Mannschaftsergebnis.Status.GEPLATZT, null, List.of(), List.of())
                    : Mannschaftswertung.werte(mitglieder.stream().map(x -> {
                        Auswertung.Stand s = staende.get(x.getId());
                        return new Mannschaftswertung.Mitglied(String.valueOf(x.getId()), s != null && s.vollstaendig() ? s.summe() : null);
                    }).toList(), regel, schema);
            List<Mitglied> mz = mitglieder.stream().map(x -> {
                Auswertung.Stand s = staende.get(x.getId());
                return new Mitglied(x.anzeigename(), s != null && s.vollstaendig() ? s.summe().ringe() : null,
                        e.gestrichen().contains(String.valueOf(x.getId())));
            }).toList();
            String titel = mixed ? Teamauswertung.mixedName(m.getKlasse())
                    : m.isAutomatisch() ? "Vereinsmannschaften " + t.regeln().bogenklasse(m.getKlasse().kennung().bogenklasse()).name() : m.getKlasse().getName();
            Wettbewerb w = mixed ? Wettbewerb.MIXED : m.isAutomatisch() ? null : Wettbewerb.MANNSCHAFT;
            // 07 F2 Punkt 5: Mannschaftsrekord nur, wenn alle Mitglieder fertig sind. Vereinsmannschaften über mehrere
            // Klassen haben keine Rekordklasse, Mixed-Teams zählen als gemischte Klasse.
            boolean fertig = !e.geplatzt() && mitglieder.stream().allMatch(x -> {
                Auswertung.Stand s = staende.get(x.getId());
                return s != null && s.vollstaendig() && !s.beanstandet();
            });
            String rekord = null;
            if (rekorde != null && fertig && !m.isAutomatisch()) {
                var k = m.getKlasse().kennung();
                var kennung = mixed ? new de.apollon.domain.regelwerk.Klassenkennung(k.bogenklasse(), k.altersgruppe(),
                        de.apollon.domain.model.Geschlecht.GEMISCHT) : k;
                String verein = m.vereinsname();
                String namen = mitglieder.stream().filter(x -> !e.gestrichen().contains(String.valueOf(x.getId())))
                        .map(x -> x.vorname() + " " + x.nachname())
                        .collect(Collectors.joining(", "));
                rekord = rekordtext(gefunden(funde, rekorde.mannschaft(kennung, e.summe().ringe(), verein),
                        m.getName() + " (" + namen + ")", verein, e.summe().ringe()));
            }
            gruppen.computeIfAbsent(titel, g -> new Gruppe(m.getKlasse(), w, new ArrayList<>())).zeilen().add(
                    new MannschaftZeile(null, m.getName(), m.vereinsname(), mz,
                            e.geplatzt() ? null : e.summe().ringe(), e.geplatzt() ? null : e.summe().zaehler1(),
                            e.geplatzt() ? null : e.summe().zaehler2(), e.geplatzt(), m.getId(), false,
                            e.geplatzt() ? null : e.summe().zaehler3(), rekord));
        }
        List<MannschaftListe> out = new ArrayList<>();
        gruppen.forEach((titel, g) -> {
            List<MannschaftZeile> sortiert = new ArrayList<>(g.zeilen());
            Comparator<MannschaftZeile> c = (a, b) -> {
                if (a.geplatzt() != b.geplatzt()) return a.geplatzt() ? 1 : -1;
                if (a.geplatzt()) return 0;
                return schema.vergleiche(new Ergebnis(b.ringe(), b.zaehler1(), b.zaehler2(), b.zaehler3()),
                        new Ergebnis(a.ringe(), a.zaehler1(), a.zaehler2(), a.zaehler3()));
            };
            sortiert.sort(c);
            // Meisterschaft nach DBSV: Mannschaftswertung erst ab 3 gewerteten Mannschaften (WKO 1.11.2)
            int gewertet = (int) sortiert.stream().filter(z -> !z.geplatzt()).count();
            boolean ohneWertung = g.wettbewerb() == Wettbewerb.MANNSCHAFT && !t.eroeffnung().mannschaftswertung(gewertet);
            String name = ohneWertung ? titel + " (keine Wertung, weniger als " + t.eroeffnung().mannschaften() + " Mannschaften)" : titel;
            List<MannschaftZeile> mitPlatz = new ArrayList<>();
            for (int i = 0; i < sortiert.size(); i++) {
                MannschaftZeile z = sortiert.get(i);
                Integer platz = z.geplatzt() || ohneWertung ? null
                        : (i > 0 && c.compare(sortiert.get(i - 1), z) == 0 ? mitPlatz.get(i - 1).platz() : i + 1);
                mitPlatz.add(z.mitPlatz(platz, false));
            }
            Map<Long, Integer> finalPlaetze = mitFinale && g.wettbewerb() != null && Teamauswertung.aktiv(t)
                    ? finale.finalPlaetze(g.klasse(), g.wettbewerb()) : Map.of();
            out.add(new MannschaftListe(name, finalPlaetze.isEmpty() ? mitPlatz : mitFinalplaetzen(mitPlatz, finalPlaetze)));
        });
        return out;
    }

    /**
     * Wie {@link Endplatzierung}: Wer im Finale war, bekommt den Platz von dort. Verlierer derselben Runde werden
     * in der Reihenfolge der Qualifikation durchnummeriert.
     */
    private static List<MannschaftZeile> mitFinalplaetzen(List<MannschaftZeile> quali, Map<Long, Integer> finalPlaetze) {
        List<MannschaftZeile> out = new ArrayList<>();
        int imFinale = finalPlaetze.size();
        for (MannschaftZeile z : quali) {
            Integer f = finalPlaetze.get(z.id());
            // Wer im Stechen um den Finaleinzug ausschied, teilte den Quali-Platz mit einem Finalisten
            Integer platz = f != null ? f : z.platz() == null ? null : Math.max(z.platz(), imFinale + 1);
            out.add(z.mitPlatz(platz, f != null));
        }
        out.sort(Comparator.comparing(MannschaftZeile::platz, Comparator.nullsLast(Comparator.<Integer>naturalOrder())));
        for (int i = 0; i < out.size(); ) {
            MannschaftZeile z = out.get(i);
            int j = i + 1;
            if (z.ausFinale()) {
                while (j < out.size() && out.get(j).ausFinale() && z.platz().equals(out.get(j).platz())) j++;
                for (int k = i + 1; k < j; k++) out.set(k, out.get(k).mitPlatz(z.platz() + (k - i), true));
            }
            i = j;
        }
        return out;
    }

    /**
     * Meldedatei für die nächste Meisterschaft (07 E3 Punkt 3, Meldekette 04 Nr. 3): alle, die weitergehen, mit
     * Vorleistung und Weitermeldung. Die Spalten liest der Teilnehmer-Import der höheren Meisterschaft direkt ein, die
     * Ringe landen dort als Vorleistung für den Limitrechner. UTF-8 mit BOM, damit Excel die Umlaute richtig zeigt.
     */
    @Transactional(readOnly = true)
    public byte[] meldedatei(long turnierId) {
        Turnier t = turnier(turnierId);
        Ergebnisse e = ergebnisse(turnierId, null);
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum;Passnummer;Nation;Klasse;Kürzel;Platz;Vorleistung;Weitermeldung;Stand\r\n");
        java.time.format.DateTimeFormatter datum = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy");
        for (Quali q : e.qualifikation()) {
            Klasse k = t.klasse(q.nummer());
            for (Meldezeile z : q.meldungen()) {
                if (!z.weiter()) continue;
                Teilnehmer x = staende.get(z.teilnehmerId()).teilnehmer();
                var s = x.getSchuetze();
                List<Object> w = java.util.Arrays.asList(x.vorname(), x.nachname(), x.vereinsname(), k.getBogenklasse(),
                        s.getGeschlecht() == null ? null : s.getGeschlecht() == de.apollon.domain.model.Geschlecht.WEIBLICH ? "w" : "m",
                        s.getGeburtsdatum() == null ? null : datum.format(s.getGeburtsdatum()), s.getPassnummer(), x.nation(),
                        k.getName(), k.getSpoZiffer(), z.platz(), z.ringe(), "ja", z.statusText());
                sb.append(w.stream().map(ErgebnisService::csvFeld).collect(Collectors.joining(";"))).append("\r\n");
            }
        }
        return sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String csvFeld(Object o) {
        if (o == null) return "";
        String s = String.valueOf(o);
        return s.contains(";") || s.contains("\"") || s.contains("\n") ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }

    /** CSV mit den Spalten des alten Apollon-Excel-Exports (Handbuch 13.2.4), Windows-Zeichensatz für deutsches Excel. */
    @Transactional(readOnly = true)
    public byte[] csv(long turnierId) {
        Turnier t = turnier(turnierId);
        Ergebnisse e = ergebnisse(turnierId, null);
        if (t.isNurMannschaften()) return mannschaftenCsv(e);
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        List<Map<String, Object>> zeilen = new ArrayList<>();
        for (KlassenListe k : e.klassen()) {
            Klasse klasse = t.klasse(k.nummer());
            for (Zeile z : k.zeilen()) {
                Teilnehmer x = staende.get(z.teilnehmerId()).teilnehmer();
                var s = x.getSchuetze();
                Map<String, Object> m = new HashMap<>();
                m.put("startplatz", x.startplatz() == null ? null : x.startplatz().toString());
                m.put("startnummer", x.getStartnummer());
                m.put("name", x.nachname() + ", " + x.vorname());
                m.put("vorname", x.vorname());
                m.put("nachname", x.nachname());
                m.put("verein", x.vereinsname());
                m.put("vereinsnummer", x.verein() == null ? null : x.verein().getVereinsnummer());
                m.put("land", x.verein() == null ? null : x.verein().getLandesverband());
                m.put("klasse_nr", klasse.getNummer());
                m.put("klasse_name", klasse.getName());
                m.put("spo_ziffer", klasse.getSpoZiffer());
                m.put("passnummer", s.getPassnummer());
                m.put("geburtsdatum", s.getGeburtsdatum());
                for (int d = 1; d <= z.distanzen().size(); d++) m.put("ringe_" + d, z.distanzen().get(d - 1));
                m.put("ringe_gesamt", z.ringe());
                m.put("zaehler1_gesamt", z.zaehler1());
                m.put("zaehler2_gesamt", z.zaehler2());
                m.put("rang", z.platz());
                zeilen.add(m);
            }
        }
        ExportVorlage v = ExportVorlage.apollonEinzel();
        return CsvExport.schreibe(v, zeilen).getBytes(Charset.forName(v.zeichensatz()));
    }

    /** Reines Mannschaftsturnier (07 H2): eine Zeile je Mannschaft, die Schützen nur mit Namen. */
    private static byte[] mannschaftenCsv(Ergebnisse e) {
        List<Map<String, Object>> zeilen = new ArrayList<>();
        for (MannschaftListe l : e.mannschaften()) {
            for (MannschaftZeile z : l.zeilen()) {
                Map<String, Object> m = new HashMap<>();
                m.put("rang", z.platz());
                m.put("mannschaft", z.name());
                m.put("verein", z.verein());
                m.put("klasse_name", l.titel());
                m.put("mitglieder", z.mitglieder().stream().map(Mitglied::name).collect(Collectors.joining(", ")));
                m.put("ringe_gesamt", z.ringe());
                m.put("zaehler1_gesamt", z.zaehler1());
                m.put("zaehler2_gesamt", z.zaehler2());
                zeilen.add(m);
            }
        }
        ExportVorlage v = ExportVorlage.mannschaften();
        return CsvExport.schreibe(v, zeilen).getBytes(Charset.forName(v.zeichensatz()));
    }

    /** Vollsicherung der ganzen Datenbank als ZIP (Funktionslandkarte 17). */
    public Path sicherung() throws java.io.IOException {
        Path ziel = Files.createTempFile("apollon-sicherung-", ".zip");
        Files.delete(ziel);
        jdbc.execute("BACKUP TO '" + ziel.toString().replace("'", "''") + "'");
        return ziel;
    }

    /**
     * Abschließen braucht keine Begründung. Wieder öffnen ist eine Änderung nach dem Abschluss und braucht
     * Begründung und Bestätigung (07 A2).
     */
    public void abschliessen(long turnierId, boolean abgeschlossen) {
        Turnier t = turnier(turnierId);
        if (t.isAbgeschlossen() == abgeschlossen) return;
        if (abgeschlossen) {
            protokoll.protokolliereOhnePruefung(t, Aenderungsart.ABSCHLUSS, t.getId(), "Turnier", "Abschluss",
                    "offen", "abgeschlossen", null);
        } else {
            protokoll.protokolliere(t, Aenderungsart.ABSCHLUSS, t.getId(), "Turnier", null, "Abschluss",
                    "abgeschlossen", "wieder geöffnet");
        }
        t.setAbgeschlossen(abgeschlossen);
        if (abgeschlossen) namenFesthalten(turnierId);
    }

    /** Name und Verein festhalten (14 M4). Wer nach dem Wiederöffnen schon festgehalten ist, behält den Stand von damals. */
    private void namenFesthalten(long turnierId) {
        teilnehmer.alleImTurnier(turnierId).stream().filter(x -> !x.isFestgehalten()).forEach(Teilnehmer::festhalten);
        List<Mannschaft> alle = new ArrayList<>(mannschaften.alleImTurnier(turnierId));
        alle.addAll(mannschaften.mixedImTurnier(turnierId));
        alle.forEach(Mannschaft::festhalten);
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
