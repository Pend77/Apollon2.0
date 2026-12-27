package de.apollon.domain.monitor;

/**
 * Was der Monitor zeigt (07 Aufgabe C1). Ohne Festlegung durch das Büro wechselt er selbst:
 * vor dem ersten Ergebnis der Startgruppe den Vorlauf mit dem Scheibenplan, danach die Ergebnisse,
 * ab dem ersten Match eines Finales der Startgruppe das Finale, auch nach dem letzten Match.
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
     * @param finale         ein Finale einer Klasse der Startgruppe läuft oder ist zu Ende geschossen
     */
    public static Monitoransicht ermittle(Monitoransicht festgelegt, boolean hatErgebnis, boolean finale) {
        if (festgelegt != null && festgelegt != AUTOMATISCH) return festgelegt;
        if (finale) return FINALE;
        return hatErgebnis ? ERGEBNISSE : VORLAUF;
    }

    /** Ab so vielen Minuten vor dem Start zeigt der Vorlauf einen Countdown statt der Uhrzeit (07 C1). */
    public static final int COUNTDOWN_MINUTEN = 60;
}
