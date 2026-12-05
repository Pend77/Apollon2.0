package de.apollon.domain.regelwerk;

/** Einheit der Entfernungen einer Runde. IFAA und DFBV messen in Yards und Feet (DFBV 6.6, 6.7). */
public enum Entfernungseinheit {
    METER("m"),
    YARD("yd");

    private final String kurz;

    Entfernungseinheit(String kurz) { this.kurz = kurz; }

    public String kurz() { return kurz; }
}
