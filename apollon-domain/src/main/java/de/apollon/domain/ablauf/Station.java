package de.apollon.domain.ablauf;

/** Die acht Stationen der Ablaufleiste eines Turniers (docs/02_Wizards.md, Leitidee). */
public enum Station {
    TURNIER_ANLEGEN(1, "Turnier anlegen", "Turnier anlegen"),
    TEILNEHMER(2, "Teilnehmer", "Teilnehmer erfassen"),
    SCHEIBENPLAN(3, "Scheibenplan", "Scheibenplan erstellen"),
    DRUCKEN(4, "Drucken", "Listen und Schießzettel drucken"),
    TURNIERTAG(5, "Turniertag", "Ergebnisse eingeben"),
    GLEICHSTAENDE(6, "Gleichstände", "Gleichstände klären"),
    FINALE(7, "Finale", "Finale schießen"),
    ABSCHLUSS(8, "Abschluss", "Turnier abschließen");

    private final int nummer;
    private final String titel;
    private final String naechsterSchritt;

    Station(int nummer, String titel, String naechsterSchritt) {
        this.nummer = nummer;
        this.titel = titel;
        this.naechsterSchritt = naechsterSchritt;
    }

    public int nummer() { return nummer; }
    public String titel() { return titel; }

    /** Text für "Als Nächstes: ..." */
    public String naechsterSchritt() { return naechsterSchritt; }
}
