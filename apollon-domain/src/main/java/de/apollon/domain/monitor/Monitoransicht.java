package de.apollon.domain.monitor;

/**
 * Was der Monitor zeigt (07 Aufgabe C1). Ohne Festlegung durch das Büro wechselt er selbst:
 * vor dem ersten Ergebnis der Startgruppe den Vorlauf mit dem Scheibenplan, danach die Ergebnisse,
 * solange ein Finale der Startgruppe läuft das Finale.
 */
public enum Monitoransicht {
    AUTOMATISCH("Selbst wechseln"),
    VORLAUF("Scheibenplan und Startzeit"),
    ERGEBNISSE("Ergebnisse"),
    FINALE("Finale");

    private final String bezeichnung;

    Monitoransicht(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() {
        return bezeichnung;
    }

    /**
     * Ansicht, die der Monitor jetzt zeigt.
     *
     * @param festgelegt     vom Büro in Station 5 gewählt, null oder AUTOMATISCH = selbst wechseln
     * @param hatErgebnis    die Startgruppe hat mindestens einen Pfeil oder eine Summe
     * @param finaleLaeuft   ein Finale einer Klasse der Startgruppe hat begonnen und ist nicht fertig
     */
    public static Monitoransicht ermittle(Monitoransicht festgelegt, boolean hatErgebnis, boolean finaleLaeuft) {
        if (festgelegt != null && festgelegt != AUTOMATISCH) return festgelegt;
        if (finaleLaeuft) return FINALE;
        return hatErgebnis ? ERGEBNISSE : VORLAUF;
    }

    /** Ab so vielen Minuten vor dem Start zeigt der Vorlauf einen Countdown statt der Uhrzeit (07 C1). */
    public static final int COUNTDOWN_MINUTEN = 60;
}
