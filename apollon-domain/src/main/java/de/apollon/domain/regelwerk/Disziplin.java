package de.apollon.domain.regelwerk;

/** Art des Wettkampfs, bestimmt den Ablauf (Scheiben oder Parcours) und die Grundform der Runde. */
public enum Disziplin {
    SCHEIBE_HALLE("Halle"),
    SCHEIBE_FREI("Im Freien"),
    FELD("Feld"),
    WALD("Wald"),
    DREI_D("3D");

    private final String bezeichnung;

    Disziplin(String bezeichnung) { this.bezeichnung = bezeichnung; }

    public String bezeichnung() { return bezeichnung; }

    /** true für Parcours (Gruppen an Zielen statt Scheiben). */
    public boolean parcours() {
        return this == FELD || this == WALD || this == DREI_D;
    }
}
