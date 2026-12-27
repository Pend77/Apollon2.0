package de.apollon.domain;

import de.apollon.domain.finale.Finalbaum;
import de.apollon.domain.finale.Finalfreigabe;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Matchstatus;
import de.apollon.domain.finale.Matchwertung;
import de.apollon.domain.finale.Matchwertung.Matchpfeile;
import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.finale.Matchwertung.Status;
import de.apollon.domain.finale.Stechregel;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.regelwerk.Regelwerk;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Finals Pfeil für Pfeil (07_Neue_Anforderungen D3, Fachkern). */
class FinalpfeileTest {

    /** "10,9,9|9,9,9" wird zu zwei Sätzen. */
    private static List<List<String>> saetze(String text) {
        if (text.isEmpty()) return List.of();
        List<List<String>> out = new ArrayList<>();
        for (String s : text.split("\\|")) out.add(s.isEmpty() ? List.of() : Arrays.asList(s.split(",")));
        return out;
    }

    private static Matchpfeile pfeile(String a, String b) {
        return new Matchpfeile(saetze(a), saetze(b), List.of(), List.of(), null);
    }

    private static Matchpfeile pfeile(String a, String b, String stechenA, String stechenB, Seite naeher) {
        return new Matchpfeile(saetze(a), saetze(b), List.of(stechenA.split(",")), List.of(stechenB.split(",")), naeher);
    }

    @Test
    void satzsystemBisZumStechen() {
        // 28:27, 27:27, 29:26 ergibt 5:1, noch kein Ende
        var s = Matchwertung.werte(Matchformat.EINZEL_SATZ, false, Stechregel.SUMME_NAEHER, 1,
                pfeile("10,9,9|9,9,9|10,10,9", "9,9,9|9,9,9|9,9,8"));
        assertEquals(List.of(28, 27, 29), s.passenA());
        assertEquals(Status.LAEUFT, s.stand().status());
        assertEquals(5, s.stand().punkteA());
        assertEquals(1, s.stand().punkteB());
        assertEquals(List.of("2 : 0", "3 : 1", "5 : 1"), s.standJeSatz());
        assertTrue(s.weitererSatz());

        // Danach 26:28 und 27:28 ergibt 5:5 und Stechen
        String a = "10,9,9|9,9,9|10,10,9|9,9,8|9,9,9";
        String b = "9,9,9|9,9,9|9,9,8|10,9,9|10,9,9";
        var t = Matchwertung.werte(Matchformat.EINZEL_SATZ, false, Stechregel.SUMME_NAEHER, 1, pfeile(a, b));
        assertEquals(Status.STECHEN_NOETIG, t.stand().status());
        assertEquals(5, t.stand().punkteA());
        assertEquals(5, t.stand().punkteB());
        assertFalse(t.weitererSatz());

        // Stechen 9:9 ohne Angabe bleibt offen, mit „B näher“ gewinnt B 6:5
        var offen = Matchwertung.werte(Matchformat.EINZEL_SATZ, false, Stechregel.SUMME_NAEHER, 1, pfeile(a, b, "9", "9", null));
        assertEquals(Status.STECHEN_NOETIG, offen.stand().status());
        var u = Matchwertung.werte(Matchformat.EINZEL_SATZ, false, Stechregel.SUMME_NAEHER, 1, pfeile(a, b, "9", "9", Seite.B));
        assertEquals(Status.ENTSCHIEDEN, u.stand().status());
        assertEquals(Seite.B, u.stand().sieger());
        assertEquals(6, u.stand().punkteB());
        assertEquals(5, u.stand().punkteA());
        // Höherer Stechpfeil gewinnt ohne Angabe
        var v = Matchwertung.werte(Matchformat.EINZEL_SATZ, false, Stechregel.SUMME_NAEHER, 1, pfeile(a, b, "10", "9", null));
        assertEquals(Seite.A, v.stand().sieger());
    }

    @Test
    void eingabeEndetMitDerEntscheidung() {
        // 6:0 nach drei Sätzen, ein vierter wird nicht mehr angenommen
        var s = Matchwertung.werte(Matchformat.EINZEL_SATZ, false, Stechregel.SUMME_NAEHER, 1,
                pfeile("10,10,10|10,10,10|10,10,10", "9,9,9|9,9,9|9,9,9"));
        assertEquals(Status.ENTSCHIEDEN, s.stand().status());
        assertFalse(s.weitererSatz());
        var e = assertThrows(IllegalArgumentException.class, () -> Matchwertung.werte(Matchformat.EINZEL_SATZ, false,
                Stechregel.SUMME_NAEHER, 1, pfeile("10,10,10|10,10,10|10,10,10|10", "9,9,9|9,9,9|9,9,9|")));
        assertTrue(e.getMessage().contains("entschieden"));
        // Ein halber Satz zählt nicht, das Match läuft weiter
        var h = Matchwertung.werte(Matchformat.EINZEL_SATZ, false, Stechregel.SUMME_NAEHER, 1, pfeile("10,10,10|10", "9,9,9|"));
        assertEquals(1, h.passenA().size());
        assertEquals(Status.LAEUFT, h.stand().status());
        // Lücke: Satz 2 unvollständig, Satz 3 voll
        assertThrows(IllegalArgumentException.class, () -> Matchwertung.werte(Matchformat.EINZEL_SATZ, false,
                Stechregel.SUMME_NAEHER, 1, pfeile("10,10,10|10|10,10,10", "9,9,9|9,9,9|9,9,9")));
        // Stechen ohne Gleichstand
        assertThrows(IllegalArgumentException.class, () -> Matchwertung.werte(Matchformat.EINZEL_SATZ, false,
                Stechregel.SUMME_NAEHER, 1, pfeile("10,10,10", "9,9,9", "10", "9", null)));
    }

    @Test
    void compoundKumulativGleichstandFuehrtZumStechen() {
        String a = "10,10,10|10,10,10|10,10,10|10,10,9|10,10,9";
        String b = "10,10,10|10,10,10|10,10,9|10,10,10|10,10,9";
        var s = Matchwertung.werte(Matchformat.EINZEL_KUMULATIV, false, Stechregel.SUMME_NAEHER, 1, pfeile(a, b));
        assertEquals(148, s.stand().punkteA());
        assertEquals(148, s.stand().punkteB());
        assertEquals(Status.STECHEN_NOETIG, s.stand().status());
        // Laufende Summe nach Passe 3
        assertEquals("90 : 89", s.standJeSatz().get(2));
        var t = Matchwertung.werte(Matchformat.EINZEL_KUMULATIV, false, Stechregel.SUMME_NAEHER, 1, pfeile(a, b, "X", "10", Seite.A));
        assertEquals(Seite.A, t.stand().sieger());
        // Kumulativ: kein Satzpunkt fürs Stechen, die Ringe bleiben
        assertEquals(148, t.stand().punkteA());
    }

    @Test
    void mannschaftStechenNachWaMitBestemPfeil() {
        // Summe 27:27, bester Pfeil 10 gegen 9 entscheidet für A
        assertEquals(Seite.A, Stechregel.SUMME_BESTER_PFEIL.sieger(List.of("10", "9", "8"), List.of("9", "9", "9"), null));
        // Summe 27:27, bester Pfeil 10 gegen 10, zweitbester 10 gegen 9 entscheidet für A
        assertEquals(Seite.A, Stechregel.SUMME_BESTER_PFEIL.sieger(List.of("10", "7", "10"), List.of("9", "10", "8"), null));
        // Alles gleich: näher am Zentrum, ohne Angabe nicht entschieden
        assertNull(Stechregel.SUMME_BESTER_PFEIL.sieger(List.of("10", "9", "8"), List.of("8", "10", "9"), null));
        assertEquals(Seite.B, Stechregel.SUMME_BESTER_PFEIL.sieger(List.of("10", "9", "8"), List.of("8", "10", "9"), Seite.B));
        // DSB 6.5.3.3.8: nach der Summe gleich näher am Zentrum
        assertNull(Stechregel.SUMME_NAEHER.sieger(List.of("10", "9", "8"), List.of("9", "9", "9"), null));
        // Regel je Regelwerk
        assertEquals(Stechregel.SUMME_BESTER_PFEIL, Regelwerk.WA.definition().stechregel(Regelwerk.WA.definition().runden().get(0), Wettbewerb.MANNSCHAFT));
        assertEquals(Stechregel.SUMME_NAEHER, Regelwerk.WA.definition().stechregel(Regelwerk.WA.definition().runden().get(0), Wettbewerb.EINZEL));
        assertEquals(Stechregel.SUMME_NAEHER, Regelwerk.DSB.definition().stechregel(Regelwerk.DSB.definition().runden().get(0), Wettbewerb.MANNSCHAFT));

        // Im Match: Team-Stechen mit 3 Pfeilen je Seite
        String a = "10,9,9,9,9,9|9,9,9,9,9,9|9,9,9,9,9,9|9,9,9,9,9,9";
        String b = "9,9,9,9,9,9|10,9,9,9,9,9|9,9,9,9,9,9|9,9,9,9,9,9";
        var s = Matchwertung.werte(Matchformat.TEAM_SATZ, false, Stechregel.SUMME_BESTER_PFEIL, 3,
                pfeile(a, b, "10,10,7", "10,9,8", null));
        assertEquals(Seite.A, s.stand().sieger());
        assertEquals(5, s.stand().punkteA());
        assertThrows(IllegalArgumentException.class, () -> Matchwertung.werte(Matchformat.TEAM_SATZ, false,
                Stechregel.SUMME_BESTER_PFEIL, 3, pfeile(a, b, "10,10,7,1", "10,9,8,1", null)));
    }

    @Test
    void dbsvGesamtfinaleVierPfeileSummeEntscheidet() {
        var s = Matchwertung.werte(Matchformat.DBSV_TIER, true, Stechregel.SUMME_NAEHER, 1, pfeile("15|12|10|M", "12|12|12|10"));
        assertEquals(Status.ENTSCHIEDEN, s.stand().status());
        assertEquals(Seite.B, s.stand().sieger());
        assertEquals(37, s.stand().punkteA());
        var t = Matchwertung.werte(Matchformat.DBSV_TIER, true, Stechregel.SUMME_NAEHER, 1, pfeile("15|12|10|10", "12|12|12|11"));
        assertEquals(Status.STECHEN_NOETIG, t.stand().status());
    }

    @Test
    void erlaubteWerteNachFormat() {
        assertEquals(List.of("X", "10", "9", "8", "7", "6", "5", "4", "3", "2", "1", "M"),
                Matchwertung.erlaubteWerte(Matchformat.EINZEL_SATZ, null));
        assertEquals(List.of("6", "5", "4", "3", "2", "1", "M"), Matchwertung.erlaubteWerte(Matchformat.DBSV_FELD, null));
        var p = pfeile("10,9,11", "9,9,9");
        var m = Matchwertung.pruefe(Matchformat.EINZEL_SATZ, Matchwertung.erlaubteWerte(Matchformat.EINZEL_SATZ, null),
                Matchwertung.erlaubteWerte(Matchformat.EINZEL_SATZ, null), p);
        assertEquals(1, m.size());
        assertTrue(m.get(0).contains("Satz 1, Seite A"));
    }

    @Test
    void statusEinesMatches() {
        assertEquals(Matchstatus.AMTLICH, Matchstatus.ermittle(false, true, false, true, false, false, false, false, false));
        assertEquals(Matchstatus.OFFEN, Matchstatus.ermittle(false, false, false, false, false, false, false, false, false));
        assertEquals(Matchstatus.OFFEN, Matchstatus.ermittle(true, false, false, false, false, false, false, false, false));
        assertEquals(Matchstatus.LAEUFT, Matchstatus.ermittle(true, false, true, false, false, false, false, false, false));
        assertEquals(Matchstatus.VORLAEUFIG, Matchstatus.ermittle(true, false, true, true, false, false, false, false, false));
        assertEquals(Matchstatus.ZETTEL_ERFASST, Matchstatus.ermittle(true, false, true, true, true, true, true, false, false));
        assertEquals(Matchstatus.AMTLICH, Matchstatus.ermittle(true, false, true, true, true, true, true, true, false));
        assertEquals(Matchstatus.BEANSTANDET, Matchstatus.ermittle(true, false, true, true, true, true, true, true, true));
    }

    @Test
    void naechsteRundeErstNachAmtlichemMatch() {
        assertEquals(List.of(), Finalbaum.vorgaenger(8, 1, 1));
        assertEquals(List.of(new Finalbaum.Ziel(1, 3, Seite.A), new Finalbaum.Ziel(1, 4, Seite.B)), Finalbaum.vorgaenger(8, 2, 2));
        // Um Platz 3: die beiden Halbfinals
        assertEquals(List.of(new Finalbaum.Ziel(2, 1, Seite.A), new Finalbaum.Ziel(2, 2, Seite.B)), Finalbaum.vorgaenger(8, 0, 1));

        assertNull(Finalfreigabe.grund(List.of()));
        assertNull(Finalfreigabe.grund(List.of(new Finalfreigabe.Vorgaenger("Halbfinale, Match 1", Matchstatus.AMTLICH))));
        String g = Finalfreigabe.grund(List.of(new Finalfreigabe.Vorgaenger("Halbfinale, Match 1", Matchstatus.AMTLICH),
                new Finalfreigabe.Vorgaenger("Halbfinale, Match 2", Matchstatus.VORLAEUFIG)));
        assertTrue(g.contains("Halbfinale, Match 2"));
        assertFalse(g.contains("Match 1"));
    }
}
