package de.apollon.domain.model;

/**
 * Bogenarten mit Basis der Wettbewerbsziffer nach DSB SpO Teil 6.1.1 (Stand 01.01.2027).
 * Eine Bogenart ohne Ziffer für einen Turniertyp wird dort nicht angeboten.
 */
public enum Bogenart {
    //            Bezeichnung        Halle   Freiluft Feld    3D
    RECURVE("Recurve", "6.20", "6.10", "6.30", "6.60"),
    COMPOUND("Compound", "6.25", "6.15", "6.50", "6.65"),
    BLANKBOGEN("Blankbogen", "6.26", "6.16", "6.40", "6.66"),
    /** Halle 6.27 stammt aus der Wettkampf App und ist in der SpO-Übersicht 6.1.1 nicht bestätigt. */
    LANGBOGEN("Langbogen", "6.27", null, null, "6.67"),
    TRADITIONELL("Traditioneller Bogen", null, null, null, "6.68");

    private final String bezeichnung;
    private final String halle;
    private final String freiluft;
    private final String feld;
    private final String dreiD;

    Bogenart(String bezeichnung, String halle, String freiluft, String feld, String dreiD) {
        this.bezeichnung = bezeichnung;
        this.halle = halle;
        this.freiluft = freiluft;
        this.feld = feld;
        this.dreiD = dreiD;
    }

    public String bezeichnung() { return bezeichnung; }

    /** Basis der SpO-Ziffer oder null, wenn die Bogenart beim Typ nicht ausgeschrieben ist. */
    public String spoBasis(Turniertyp typ) {
        return switch (typ) {
            case HALLE -> halle;
            case FREILUFT -> freiluft;
            case FELD -> feld;
            case DREI_D -> dreiD;
        };
    }

    public boolean angeboten(Turniertyp typ) {
        return spoBasis(typ) != null;
    }
}
