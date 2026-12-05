package de.apollon.domain.monitor;

import de.apollon.domain.planung.Rundenvorgabe;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Positionswechsel auf dem Monitor (07 Aufgabe C2). Verglichen wird der angezeigte Stand mit dem Stand nach der
 * vorherigen vollständigen Passe der Startgruppe. Keine Regel der SpO, sondern eine Anzeige: Pfeil nach oben bei
 * Verbesserung, nach unten bei Verschlechterung, Strich bei gleichem Platz. Wer vorher keinen Platz hatte, bekommt
 * kein Zeichen.
 */
public final class Platzverlauf {

    public enum Trend { HOCH, RUNTER, GLEICH }

    /** Veränderung eines Teilnehmers, {@code plaetze} ist immer positiv (0 bei GLEICH). */
    public record Wechsel(Trend trend, int plaetze) {
    }

    private Platzverlauf() {
    }

    /**
     * Vergleicht zwei Ranglisten.
     *
     * @param vorher  Teilnehmer zu Platz, null oder fehlend = noch kein Platz
     * @param nachher Teilnehmer zu Platz
     * @return nur Teilnehmer mit Platz vorher und nachher
     */
    public static <K> Map<K, Wechsel> vergleiche(Map<K, Integer> vorher, Map<K, Integer> nachher) {
        Map<K, Wechsel> out = new HashMap<>();
        nachher.forEach((id, platz) -> {
            Integer alt = vorher.get(id);
            if (alt == null || platz == null) return;
            int d = alt - platz;
            out.put(id, new Wechsel(d > 0 ? Trend.HOCH : d < 0 ? Trend.RUNTER : Trend.GLEICH, Math.abs(d)));
        });
        return out;
    }

    /** Wie viele Passen ein Teilnehmer vollständig geschossen hat, über alle Durchgänge gezählt. */
    public static int vollstaendigePassen(Rundenvorgabe r, Map<Integer, List<String>> pfeileJeDistanz) {
        int passen = 0;
        for (int d = 1; d <= r.distanzen(); d++) {
            Rundenvorgabe v = r.distanz(d);
            int pfeile = Math.min(pfeileJeDistanz.getOrDefault(d, List.of()).size(), v.pfeileProDistanz());
            passen += pfeile / v.pfeileProPasse();
            // eine offene Passe beendet die Zählung, spätere Durchgänge zählen erst danach
            if (pfeile < v.pfeileProDistanz()) break;
        }
        return passen;
    }

    /**
     * Die Pfeile nach den ersten {@code passen} Passen, über alle Durchgänge gezählt. Ein Durchgang ohne Pfeil fehlt im
     * Ergebnis.
     */
    public static Map<Integer, List<String>> nachPassen(Rundenvorgabe r, Map<Integer, List<String>> pfeileJeDistanz, int passen) {
        Map<Integer, List<String>> out = new TreeMap<>();
        int rest = passen;
        for (int d = 1; d <= r.distanzen() && rest > 0; d++) {
            Rundenvorgabe v = r.distanz(d);
            List<String> p = pfeileJeDistanz.getOrDefault(d, List.of());
            int anzahl = Math.min(p.size(), Math.min(rest * v.pfeileProPasse(), v.pfeileProDistanz()));
            if (anzahl > 0) out.put(d, List.copyOf(p.subList(0, anzahl)));
            rest -= v.pfeileProDistanz() / v.pfeileProPasse();
        }
        return out;
    }
}
