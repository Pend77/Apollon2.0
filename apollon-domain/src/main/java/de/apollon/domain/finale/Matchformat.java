package de.apollon.domain.finale;

/**
 * Matchformate der Finalrunden nach SpO 6.4.3.2 und 6.5.3.2/6.5.3.3 (Stand 01.01.2027).
 */
public enum Matchformat {
    /** Recurve, Blank, Lang: Sätze zu 3 Pfeilen, max. 5 Sätze, Sieg bei 6 Satzpunkten. */
    EINZEL_SATZ(true, 3, 5, 6),
    /** Compound: 5 Passen zu 3 Pfeilen, höchste Gesamtringzahl gewinnt. */
    EINZEL_KUMULATIV(false, 3, 5, 0),
    /** Mannschaft Recurve: Sätze zu 6 Pfeilen (2 je Schütze), max. 4 Sätze, Sieg bei 5 Satzpunkten. */
    TEAM_SATZ(true, 6, 4, 5),
    /** Mixed Recurve: Sätze zu 4 Pfeilen, sonst wie Mannschaft. */
    MIXED_SATZ(true, 4, 4, 5),
    /** Mannschaft Compound: 4 Passen kumulativ (SpO 6.5.3.3.8). Pfeilzahl je Passe angenommen wie Recurve. */
    TEAM_KUMULATIV(false, 6, 4, 0),
    /** Mixed Compound: 4 Passen kumulativ. Pfeilzahl je Passe angenommen wie Recurve. */
    MIXED_KUMULATIV(false, 4, 4, 0);

    private final boolean satzsystem;
    private final int pfeileProPasse;
    private final int maxPassen;
    private final int siegSatzpunkte;

    Matchformat(boolean satzsystem, int pfeileProPasse, int maxPassen, int siegSatzpunkte) {
        this.satzsystem = satzsystem;
        this.pfeileProPasse = pfeileProPasse;
        this.maxPassen = maxPassen;
        this.siegSatzpunkte = siegSatzpunkte;
    }

    public boolean satzsystem() { return satzsystem; }
    public int pfeileProPasse() { return pfeileProPasse; }
    public int maxPassen() { return maxPassen; }
    public int siegSatzpunkte() { return siegSatzpunkte; }
}
