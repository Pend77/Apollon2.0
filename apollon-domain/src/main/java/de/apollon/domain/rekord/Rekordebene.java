package de.apollon.domain.rekord;

import de.apollon.domain.model.Ebene;

/**
 * Ebene eines Rekords (07 Aufgabe F1). Anders als {@link Ebene} gibt es Weltrekorde. Die Reihenfolge geht von unten
 * nach oben, die Markierung in Ergebnisliste und Monitor nennt die höchste zuerst (07 F2 Punkt 3).
 */
public enum Rekordebene {
    VEREIN("Vereinsrekord", "VR", false),
    KREIS("Kreisrekord", "KR", true),
    BEZIRK("Bezirksrekord", "BR", true),
    LAND("Landesrekord", "LR", true),
    DEUTSCH("Deutscher Rekord", "DR", false),
    WELT("Weltrekord", "WR", false);

    private final String bezeichnung;
    private final String kuerzel;
    private final boolean mitGebiet;

    Rekordebene(String bezeichnung, String kuerzel, boolean mitGebiet) {
        this.bezeichnung = bezeichnung;
        this.kuerzel = kuerzel;
        this.mitGebiet = mitGebiet;
    }

    public String bezeichnung() {
        return bezeichnung;
    }

    /** Kurzzeichen für Listen, z. B. LR (Funktionslandkarte 13.1 „Kennzeichen DR“). */
    public String kuerzel() {
        return kuerzel;
    }

    /**
     * true, wenn zur Ebene ein Gebiet gehört (Kreis Musterstadt, Bezirk Nord, Landesverband). Beim Verein steht dort
     * der Verein, bei Deutschland und der Welt nichts.
     */
    public boolean mitGebiet() {
        return mitGebiet;
    }

    /** Aus einem Text einer Rekordliste: Name des Enums, Kürzel, Bezeichnung oder Wortanfang („Landesrekord“, „Land“). */
    public static java.util.Optional<Rekordebene> ausText(String text) {
        if (text == null || text.isBlank()) return java.util.Optional.empty();
        String t = Rekordliste.normal(text);
        for (Rekordebene e : values()) {
            if (t.equals(Rekordliste.normal(e.name())) || t.equals(Rekordliste.normal(e.kuerzel))
                    || t.equals(Rekordliste.normal(e.bezeichnung))) {
                return java.util.Optional.of(e);
            }
        }
        // „Landesrekorde“, „Bezirk“, „Deutsche Rekorde“, „Welt“
        for (Rekordebene e : values()) {
            String stamm = switch (e) {
                case VEREIN -> "verein";
                case KREIS -> "kreis";
                case BEZIRK -> "bezirk";
                case LAND -> "land";
                case DEUTSCH -> "deutsch";
                case WELT -> "welt";
            };
            if (t.startsWith(stamm)) return java.util.Optional.of(e);
        }
        return java.util.Optional.empty();
    }
}
