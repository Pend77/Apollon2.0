package de.apollon.domain.model;

/**
 * Die vier Turniertypen aus Apollon 11.
 * Eine "Distanz" ist ein Teil eines Durchgangs (Halle 2 x 30 Pfeile, Freiluft bis 4 x 36 Pfeile,
 * Feld Runde bekannt und unbekannt, 3D zwei Runden).
 * Die Pfeilzahl hier ist nur die Vorgabe des Typs. Was ein Schütze tatsächlich schießt und welche Werte erlaubt
 * sind, steht in {@link de.apollon.domain.planung.Rundenvorgabe}.
 */
public enum Turniertyp {
    HALLE("Halle", 2, 2, 30, 60, Wertungsschema.HALLE),
    FREILUFT("Im Freien", 2, 4, 36, 60, Wertungsschema.FREILUFT),
    /** SpO 6.6.2: 24 Scheiben mit je 3 Pfeilen, je Distanz 12 Scheiben (bekannt, unbekannt). */
    FELD("Feld", 2, 2, 36, 80, Wertungsschema.FELD),
    /** SpO 6.7.2: Meisterschaftsrunde 24 Ziele mit je 2 Pfeilen, je Distanz 12 Ziele. */
    DREI_D("3D", 2, 2, 24, 80, Wertungsschema.DREI_D);

    private final String bezeichnung;
    private final int standardDistanzen;
    private final int maxDistanzen;
    private final int pfeileProDistanz;
    private final int maxScheibenProDurchgang;
    private final Wertungsschema schema;

    Turniertyp(String bezeichnung, int standardDistanzen, int maxDistanzen, int pfeileProDistanz,
               int maxScheibenProDurchgang, Wertungsschema schema) {
        this.bezeichnung = bezeichnung;
        this.standardDistanzen = standardDistanzen;
        this.maxDistanzen = maxDistanzen;
        this.pfeileProDistanz = pfeileProDistanz;
        this.maxScheibenProDurchgang = maxScheibenProDurchgang;
        this.schema = schema;
    }

    public String bezeichnung() { return bezeichnung; }
    public int standardDistanzen() { return standardDistanzen; }
    public int maxDistanzen() { return maxDistanzen; }
    public int pfeileProDistanz() { return pfeileProDistanz; }
    public int maxScheibenProDurchgang() { return maxScheibenProDurchgang; }
    public Wertungsschema schema() { return schema; }

    /** Finalrunden gibt es nur in der Halle und im Freien (SpO 6.4.3.2, 6.5.3.2). */
    public boolean finaleMoeglich() {
        return this == HALLE || this == FREILUFT;
    }

    /**
     * Pfeile je Passe für den Schießzettel: Halle 3, im Freien 6, Feld 3 je Ziel, 3D 2 je Ziel (SpO 6.7.2).
     */
    public int pfeileProPasse() {
        return switch (this) {
            case HALLE, FELD -> 3;
            case FREILUFT -> 6;
            case DREI_D -> 2;
        };
    }

    /** Größte Gruppe je Scheibe bzw. Ziel: Halle/Freiluft 4 (6.3.2.3), Feld 4 (6.6.7.2), 3D 6 (6.7.8.2). */
    public int maxSchuetzenProScheibe() {
        return this == DREI_D ? 6 : 4;
    }

    /** Apollon erlaubt maximal sechs Durchgänge je Turnier. */
    public static final int MAX_DURCHGAENGE = 6;
}
