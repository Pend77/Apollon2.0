package de.apollon.domain.model;

/**
 * Ergebnis einer Distanz oder eine Summe davon.
 * zaehler1 und zaehler2 hängen vom {@link Wertungsschema} ab (z. B. 10er und 9er).
 */
public record Ergebnis(int ringe, int zaehler1, int zaehler2) {

    public static final Ergebnis NULL = new Ergebnis(0, 0, 0);

    public Ergebnis plus(Ergebnis o) {
        return new Ergebnis(ringe + o.ringe, zaehler1 + o.zaehler1, zaehler2 + o.zaehler2);
    }

    /** Vergleich nur nach Ringen und Zählern, absteigend sortierbar über reversed(). */
    public static int vergleiche(Ergebnis a, Ergebnis b) {
        int c = Integer.compare(a.ringe, b.ringe);
        if (c != 0) return c;
        c = Integer.compare(a.zaehler1, b.zaehler1);
        if (c != 0) return c;
        return Integer.compare(a.zaehler2, b.zaehler2);
    }
}
