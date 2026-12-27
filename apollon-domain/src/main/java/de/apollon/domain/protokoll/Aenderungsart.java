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
    ABSCHLUSS("Abschluss", true),
    /** Einstellung des Turniers, z. B. Name oder Klassen (14 M3). Kein Ergebnis ändert sich dadurch. */
    TURNIER("Turnier", false),
    /** Neuer Rekord aus dem Turnier in den Stamm übernommen (07 F3). Ändert das Turnier nicht. */
    REKORD("Rekord", false),
    /** Persönliche Daten eines Schützen gelöscht (14 M4, 04 Nr. 67). Ringe und Plätze ändern sich nicht. */
    DATENSCHUTZ("Datenschutz", false);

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

    /**
     * Entscheidungen, die erst nach dem amtlichen Aushang der Qualifikation fallen (07 D1, 04_Offene_Fragen Nr. 39):
     * Stechen, Los, Finalgröße, Finale und die Vereinsmannschaften aus W6. Sie stehen erst auf einer Liste, die nach
     * ihnen ausgehängt wurde. Mannschaften aus der Meldung zählen ab ihrer letzten Änderung genauso.
     */
    public boolean nachDerQualifikation() {
        return this == STECHEN || this == LOS || this == FINALGROESSE || this == FINALE || this == MANNSCHAFT;
    }
}
