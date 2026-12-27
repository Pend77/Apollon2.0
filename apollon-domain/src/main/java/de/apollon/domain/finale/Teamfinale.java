package de.apollon.domain.finale;

import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Turniertyp;

import java.util.List;

/**
 * Regeln für Mannschafts- und Mixed-Finale nach SpO 6.5.3.3 (Stand 01.01.2027).
 * Teil 6.4 (Halle) kennt kein Mannschaftsfinale, deshalb gibt es sie nur im Freien.
 */
public final class Teamfinale {

    /**
     * Obergrenze des Finalfelds. Die SpO nennt keine Größe, Annahme: höchstens 16 Teams
     * (docs/02_Wizards.md W7, Mannschafts- und Mixed-Finale).
     */
    public static final int HOECHSTENS = 16;

    /** Mitglieder je Team: Mannschaft 3, Mixed eine Frau und ein Mann (SpO 6.5.3.3.2). */
    public static int mitglieder(Wettbewerb w) {
        return w == Wettbewerb.MIXED ? 2 : 3;
    }

    /**
     * SpO 6.5.3.3: Eine Mannschaft im Finale besteht aus 3 Schützen, ein Mixed-Team aus einer Frau und einem Mann.
     * Finalfähig ist ein Team nur mit genau so vielen gewerteten Ergebnissen. Eine Zweiermannschaft der freien
     * Regel bleibt in der Mannschaftswertung, schießt aber kein Finale (06_Umsetzung_Review Aufgabe 8).
     */
    public static boolean finalfaehig(Wettbewerb w, int gewertet) {
        return gewertet == mitglieder(w);
    }

    private Teamfinale() {
    }

    /** SpO 6.5.3.3: Mannschafts- und Mixed-Finale nur im Freien. */
    public static boolean moeglich(Turniertyp typ) {
        return typ == Turniertyp.FREILUFT;
    }

    /**
     * SpO 6.5.3.3: Recurve (und Blank) im Satzsystem, Mannschaft 6 Pfeile, Mixed 4 Pfeile je Satz.
     * SpO 6.5.3.3.5: Compound 4 Passen kumulativ, Mannschaft 6 Pfeile, Mixed 4 Pfeile je Passe.
     */
    public static Matchformat format(Bogenart bogen, Wettbewerb w) {
        if (w == Wettbewerb.EINZEL) return Finalbaum.einzelformat(bogen);
        boolean mixed = w == Wettbewerb.MIXED;
        if (bogen == Bogenart.COMPOUND) return mixed ? Matchformat.MIXED_KUMULATIV : Matchformat.TEAM_KUMULATIV;
        return mixed ? Matchformat.MIXED_SATZ : Matchformat.TEAM_SATZ;
    }

    /** Größe des Finalfelds nach Zahl der gewerteten Teams: 4, 8 oder 16, unter 4 Teams kein Finale (Annahme). */
    public static int groesse(int teams) {
        return groesse(teams, HOECHSTENS);
    }

    /** @param hoechstens Obergrenze des Regelwerks, z. B. 8 im Feld und 3D bei World Archery (Book 2, 4.5.2.7) */
    public static int groesse(int teams, int hoechstens) {
        return Finaltabelle.vorschlag(hoechstens, teams);
    }

    /**
     * Stechen im Teammatch (SpO 6.5.3.3.8): Jedes Teammitglied schießt einen Pfeil, die höhere Summe gewinnt.
     * Bei gleicher Summe gewinnt das Team mit dem Pfeil näher am Zentrum.
     *
     * @param naeher wessen Pfeil näher am Zentrum liegt, nur bei gleicher Summe nötig
     * @return Sieger, null wenn die Summen gleich sind und {@code naeher} fehlt
     */
    public static Seite stechen(Wettbewerb w, List<Integer> pfeileA, List<Integer> pfeileB, Seite naeher) {
        int n = mitglieder(w);
        if (pfeileA.size() != n || pfeileB.size() != n) {
            throw new IllegalArgumentException("Im Stechen schießt jedes Teammitglied einen Pfeil, also " + n + " je Team.");
        }
        for (int p : pfeileA) pruefe(p);
        for (int p : pfeileB) pruefe(p);
        return Stechregel.SUMME_NAEHER.sieger(pfeileA.stream().map(String::valueOf).toList(),
                pfeileB.stream().map(String::valueOf).toList(), naeher);
    }

    private static void pruefe(int pfeil) {
        if (pfeil < 0 || pfeil > 10) throw new IllegalArgumentException("Ein Pfeil hat 0 bis 10 Ringe.");
    }
}
