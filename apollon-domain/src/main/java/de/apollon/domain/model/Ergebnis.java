package de.apollon.domain.model;

/**
 * Ergebnis einer Distanz oder eine Summe davon.
 * Was zaehler1 bis zaehler3 zählen, legt die {@link de.apollon.domain.regelwerk.Gleichstandsregel} des Regelwerks fest
 * (z. B. DSB Halle 10er und 9er, DFBV Treffer, X und 5er). Der dritte Zähler ist nur beim DFBV belegt, sonst 0.
 */
public record Ergebnis(int ringe, int zaehler1, int zaehler2, int zaehler3) {

    public static final Ergebnis NULL = new Ergebnis(0, 0, 0, 0);

    public Ergebnis(int ringe, int zaehler1, int zaehler2) {
        this(ringe, zaehler1, zaehler2, 0);
    }

    public Ergebnis plus(Ergebnis o) {
        return new Ergebnis(ringe + o.ringe, zaehler1 + o.zaehler1, zaehler2 + o.zaehler2, zaehler3 + o.zaehler3);
    }

    /** Zähler nach Feldnummer 1 bis 3. */
    public int zaehler(int feld) {
        return switch (feld) {
            case 1 -> zaehler1;
            case 2 -> zaehler2;
            case 3 -> zaehler3;
            default -> throw new IllegalArgumentException("Zähler 1 bis 3");
        };
    }

    /** Vergleich nur nach Ringen und Zählern, absteigend sortierbar über reversed(). */
    public static int vergleiche(Ergebnis a, Ergebnis b) {
        int c = Integer.compare(a.ringe, b.ringe);
        if (c != 0) return c;
        c = Integer.compare(a.zaehler1, b.zaehler1);
        if (c != 0) return c;
        c = Integer.compare(a.zaehler2, b.zaehler2);
        if (c != 0) return c;
        return Integer.compare(a.zaehler3, b.zaehler3);
    }
}
