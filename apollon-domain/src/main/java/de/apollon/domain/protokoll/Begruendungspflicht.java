package de.apollon.domain.protokoll;

/**
 * Wann eine Änderung eine Begründung braucht (07_Neue_Anforderungen A2, Entscheidungen 04_Offene_Fragen Nr. 33 und 34).
 * Keine Regel der SpO, sondern Schutz gegen Regress: Wer eine ausgehängte Liste ändert, muss sagen warum.
 * <ul>
 *     <li>Nach dem Abschluss des Turniers: jede Änderung mit Begründung und Bestätigung.</li>
 *     <li>Nach dem Aushang einer Ergebnisliste: Korrekturen eines vorhandenen Wertes, der auf der Liste wirkt und
 *     dessen Startgruppe (oder die Gesamtliste) ausgehängt ist. Neue Eingaben, z. B. der nächsten Startgruppe oder
 *     das erste Stechen, brauchen keine.</li>
 *     <li>Sonst keine. Protokolliert wird trotzdem.</li>
 * </ul>
 */
public final class Begruendungspflicht {

    public enum Stufe { KEINE, BEGRUENDUNG, BESTAETIGUNG }

    /** Frage des Dialogs in der Oberfläche. */
    public static final String FRAGE = "Warum wird das geändert?";

    /** Die Oberfläche fragt nach und schickt die Anfrage noch einmal mit Begründung. */
    public static final class Fehlt extends RuntimeException {
        private final Stufe stufe;

        Fehlt(Stufe stufe, String text) {
            super(text);
            this.stufe = stufe;
        }

        public Stufe stufe() {
            return stufe;
        }
    }

    private Begruendungspflicht() {
    }

    /**
     * @param korrektur    ein vorhandener Wert wird überschrieben oder entfernt
     * @param ausgehaengt  die Startgruppe des Betroffenen oder die Gesamtliste hängt aus
     * @param abgeschlossen das Turnier ist abgeschlossen
     */
    public static Stufe stufe(Aenderungsart art, boolean korrektur, boolean ausgehaengt, boolean abgeschlossen) {
        if (abgeschlossen) return Stufe.BESTAETIGUNG;
        if (korrektur && ausgehaengt && art.wirktAufErgebnisliste()) return Stufe.BEGRUENDUNG;
        return Stufe.KEINE;
    }

    /** Wirft {@link Fehlt}, wenn Begründung oder Bestätigung fehlen. */
    public static void pruefe(Stufe stufe, String grund, boolean bestaetigt) {
        boolean ohneGrund = grund == null || grund.isBlank();
        if (stufe == Stufe.BESTAETIGUNG && (ohneGrund || !bestaetigt)) {
            throw new Fehlt(stufe, "Das Turnier ist abgeschlossen. " + FRAGE + " Bitte die Änderung auch bestätigen.");
        }
        if (stufe == Stufe.BEGRUENDUNG && ohneGrund) {
            throw new Fehlt(stufe, "Die Ergebnisliste hängt schon aus. " + FRAGE);
        }
    }
}
