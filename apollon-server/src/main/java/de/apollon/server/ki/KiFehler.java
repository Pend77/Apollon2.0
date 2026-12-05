package de.apollon.server.ki;

/**
 * Die KI konnte nicht helfen. Die Meldung ist ein Satz für die Oberfläche und sagt immer, dass es von Hand weitergeht
 * (07 Aufgabe I1 Punkt 4). Kommt als 503 zurück.
 */
public class KiFehler extends RuntimeException {

    public static final String KEIN_NETZ = "Braucht Internet. Bitte von Hand eingeben.";
    public static final String KEINE_ANTWORT = "Die KI hat nicht geantwortet. Bitte von Hand eingeben.";

    public KiFehler(String meldung) {
        super(meldung);
    }
}
