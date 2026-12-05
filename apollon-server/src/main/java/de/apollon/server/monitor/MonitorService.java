package de.apollon.server.monitor;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.monitor.Monitoransicht;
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
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Live-Anzeige für Beamer oder Fernseher (ersetzt Apollon Monitor, 07 Phase C). Liefert die Ansicht, die der Monitor
 * zeigt, den Vorlauf mit dem Scheibenplan und die Zwischenstände. Die Zeit kommt vom Laptop, nicht vom Fernseher.
 */
@Service
@Transactional(readOnly = true)
public class MonitorService {

    public record Zeile(Integer platz, String name, String verein, int ringe, int zaehler1, int zaehler2,
                        List<Integer> distanzen, boolean vollstaendig, int zaehler3) {
    }

    public record KlassenTabelle(String klasse, List<Zeile> zeilen) {
    }

    /** Eine Zeile im Vorlauf: wer wo schießt, alphabetisch. */
    public record VorlaufZeile(String name, String verein, String klasse, Integer scheibe, Character position) {
    }

    /**
     * @param ansicht    was der Monitor zeigen soll
     * @param serverzeit Uhrzeit des Laptops, danach rechnet der Countdown
     * @param startgruppe die Startgruppe, um die es geht (gewählt oder die laufende)
     * @param startzeit  Beginn dieser Startgruppe oder null
     * @param tempo      Laufgeschwindigkeit in Pixel je Sekunde (C3)
     */
    public record Monitor(String turnier, Integer durchgang, int durchgaenge, String zaehler1, String zaehler2,
                          long erfasst, long gesamt, List<KlassenTabelle> klassen, String zaehler3,
                          Monitoransicht ansicht, LocalDateTime serverzeit, int startgruppe, String startgruppeTitel,
                          LocalDateTime startzeit, List<VorlaufZeile> vorlauf, String meldung, int tempo) {

        /** Derselbe Stand ohne die Uhrzeit. Danach entscheidet der Strom, ob er etwas schicken muss. */
        public Monitor ohneZeit() {
            return new Monitor(turnier, durchgang, durchgaenge, zaehler1, zaehler2, erfasst, gesamt, klassen, zaehler3,
                    ansicht, null, startgruppe, startgruppeTitel, startzeit, vorlauf, meldung, tempo);
        }
    }

    private final TurnierRepository turniere;
    private final Auswertung auswertung;
    private final FinalmatchRepository finalmatches;

    public MonitorService(TurnierRepository turniere, Auswertung auswertung, FinalmatchRepository finalmatches) {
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
        List<KlassenTabelle> klassen = new ArrayList<>();
        for (Klasse k : t.getKlassen()) {
            List<Zeile> zeilen = auswertung.rangliste(t, k, staende, false).stream().map(r -> {
                Ergebnis s = r.stand().summe();
                return new Zeile(r.platzierung().platz(), r.stand().teilnehmer().anzeigename(),
                        r.stand().teilnehmer().getSchuetze().vereinsname(), s.ringe(), s.zaehler1(), s.zaehler2(),
                        r.stand().distanzen().values().stream().map(Ergebnis::ringe).toList(), r.stand().vollstaendig(), s.zaehler3());
            }).toList();
            // Klassen ohne jedes Ergebnis (z. B. die erst am nächsten Tag schießen) nicht anzeigen
            if (zeilen.stream().anyMatch(z -> !z.distanzen().isEmpty())) klassen.add(new KlassenTabelle(k.getName(), zeilen));
        }
        long gesamt = staende.values().stream().mapToLong(Auswertung.Stand::soll).sum();
        long erfasst = staende.values().stream().mapToLong(s -> s.distanzen().size()).sum();

        int gruppe = durchgang != null ? durchgang : laufendeStartgruppe(t, alle);
        List<Auswertung.Stand> inGruppe = alle.values().stream().filter(s -> s.teilnehmer().getDurchgang() == gruppe).toList();
        boolean hatErgebnis = inGruppe.stream().anyMatch(Auswertung.Stand::begonnen);
        Set<Integer> klassenDerGruppe = inGruppe.stream().map(s -> s.teilnehmer().getKlasse().getNummer()).collect(Collectors.toSet());
        boolean finaleLaeuft = finaleLaeuft(turnierId, klassenDerGruppe);
        Monitoransicht ansicht = Monitoransicht.ermittle(t.getMonitorAnsicht(), hatErgebnis, finaleLaeuft);
        Durchgang d = t.getDurchgangsplan().stream().filter(x -> x.getNummer() == gruppe).findFirst().orElse(null);
        List<VorlaufZeile> vorlauf = inGruppe.stream().map(Auswertung.Stand::teilnehmer)
                .sorted(Comparator.comparing((Teilnehmer x) -> x.getSchuetze().getNachname().toLowerCase())
                        .thenComparing(x -> x.getSchuetze().getVorname().toLowerCase()))
                .map(x -> new VorlaufZeile(x.anzeigename(), x.getSchuetze().vereinsname(), x.getKlasse().getName(),
                        x.getScheibe(), x.getPosition())).toList();
        return new Monitor(t.getName(), durchgang, t.getDurchgaenge(), t.gleichstand().bezeichnung(1),
                t.gleichstand().bezeichnung(2), erfasst, gesamt, klassen, t.gleichstand().bezeichnung(3),
                ansicht, LocalDateTime.now().withNano(0), gruppe, d == null ? gruppe + ". Startgruppe" : d.getTitel(),
                d == null ? null : d.getStartzeit(), vorlauf, t.getMonitorMeldung(), t.getMonitorTempo());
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

    /** Ein Finale einer Klasse der Startgruppe hat begonnen (erste Passe eingetragen) und ist nicht fertig. */
    private boolean finaleLaeuft(long turnierId, Set<Integer> klassen) {
        Map<String, List<Finalmatch>> jeFinale = finalmatches.imTurnier(turnierId).stream()
                .filter(m -> klassen.contains(m.getKlasse().getNummer()))
                .collect(Collectors.groupingBy(m -> m.getKlasse().getNummer() + "|" + m.getWettbewerb()));
        return jeFinale.values().stream().anyMatch(ms -> ms.stream().anyMatch(m -> !m.getPassenA().isEmpty() || !m.getPassenB().isEmpty())
                && ms.stream().anyMatch(m -> m.hatA() && m.hatB() && m.getSieger() == null));
    }
}
