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
 * Bleiben in mehreren Klassen Schützen übrig, die vom selben Pflock schießen, bilden sie gemeinsame Gruppen
 * (04 Nr. 10, 14 M6). Startnummern bleiben erhalten, nur der Startplatz ändert sich.
 */
public final class Umgruppierung {

    /** @param einheit wer sich eine Gruppe teilen darf, im Parcours der Pflock */
    public record Eintrag(String id, String einheit, String klasse, Ergebnis ergebnisTag1) {
        public Eintrag(String id, String klasse, Ergebnis ergebnisTag1) {
            this(id, klasse, klasse, ergebnisTag1);
        }
    }

    private static final char[] POSITIONEN = {'A', 'B', 'C', 'D', 'E', 'F'};

    private Umgruppierung() {
    }

    /** @param eintraege in der gewünschten Klassenreihenfolge */
    public static Map<String, Startplatz> nachErgebnis(List<Eintrag> eintraege, int proGruppe, int startGruppe) {
        int m = Math.max(1, Math.min(6, proGruppe));
        Map<String, Map<String, List<Eintrag>>> jeEinheit = new LinkedHashMap<>();
        for (Eintrag e : eintraege) {
            jeEinheit.computeIfAbsent(e.einheit(), k -> new LinkedHashMap<>()).computeIfAbsent(e.klasse(), k -> new ArrayList<>()).add(e);
        }
        Map<String, Startplatz> out = new HashMap<>();
        int gruppe = startGruppe;
        for (Map<String, List<Eintrag>> klassen : jeEinheit.values()) {
            List<Eintrag> uebrig = new ArrayList<>();
            for (List<Eintrag> liste : klassen.values()) {
                List<Eintrag> sortiert = new ArrayList<>(liste);
                Comparator<Eintrag> c = Comparator.comparing(Eintrag::ergebnisTag1,
                        Comparator.nullsLast((Ergebnis a, Ergebnis b) -> Ergebnis.vergleiche(b, a)));
                sortiert.sort(c);
                int volle = sortiert.size() / m * m;
                for (int i = 0; i < volle; i += m) setze(out, sortiert.subList(i, i + m), gruppe++);
                uebrig.addAll(sortiert.subList(volle, sortiert.size()));
            }
            // Gleich große Gruppen statt einer vollen und einem Schützen allein
            int anzahl = (uebrig.size() + m - 1) / m;
            int von = 0;
            for (int g = 0; g < anzahl; g++) {
                int bis = von + uebrig.size() / anzahl + (g < uebrig.size() % anzahl ? 1 : 0);
                setze(out, uebrig.subList(von, bis), gruppe++);
                von = bis;
            }
        }
        return out;
    }

    private static void setze(Map<String, Startplatz> out, List<Eintrag> gruppe, int nummer) {
        for (int i = 0; i < gruppe.size(); i++) out.put(gruppe.get(i).id(), new Startplatz(nummer, POSITIONEN[i]));
    }
}
