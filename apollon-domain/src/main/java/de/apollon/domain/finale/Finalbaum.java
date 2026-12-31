package de.apollon.domain.finale;

import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.model.Bogenart;

/**
 * Aufbau des Finalbaums einer Klasse (Wizard 7). Runde 1 ist die erste Runde des Felds,
 * die letzte Runde ist das Finale. Runde 0 ist das Match um Platz 3 zwischen den Verlierern der Halbfinals.
 */
public final class Finalbaum {

    /** Wohin der Sieger eines Matches kommt. */
    public record Ziel(int runde, int nummer, Seite seite) {
    }

    private Finalbaum() {
    }

    /** SpO 6.4.3.2.5 und 6.5.3.2.5: Recurve, Blank und Lang im Satzsystem. 6.4.3.2.6 und 6.5.3.2.6: Compound kumulativ. */
    public static Matchformat einzelformat(Bogenart bogen) {
        return bogen == Bogenart.COMPOUND ? Matchformat.EINZEL_KUMULATIV : Matchformat.EINZEL_SATZ;
    }

    /** Runden bis zum Finale. Felder mit Freilosen (WA 24) zählen wie ihr Baum (32). */
    public static int runden(int groesse) {
        return Integer.numberOfTrailingZeros(Finaltabelle.baum(groesse));
    }

    public static int matches(int groesse, int runde) {
        return runde == 0 ? 1 : Finaltabelle.baum(groesse) >> runde;
    }

    /** Sieger eines Matches: Match 1 und 2 gehen in Match 1 der nächsten Runde (A und B), 3 und 4 in Match 2 usw. */
    public static Ziel sieger(int groesse, int runde, int nummer) {
        if (runde == 0 || runde >= runden(groesse)) return null;
        return new Ziel(runde + 1, (nummer + 1) / 2, nummer % 2 == 1 ? Seite.A : Seite.B);
    }

    /**
     * Aus welchen Matches die Seiten eines Matches kommen, A zuerst. Runde 1 hat keine, das Match um Platz 3 bekommt
     * die Verlierer der beiden Halbfinals.
     */
    public static java.util.List<Ziel> vorgaenger(int groesse, int runde, int nummer) {
        if (runde == 1) return java.util.List.of();
        int r = runde == 0 ? runden(groesse) - 1 : runde - 1;
        int n = runde == 0 ? 1 : nummer;
        if (r < 1) return java.util.List.of();
        return java.util.List.of(new Ziel(r, 2 * n - 1, Seite.A), new Ziel(r, 2 * n, Seite.B));
    }

    /** Verlierer der Halbfinals schießen um Platz 3. */
    public static Ziel verlierer(int groesse, int runde, int nummer) {
        if (runde != runden(groesse) - 1 || runde < 1) return null;
        return new Ziel(0, 1, nummer == 1 ? Seite.A : Seite.B);
    }

    public static String rundenname(int groesse, int runde) {
        if (runde == 0) return "Um Platz 3";
        return switch (matches(groesse, runde)) {
            case 1 -> "Finale";
            case 2 -> "Halbfinale";
            case 4 -> "Viertelfinale";
            case 8 -> "Achtelfinale";
            default -> "1/" + matches(groesse, runde) + "-Finale";
        };
    }

    /**
     * Rundenname für Laufleiste und Finalbaum (07 C4): 1/16-Finale, Achtelfinale, Viertelfinale, Halbfinale, Bronze,
     * Gold. Anders als {@link #rundenname} heißen die Medaillenmatches nach der Medaille.
     */
    public static String medaillenname(int groesse, int runde) {
        if (runde == 0) return "Bronze";
        return matches(groesse, runde) == 1 ? "Gold" : rundenname(groesse, runde);
    }

    /**
     * Zahl der Plätze einer Runde: 8 im Viertelfinale, 4 im Halbfinale, 2 im Finale, 3 beim Match um Platz 3. Anders als
     * die Nummer der Runde bleibt sie gleich, wenn sich die Größe des Finales ändert.
     */
    public static int feld(int groesse, int runde) {
        return runde == 0 ? 3 : 2 * matches(groesse, runde);
    }

    /**
     * Endplatz eines Verlierers. Verlierer einer Runde mit n Matches teilen sich Platz n + 1
     * (z. B. Viertelfinale: Platz 5). Finale und Platz 3 entscheiden die Plätze 1 bis 4.
     */
    public static int platzVerlierer(int groesse, int runde) {
        if (runde == 0) return 4;
        if (runde == runden(groesse)) return 2;
        return matches(groesse, runde) + 1;
    }
}
