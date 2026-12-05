package de.apollon.domain.regelwerk;

/**
 * Vorschlag für eine Klasse mit zu wenigen Meldungen (DBSV WKO 1.11.2). Das Büro bestätigt ihn.
 *
 * @param meldungen   gemeldete Schützen der Klasse
 * @param mindestens  so viele braucht die Klasse
 * @param ziel        Klasse, in der die Schützen starten sollen, null wenn es keine gibt
 * @param wildcard    true, wenn die Zielklasse andere Entfernungen oder Auflagen schießt. Dann erhalten die zwei
 *                    Besten der nicht eröffneten Klasse auf Wunsch eine Wildcard für die höhere Klasse
 */
public record Eroeffnungsvorschlag(Klassenkennung klasse, int meldungen, int mindestens, Art art, Klassenkennung ziel,
                                   boolean wildcard) {

    public enum Art {
        /** Start in der nächsthöheren angebotenen Klasse. */
        AUFRUECKEN,
        /** Keine höhere Klasse: dieselbe Altersklasse des anderen Geschlechts. */
        ANDERES_GESCHLECHT,
        /** Weder noch: die Klasse bleibt ohne Wertung. */
        KEIN_ZIEL
    }
}
