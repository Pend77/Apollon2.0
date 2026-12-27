package de.apollon.domain.regelwerk;

/**
 * Farbe des Abschusspflocks im Feld und im 3D. Wer vom selben Pflock schießt, kann in eine Gruppe
 * (WA Book 2, 4.5.2.2 und 4.5.2.3).
 */
public enum Pflock {
    GELB("Gelb"),
    /** DBSV WKO 7.2.2. */
    WEISS("Weiß"),
    BLAU("Blau"),
    ROT("Rot"),
    /** DFBV 6.7.3.4: Schüler. */
    SCHWARZ("Schwarz");

    private final String bezeichnung;

    Pflock(String bezeichnung) { this.bezeichnung = bezeichnung; }

    public String bezeichnung() { return bezeichnung; }

    /** Gleicher Pflock heißt gleiche Gruppe, Schlüssel für {@link Regelwerksdefinition#einheit}. */
    public String einheit() { return "Pflock|" + name(); }
}
