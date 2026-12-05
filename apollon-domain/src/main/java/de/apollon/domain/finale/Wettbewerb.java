package de.apollon.domain.finale;

/** Wofür ein Finale geschossen wird. Mannschaft und Mixed nur im Freien (SpO 6.5.3.3). */
public enum Wettbewerb {
    EINZEL(""),
    MANNSCHAFT("Mannschaft"),
    MIXED("Mixed"),
    /** DBSV Feld, Wald, FeWa und 3D: ein Finale über alle Bogenklassen (WKO 7.5). */
    GESAMT("aller Bogenklassen");

    private final String bezeichnung;

    Wettbewerb(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() { return bezeichnung; }
}
