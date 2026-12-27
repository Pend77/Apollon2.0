package de.apollon.domain.altdaten;

/** Eine Zeile im Bericht des Probelaufs. Nichts wird still weggelassen (15, Ablauf Punkt 3). */
public record Altmeldung(Bereich bereich, Stufe stufe, String text) {

    public enum Bereich { DATEI, VEREINE, SCHUETZEN, REKORDE, TURNIER }

    public enum Stufe {
        /** kommt nicht mit */
        FEHLT,
        /** kommt mit, das Büro sollte aber wissen, was anders ist */
        HINWEIS
    }

    public static Altmeldung fehlt(Bereich b, String text) {
        return new Altmeldung(b, Stufe.FEHLT, text);
    }

    public static Altmeldung hinweis(Bereich b, String text) {
        return new Altmeldung(b, Stufe.HINWEIS, text);
    }
}
