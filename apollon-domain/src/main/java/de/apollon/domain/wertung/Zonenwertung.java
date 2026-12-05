package de.apollon.domain.wertung;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Wertung "Treffer nach Pfeil" (07 Aufgabe B3.3): Je Ziel wird erfasst, mit dem wievielten Pfeil welche Zone
 * getroffen wurde. Der erste Treffer zählt, danach wird auf dieses Ziel nicht mehr geschossen.
 * Gespeichert wird der Wert aus der Tabelle, z. B. "10X" (DBSV Wald, 2. Pfeil in der inneren Killzone).
 * Kein Treffer ist "M". Der Pfeilwert ist die Zahl am Anfang, siehe {@link Pfeilwertung#ringe(String)}.
 *
 * @param zonen Namen der Zonen von innen nach außen, z. B. "Innere Killzone", "Äußere Killzone", "Körper"
 * @param werte je Pfeilnummer (1., 2., 3. Pfeil) die Werte der Zonen in derselben Reihenfolge
 */
public record Zonenwertung(List<String> zonen, List<List<String>> werte) {

    public Zonenwertung {
        zonen = List.copyOf(zonen);
        werte = werte.stream().map(List::copyOf).toList();
        if (werte.isEmpty()) throw new IllegalArgumentException("Mindestens ein Pfeil");
        for (List<String> w : werte) {
            if (w.size() != zonen.size()) throw new IllegalArgumentException("Je Pfeil ein Wert für jede Zone");
        }
    }

    /** Zahl der Pfeile je Ziel. */
    public int pfeile() {
        return werte.size();
    }

    /**
     * Wert eines Treffers.
     *
     * @param pfeil Nummer des Pfeils, der getroffen hat, ab 1
     * @param zone  Name der Zone
     */
    public String wert(int pfeil, String zone) {
        if (pfeil < 1 || pfeil > pfeile()) {
            throw new IllegalArgumentException("Auf ein Ziel werden höchstens " + pfeile() + " Pfeile geschossen.");
        }
        int z = zonen.indexOf(zone);
        if (z < 0) throw new IllegalArgumentException("Die Zone " + zone + " gibt es hier nicht.");
        return werte.get(pfeil - 1).get(z);
    }

    /** Alle möglichen Werte, nach Pfeil und Zone geordnet, zuletzt M (kein Treffer). */
    public List<String> alleWerte() {
        Set<String> s = new LinkedHashSet<>();
        werte.forEach(w -> w.forEach(x -> s.add(x.toUpperCase(Locale.ROOT))));
        s.add("M");
        return new ArrayList<>(s);
    }
}
