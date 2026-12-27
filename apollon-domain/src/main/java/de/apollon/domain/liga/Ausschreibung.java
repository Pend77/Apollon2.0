package de.apollon.domain.liga;

import java.util.List;
import java.util.Locale;

/**
 * Nach welcher Ausschreibung eine Liga schießt (docs/19_Liga.md, M24). RSB-A = Ausschreibung für die Rheinland-,
 * Landesober- und Landesliga Bogensport vom 06.02.2026, sie geht bei diesen Ligen der Ausschreibung des DSB vor.
 */
public enum Ausschreibung {
    RSB, DSB;

    /** Ligen des RSB von oben nach unten (RSB 1.1, RSB-A 5). */
    private static final List<String> STUFEN = List.of("rheinlandliga", "landesoberliga", "landesliga");

    /** Rang einer Stufe, 0 ist die höchste, -1 heißt: keine Liga des RSB. */
    public static int rang(String stufe) {
        String s = stufe == null ? "" : stufe.toLowerCase(Locale.ROOT);
        for (int i = 0; i < STUFEN.size(); i++) if (s.contains(STUFEN.get(i))) return i;
        return -1;
    }

    /**
     * Zählt im direkten Vergleich nur der aktuelle Wettkampftag? Beim RSB ja, erst am letzten zählen alle (RSB-A 2.3 c).
     * Beim DSB zählen immer alle bisherigen (DSB 2.3 c).
     */
    public boolean vergleichNurAktuellerTag(int tag, int wettkampftage) {
        return this == RSB && tag < wettkampftage;
    }

    /** Nur die Ausschreibung des DSB nennt keine anderen Bogenarten als Recurve (RSB-A 2.5, 2.7). */
    public boolean nenntAlleBogenarten() {
        return this == RSB;
    }

    /** Hinweis unter der Abschlusstabelle (RSB-A 5.1 bis 5.5), null wenn es keinen gibt. */
    public String aufAbstieg(String stufe) {
        if (this != RSB) return null;
        String auf = rang(stufe) > 0 ? "Platz 1 und 2 steigen grundsätzlich auf, Platz 7 und 8 steigen grundsätzlich ab" : "Platz 7 und 8 steigen grundsätzlich ab";
        return auf + " (Ausschreibung RSB 5). Die Entscheidung trifft der Ligaleiter.";
    }
}
