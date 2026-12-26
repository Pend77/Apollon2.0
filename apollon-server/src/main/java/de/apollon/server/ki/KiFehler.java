package de.apollon.server.ki;

/**
 * Die KI konnte nicht helfen. Die Meldung ist ein Satz für die Oberfläche und sagt immer, dass es von Hand weitergeht
 * (07 Aufgabe I1 Punkt 4). Kommt als 503 zurück. Die Ursache steht in {@link #art()} (11 Aufgabe L4 Punkt 2).
 */
public class KiFehler extends RuntimeException {

    static final String VON_HAND = " Bitte von Hand eingeben.";
    public static final String KEIN_NETZ = KiFehlerart.KEIN_NETZ.meldung() + VON_HAND;
    public static final String KEINE_ANTWORT = KiFehlerart.UNBEKANNT.meldung() + VON_HAND;

    private final KiFehlerart art;

    public KiFehler(String meldung) {
        super(meldung);
        this.art = null;
    }

    public KiFehler(KiFehlerart art) {
        this(art, art.meldung() + VON_HAND);
    }

    public KiFehler(KiFehlerart art, String meldung) {
        super(meldung);
        this.art = art;
    }

    /** Ursache, null wenn sie keine der bekannten Arten ist (z. B. eine Antwort, die nicht zum Schema passt). */
    public KiFehlerart art() {
        return art;
    }
}
