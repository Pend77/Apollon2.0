package de.apollon.domain.finale;

import java.util.List;

/**
 * Wertet ein Finalmatch Passe für Passe aus.
 * Bei Gleichstand nach der letzten Passe ist ein Stechen nötig. Der Sieger des Stechens
 * (Pfeil näher am Zentrum) wird von der Oberfläche übergeben und erhält einen Satzpunkt.
 */
public final class Matchwertung {

    public enum Seite { A, B }

    public enum Status { LAEUFT, STECHEN_NOETIG, ENTSCHIEDEN }

    /**
     * @param punkteA Satzpunkte (Satzsystem) oder Gesamtringe (kumulativ)
     * @param sieger  null, solange nicht entschieden
     */
    public record Matchstand(Status status, int punkteA, int punkteB, int geschossenePassen, Seite sieger) {
    }

    private Matchwertung() {
    }

    public static Matchstand werte(Matchformat f, List<Integer> passenA, List<Integer> passenB, Seite stechenSieger) {
        return werte(f, false, passenA, passenB, stechenSieger);
    }

    /**
     * @param finalrunde Halbfinale, Finale oder Platz 3. Bei Feld und 3D (WA) sind das 4 statt 6 Ziele.
     */
    public static Matchstand werte(Matchformat f, boolean finalrunde, List<Integer> passenA, List<Integer> passenB,
                                   Seite stechenSieger) {
        int maxPassen = f.maxPassen(finalrunde);
        if (passenA.size() != passenB.size()) {
            throw new IllegalArgumentException("Beide Seiten brauchen gleich viele Passen.");
        }
        if (passenA.size() > maxPassen) {
            throw new IllegalArgumentException("Höchstens " + maxPassen + (f.parcours() ? " Ziele" : " Passen") + " in diesem Format.");
        }
        int max = f.pfeileProPasse() * f.maxProPfeil();
        int a = 0;
        int b = 0;
        for (int i = 0; i < passenA.size(); i++) {
            int ra = passenA.get(i);
            int rb = passenB.get(i);
            if (ra < 0 || rb < 0 || ra > max || rb > max) {
                throw new IllegalArgumentException("Passe " + (i + 1) + ": Ringe zwischen 0 und " + max + ".");
            }
            if (f.satzsystem()) {
                if (a >= f.siegSatzpunkte() || b >= f.siegSatzpunkte()) {
                    throw new IllegalArgumentException("Das Match war nach Satz " + i + " schon entschieden.");
                }
                if (ra > rb) a += 2;
                else if (rb > ra) b += 2;
                else { a += 1; b += 1; }
            } else {
                a += ra;
                b += rb;
            }
        }
        int n = passenA.size();
        if (f.satzsystem()) {
            if (a >= f.siegSatzpunkte()) return new Matchstand(Status.ENTSCHIEDEN, a, b, n, Seite.A);
            if (b >= f.siegSatzpunkte()) return new Matchstand(Status.ENTSCHIEDEN, a, b, n, Seite.B);
            if (n < maxPassen) return new Matchstand(Status.LAEUFT, a, b, n, null);
        } else {
            if (n < maxPassen) return new Matchstand(Status.LAEUFT, a, b, n, null);
            if (a != b) return new Matchstand(Status.ENTSCHIEDEN, a, b, n, a > b ? Seite.A : Seite.B);
        }
        // Gleichstand nach allen Passen
        if (stechenSieger == null) return new Matchstand(Status.STECHEN_NOETIG, a, b, n, null);
        return stechenSieger == Seite.A
                ? new Matchstand(Status.ENTSCHIEDEN, f.satzsystem() ? a + 1 : a, b, n, Seite.A)
                : new Matchstand(Status.ENTSCHIEDEN, a, f.satzsystem() ? b + 1 : b, n, Seite.B);
    }
}
