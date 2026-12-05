package de.apollon.domain.meldung;

import java.util.ArrayList;
import java.util.List;

/**
 * Weitermeldung zur nächsten Meisterschaft (07 Aufgabe E1, 04_Offene_Fragen Nr. 41 bis 43).
 * <p>
 * Qualifiziert wird nur nach Ringen: Wer die Limitzahl der nächsten Meisterschaft erreicht und nicht verzichtet, ist
 * qualifiziert. Haben mehrere genau die Limitzahl, sind alle qualifiziert. Eine Begrenzung nach Plätzen gibt es nicht,
 * die Limitzahl rechnet die höhere Meisterschaft aus ihren Plätzen ({@link Limitrechner}). Solange keine Limitzahl
 * bekannt ist, wird jeder mit vollständigem Ergebnis gemeldet, der nicht verzichtet.
 * <p>
 * Beim DBSV gilt die Qualifikation je Start (WKO 1.11.3 und 1.12.2), die Regel bleibt dieselbe, weil jeder Start ein
 * eigener Eintrag ist. Beim DFBV entscheidet das Limit nur über den Meistertitel (DFBV Sportordnung 2, 07 B6), dort gibt es
 * keine Weitermeldung.
 */
public final class Weitermeldung {

    /** Antwort auf „Möchte die Person bei Qualifikation weitergemeldet werden?“. null heißt „nicht gefragt“. */
    public enum Wunsch {
        JA, NEIN
    }

    public enum Status {
        /** Erreicht die Limitzahl und verzichtet nicht. */
        QUALIFIZIERT("qualifiziert"),
        /** Noch keine Limitzahl bekannt, wird mit seinen Ringen an die nächste Meisterschaft gemeldet. */
        GEMELDET("gemeldet"),
        /** Will nicht weitergemeldet werden, zählt bei der Limitzahl nicht mit. */
        VERZICHTET("verzichtet"),
        /** Unter der Limitzahl. Rückt nach, wenn die höhere Meisterschaft die Limitzahl senkt. */
        UNTER_LIMIT("unter dem Limit"),
        /** Ohne vollständiges oder ohne gewertetes Ergebnis. */
        OHNE_ERGEBNIS("ohne Ergebnis");

        private final String text;

        Status(String text) {
            this.text = text;
        }

        public String text() {
            return text;
        }

        /** true, wenn der Eintrag an die nächste Meisterschaft geht. */
        public boolean weiter() {
            return this == QUALIFIZIERT || this == GEMELDET;
        }
    }

    /**
     * Ein Start aus der Rangliste.
     *
     * @param platz        Platz in der Ergebnisliste, null ohne Wertung (z. B. beanstandet)
     * @param vollstaendig alle Durchgänge erfasst
     * @param wunsch       null = nicht gefragt, zählt wie {@link Wunsch#JA} (07 E1 Punkt 1, Vorschlag JA)
     */
    public record Eintrag(String id, Integer platz, int ringe, boolean vollstaendig, Wunsch wunsch) {
    }

    public record Meldung(Eintrag eintrag, Status status) {
    }

    private Weitermeldung() {
    }

    /**
     * @param rangliste  Starts einer Klasse in der Reihenfolge der Ergebnisliste
     * @param limitRinge Limitzahl der nächsten Meisterschaft, null solange sie nicht bekannt ist
     * @return je Start der Status, in derselben Reihenfolge
     */
    public static List<Meldung> ermittle(List<Eintrag> rangliste, Integer limitRinge) {
        List<Meldung> ergebnis = new ArrayList<>(rangliste.size());
        for (Eintrag e : rangliste) ergebnis.add(new Meldung(e, status(e, limitRinge)));
        return ergebnis;
    }

    static Status status(Eintrag e, Integer limitRinge) {
        if (!e.vollstaendig() || e.platz() == null) return Status.OHNE_ERGEBNIS;
        if (e.wunsch() == Wunsch.NEIN) return Status.VERZICHTET;
        if (limitRinge == null) return Status.GEMELDET;
        return e.ringe() >= limitRinge ? Status.QUALIFIZIERT : Status.UNTER_LIMIT;
    }
}
