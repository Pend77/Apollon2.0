package de.apollon.domain.model;

/**
 * Ebene einer Meisterschaft. Gebraucht für das folgende Sportjahr (SpO 0.1.5), später für die Meldekette
 * (04_Offene_Fragen Nr. 3) und für Rekorde (SpO 0.14).
 */
public enum Ebene {
    VEREIN("Vereinsmeisterschaft"),
    KREIS("Kreismeisterschaft"),
    BEZIRK("Bezirksmeisterschaft"),
    LAND("Landesmeisterschaft"),
    DEUTSCH("Deutsche Meisterschaft");

    private final String bezeichnung;

    Ebene(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() {
        return bezeichnung;
    }

    /** true unterhalb der Landesmeisterschaft (SpO 0.1.5). */
    public boolean unterhalbLand() {
        return ordinal() < LAND.ordinal();
    }
}
