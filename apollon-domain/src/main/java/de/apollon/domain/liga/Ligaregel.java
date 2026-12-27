package de.apollon.domain.liga;

import java.util.ArrayList;
import java.util.List;

/**
 * Regeln der Ligen des DSB als Daten (docs/19_Liga.md). DSB = Ausschreibung Bundes- und Regionalliga Bogen 2026/27,
 * RSB = Ligaordnung des Rheinischen Schützenbundes 2026. Wo RSB nichts sagt, gelten nach RSB 1.1 die Regeln des DSB.
 */
public final class Ligaregel {

    /** Mannschaften je Liga (RSB 3.1, DSB 1.6). */
    public static final int MANNSCHAFTEN = 8;
    /** Wettkampftage je Saison (DSB 2.6). */
    public static final int WETTKAMPFTAGE = 4;
    /** Matches je Mannschaft und Wettkampftag, jede gegen jede (DSB 2.6). */
    public static final int MATCHES = 7;
    /** Schützen je Mannschaft und Match (DSB 1.1). */
    public static final int SCHUETZEN = 3;
    /** Höchstens so viele Schützen je Mannschaft und Wettkampftag (DSB 1.1). */
    public static final int SCHUETZEN_JE_TAG = 6;
    /** So viele Schützen gehören zur Meldung, weitere werden nachgemeldet (RSB 3.8). */
    public static final int MELDELISTE = 8;
    /** Sätze je Match, höchstens (DSB 2.5). */
    public static final int SAETZE = 5;
    /** Pfeile je Satz und Mannschaft, zwei je Schütze (DSB 2.5). */
    public static final int PFEILE = 6;
    /** Mit so vielen Satzpunkten ist das Match zu Ende (DSB 2.5). */
    public static final int SATZPUNKTE_SIEG = 6;
    /** Ringabzug je Regelverletzung (DSB 10.1, 10.2). */
    public static final int RINGABZUG = 10;
    /** Mehr als so oft nicht angetreten heißt Ausschluss (RSB 5.2.1 c). */
    public static final int NICHT_ANGETRETEN_ERLAUBT = 2;
    /** Nach so vielen Wettkampftagen in einer höheren Liga ist die niedrigere gesperrt (RSB-A 3.7). */
    public static final int EINSAETZE_HOEHER = 2;
    /** Mit so vielen vollständigen Wettkampftagen gilt bei einem Abbruch die Tabelle als Abschluss (RSB 3.16). */
    public static final int TAGE_FUER_ABSCHLUSS = 2;

    /** Setzplätze je Match für die Scheiben 1/2, 3/4, 5/6 und 7/8 (DSB 1.6). */
    private static final int[][][] PLAN = {
            {{5, 4}, {2, 7}, {1, 8}, {3, 6}},
            {{3, 5}, {8, 4}, {7, 1}, {6, 2}},
            {{4, 7}, {1, 6}, {2, 5}, {8, 3}},
            {{8, 2}, {7, 3}, {6, 4}, {1, 5}},
            {{7, 6}, {5, 8}, {3, 2}, {4, 1}},
            {{1, 3}, {4, 2}, {8, 6}, {5, 7}},
            {{2, 1}, {6, 5}, {4, 3}, {7, 8}}};

    /**
     * @param match    1 bis 7
     * @param scheibe  Scheibe der Mannschaft A, die Mannschaft B steht auf der nächsten
     * @param setzplatzA Setzplatz 1 bis 8
     */
    public record Paarung(int match, int scheibe, int setzplatzA, int setzplatzB) {
    }

    private Ligaregel() {
    }

    /** Alle Paarungen eines Wettkampftages in der Reihenfolge, in der geschossen wird. */
    public static List<Paarung> paarungen() {
        List<Paarung> out = new ArrayList<>();
        for (int m = 0; m < PLAN.length; m++) {
            for (int i = 0; i < PLAN[m].length; i++) out.add(new Paarung(m + 1, 2 * i + 1, PLAN[m][i][0], PLAN[m][i][1]));
        }
        return out;
    }
}
