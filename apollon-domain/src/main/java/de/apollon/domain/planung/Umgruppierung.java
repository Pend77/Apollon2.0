package de.apollon.domain.planung;

import de.apollon.domain.model.Ergebnis;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Umgruppieren beim Feld für den zweiten Tag (Apollon Handbuch Kapitel 20).
 * Je Klasse werden die Schützen nach dem Ergebnis von Tag 1 sortiert und
 * der Reihe nach zu Gruppen zusammengefasst. Die Besten schießen zusammen.
 * Startnummern bleiben erhalten, nur der Startplatz ändert sich.
 */
public final class Umgruppierung {

    public record Eintrag(String id, String klasse, Ergebnis ergebnisTag1) {
    }

    private static final char[] POSITIONEN = {'A', 'B', 'C', 'D', 'E', 'F'};

    private Umgruppierung() {
    }

    /** @param eintraege in der gewünschten Klassenreihenfolge */
    public static Map<String, Startplatz> nachErgebnis(List<Eintrag> eintraege, int proGruppe, int startGruppe) {
        int m = Math.max(1, Math.min(6, proGruppe));
        Map<String, List<Eintrag>> jeKlasse = new LinkedHashMap<>();
        for (Eintrag e : eintraege) jeKlasse.computeIfAbsent(e.klasse(), k -> new ArrayList<>()).add(e);
        Map<String, Startplatz> out = new HashMap<>();
        int gruppe = startGruppe;
        for (List<Eintrag> liste : jeKlasse.values()) {
            List<Eintrag> sortiert = new ArrayList<>(liste);
            Comparator<Eintrag> c = Comparator.comparing(Eintrag::ergebnisTag1,
                    Comparator.nullsLast((Ergebnis a, Ergebnis b) -> Ergebnis.vergleiche(b, a)));
            sortiert.sort(c);
            for (int i = 0; i < sortiert.size(); i++) {
                out.put(sortiert.get(i).id(), new Startplatz(gruppe + i / m, POSITIONEN[i % m]));
            }
            gruppe += (sortiert.size() + m - 1) / m;
        }
        return out;
    }
}
