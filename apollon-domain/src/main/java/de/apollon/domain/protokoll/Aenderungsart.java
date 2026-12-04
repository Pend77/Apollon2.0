package de.apollon.domain.protokoll;

/**
 * Was geändert wurde (07_Neue_Anforderungen A2). Dient als Filter "Art" auf der Seite Änderungen.
 * <p>
 * {@code wirktAufErgebnisliste}: Die Änderung kann eine ausgehängte Ergebnisliste falsch machen. Nur dann verlangt
 * eine Korrektur nach dem Aushang eine Begründung. Startplatz, Auflage und Zettelwerte stehen nicht auf der Ergebnisliste.
 */
public enum Aenderungsart {
    ERGEBNIS("Ergebnis", true),
    /** Zettel berichtigt, weil das Tablet gilt. Gilt der Zettel, ändert sich das Ergebnis (Art ERGEBNIS). */
    ZETTEL("Zettel", false),
    TEILNEHMER("Teilnehmer", true),
    KLASSE("Klasse", true),
    STARTGRUPPE("Startgruppe", true),
    STARTPLATZ("Startplatz", false),
    AUFLAGE("Auflage", false),
    ABMELDUNG("Abmeldung", true),
    MANNSCHAFT("Mannschaft", true),
    STECHEN("Stechen", true),
    LOS("Los", true),
    FINALGROESSE("Finalgröße", true),
    FINALE("Finale", true),
    ABSCHLUSS("Abschluss", true);

    private final String bezeichnung;
    private final boolean wirktAufErgebnisliste;

    Aenderungsart(String bezeichnung, boolean wirktAufErgebnisliste) {
        this.bezeichnung = bezeichnung;
        this.wirktAufErgebnisliste = wirktAufErgebnisliste;
    }

    public String bezeichnung() {
        return bezeichnung;
    }

    public boolean wirktAufErgebnisliste() {
        return wirktAufErgebnisliste;
    }
}
