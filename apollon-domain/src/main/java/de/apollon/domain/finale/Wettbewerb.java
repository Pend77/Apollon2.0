package de.apollon.domain.finale;

/** Wofür ein Finale geschossen wird. Mannschaft und Mixed nur im Freien (SpO 6.5.3.3). */
public enum Wettbewerb {
    EINZEL(""),
    MANNSCHAFT("Mannschaft"),
    MIXED("Mixed");

    private final String bezeichnung;

    Wettbewerb(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() { return bezeichnung; }
}
