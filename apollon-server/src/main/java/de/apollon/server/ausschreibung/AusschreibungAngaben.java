package de.apollon.server.ausschreibung;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Was die Seite „Ausschreibung“ fragt (11 L3, SpO 0.7.6.1). Steht in der Tabelle {@code ausschreibung} und ohne
 * Meldeschluss auch in Vorlagen. Alles darf leer sein.
 */
public record AusschreibungAngaben(String anschrift, String ansprechpartner, String angesprochen, String sportstaette,
                                   BigDecimal startgeld, BigDecimal einspruchsgebuehr, BigDecimal ummeldegebuehr,
                                   LocalDate meldeschluss, String meldeweg, String bankverbindung, String auszeichnung,
                                   String vorbehalt) {

    public static final AusschreibungAngaben LEER = new AusschreibungAngaben(null, null, null, null, null, null, null,
            null, null, null, null, null);

    /** Leere Texte werden zu null, Längen und Beträge geprüft. */
    AusschreibungAngaben geprueft() {
        betrag(startgeld, "Das Startgeld");
        betrag(einspruchsgebuehr, "Die Einspruchsgebühr");
        betrag(ummeldegebuehr, "Die Ummeldegebühr");
        return new AusschreibungAngaben(text(anschrift, 500), text(ansprechpartner, 500), text(angesprochen, 500),
                text(sportstaette, 500), startgeld, einspruchsgebuehr, ummeldegebuehr, meldeschluss, text(meldeweg, 500),
                text(bankverbindung, 500), text(auszeichnung, 2000), text(vorbehalt, 2000));
    }

    /** Für Vorlagen: Der Meldeschluss gehört zu einem Jahr und geht nicht mit (11 L3 Punkt 8). */
    public AusschreibungAngaben ohneMeldeschluss() {
        return new AusschreibungAngaben(anschrift, ansprechpartner, angesprochen, sportstaette, startgeld,
                einspruchsgebuehr, ummeldegebuehr, null, meldeweg, bankverbindung, auszeichnung, vorbehalt);
    }

    private static void betrag(BigDecimal b, String name) {
        if (b == null) return;
        if (b.signum() < 0) throw new IllegalArgumentException(name + " darf nicht negativ sein.");
        if (b.compareTo(new BigDecimal("100000")) >= 0) throw new IllegalArgumentException(name + " ist zu hoch. Stimmt der Betrag?");
    }

    private static String text(String s, int max) {
        if (s == null || s.isBlank()) return null;
        String t = s.trim();
        if (t.length() > max) throw new IllegalArgumentException("Ein Text ist zu lang, höchstens " + max + " Zeichen.");
        return t;
    }
}
