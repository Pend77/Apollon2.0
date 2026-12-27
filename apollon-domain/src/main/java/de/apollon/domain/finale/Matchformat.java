package de.apollon.domain.finale;

/**
 * Matchformate der Finalrunden nach SpO 6.4.3.2 und 6.5.3.2/6.5.3.3 (Stand 01.01.2027) und World Archery
 * Book 2, 4.5.2.5 und 4.5.2.6 (Feld und 3D). Bei Feld und 3D ist eine "Passe" ein Ziel.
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
    MIXED_KUMULATIV(false, 4, 4, 0),
    /**
     * WA Feld: Elimination über 6 Ziele zu 3 Pfeilen (Book 2, 4.5.2.5.1), Halbfinale und Medaillen über 4 Ziele
     * (4.5.2.6). Ringe zählen, Pfeilwerte 6 bis 1.
     */
    PARCOURS_FELD(false, 3, 6, 0, 4, 6),
    /** WA 3D: Elimination über 6 Ziele zu 2 Pfeilen (Book 2, 4.5.2.5.2), danach 4 Ziele (4.5.2.6). Werte bis 11. */
    PARCOURS_3D(false, 2, 6, 0, 4, 11),
    /** WA Feld, Mannschaft: immer 4 Ziele zu 3 Pfeilen, einer je Mitglied (Book 2, 4.5.2.7 und Book 4, 20.3.2). */
    PARCOURS_FELD_TEAM(false, 3, 4, 0, 4, 6),
    /** WA Feld, Mixed: 4 Ziele zu 4 Pfeilen, zwei je Mitglied (Book 2, 4.5.2.7 und Book 4, 20.3.3). */
    PARCOURS_FELD_MIXED(false, 4, 4, 0, 4, 6),
    /** WA 3D, Mannschaft (4 Schützen) und Mixed: 4 Ziele zu 4 Pfeilen (Book 2, 4.5.2.7 und Book 4, 20.3.2, 20.3.3). */
    PARCOURS_3D_TEAM(false, 4, 4, 0, 4, 11),
    /** DBSV Feldfinale: 4 Pfeile, einer je Stand, Ringe zählen (WKO 7.5). Feldauflage bis 6. */
    DBSV_FELD(false, 1, 4, 0, 4, 6),
    /** DBSV Wald, FeWa und 3D: 4 Pfeile, einer je Stand (WKO 8.6, 9.5, 10.8). Tierbild bis 15. */
    DBSV_TIER(false, 1, 4, 0, 4, 15);

    private final boolean satzsystem;
    private final int pfeileProPasse;
    private final int maxPassen;
    private final int siegSatzpunkte;
    private final int maxPassenFinalrunden;
    private final int maxProPfeil;

    Matchformat(boolean satzsystem, int pfeileProPasse, int maxPassen, int siegSatzpunkte) {
        this(satzsystem, pfeileProPasse, maxPassen, siegSatzpunkte, maxPassen, 10);
    }

    Matchformat(boolean satzsystem, int pfeileProPasse, int maxPassen, int siegSatzpunkte, int maxPassenFinalrunden,
                int maxProPfeil) {
        this.satzsystem = satzsystem;
        this.pfeileProPasse = pfeileProPasse;
        this.maxPassen = maxPassen;
        this.siegSatzpunkte = siegSatzpunkte;
        this.maxPassenFinalrunden = maxPassenFinalrunden;
        this.maxProPfeil = maxProPfeil;
    }

    public boolean satzsystem() { return satzsystem; }
    public int pfeileProPasse() { return pfeileProPasse; }
    public int maxPassen() { return maxPassen; }
    public int siegSatzpunkte() { return siegSatzpunkte; }
    /** Höchster Wert eines Pfeils. */
    public int maxProPfeil() { return maxProPfeil; }

    /**
     * Passen bzw. Ziele eines Matches.
     *
     * @param finalrunde true für Halbfinale, Finale und das Match um Platz 3
     */
    public int maxPassen(boolean finalrunde) {
        return finalrunde ? maxPassenFinalrunden : maxPassen;
    }

    /** Ziele statt Passen (Feld und 3D). */
    public boolean parcours() {
        return switch (this) {
            case PARCOURS_FELD, PARCOURS_3D, PARCOURS_FELD_TEAM, PARCOURS_FELD_MIXED, PARCOURS_3D_TEAM, DBSV_FELD, DBSV_TIER -> true;
            default -> false;
        };
    }
}
