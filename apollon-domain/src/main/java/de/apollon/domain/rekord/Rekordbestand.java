package de.apollon.domain.rekord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Welcher Rekord gilt und welcher ist abgelöst (07 Aufgabe F1 Punkt 4, Funktionslandkarte 15 „Rekordliste alt und
 * neu“). Abgelöste Rekorde bleiben im Stamm und zeigen auf ihren Nachfolger.
 * <p>
 * Regel: Rekorde mit gleichem {@link Rekord.Schluessel} bilden eine Kette nach dem Tag, ab dem sie gelten, bei
 * gleichem Tag nach den Ringen. Jeder Rekord wird vom nächsten in der Kette abgelöst. Gleicher Tag und gleiche Ringe
 * sind gemeinsame Halter (World Archery Book 2, Art. 5), keiner löst den anderen ab. Ob ein Ergebnis überhaupt ein
 * Rekord ist, entscheidet erst die Rekordprüfung in Aufgabe F2. Hier zählt nur, was im Stamm steht.
 */
public final class Rekordbestand {

    private Rekordbestand() {
    }

    /**
     * @param rekorde alle Rekorde des Stamms, jeder mit id
     * @return id eines abgelösten Rekords zur id seines Nachfolgers. Geltende Rekorde fehlen.
     */
    public static Map<Long, Long> abloesungen(List<Rekord> rekorde) {
        Map<Rekord.Schluessel, List<Rekord>> ketten = new LinkedHashMap<>();
        for (Rekord r : rekorde) {
            Objects.requireNonNull(r.id(), "id");
            ketten.computeIfAbsent(r.schluessel(), k -> new ArrayList<>()).add(r);
        }
        Map<Long, Long> out = new HashMap<>();
        Comparator<Rekord> reihenfolge = Comparator.comparing(Rekord::ab).thenComparingInt(Rekord::ringe)
                .thenComparing(Rekord::id);
        for (List<Rekord> kette : ketten.values()) {
            kette.sort(reihenfolge);
            // Stufen: gemeinsame Halter stehen zusammen
            List<List<Rekord>> stufen = new ArrayList<>();
            for (Rekord r : kette) {
                List<Rekord> letzte = stufen.isEmpty() ? null : stufen.get(stufen.size() - 1);
                if (letzte != null && letzte.get(0).ab().equals(r.ab()) && letzte.get(0).ringe() == r.ringe()) {
                    letzte.add(r);
                } else {
                    stufen.add(new ArrayList<>(List.of(r)));
                }
            }
            for (int i = 0; i + 1 < stufen.size(); i++) {
                long nachfolger = stufen.get(i + 1).get(0).id();
                for (Rekord r : stufen.get(i)) out.put(r.id(), nachfolger);
            }
        }
        return out;
    }

    /** Die geltenden Rekorde, gemeinsame Halter alle. */
    public static List<Rekord> geltende(List<Rekord> rekorde) {
        Map<Long, Long> abgeloest = abloesungen(rekorde);
        return rekorde.stream().filter(r -> !abgeloest.containsKey(r.id())).toList();
    }
}
