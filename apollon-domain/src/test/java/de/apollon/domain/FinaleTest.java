package de.apollon.domain;

import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Matchwertung;
import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.finale.Matchwertung.Status;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FinaleTest {

    @Test
    void satzsystemSiegBeiSechsPunkten() {
        var s = Matchwertung.werte(Matchformat.EINZEL_SATZ, List.of(28, 27, 29), List.of(26, 27, 25), null);
        // 2 + 1 + 2 = 5 Punkte, noch nicht entschieden
        assertEquals(Status.LAEUFT, s.status());
        assertEquals(5, s.punkteA());
        var t = Matchwertung.werte(Matchformat.EINZEL_SATZ, List.of(28, 27, 29, 28), List.of(26, 27, 25, 20), null);
        assertEquals(Status.ENTSCHIEDEN, t.status());
        assertEquals(Seite.A, t.sieger());
    }

    @Test
    void satzsystemFuenfZuFuenfBrauchtStechen() {
        var s = Matchwertung.werte(Matchformat.EINZEL_SATZ, List.of(28, 25, 27, 26, 27), List.of(25, 28, 27, 29, 26), null);
        assertEquals(Status.STECHEN_NOETIG, s.status());
        assertEquals(5, s.punkteA());
        var e = Matchwertung.werte(Matchformat.EINZEL_SATZ, List.of(28, 25, 27, 26, 27), List.of(25, 28, 27, 29, 26), Seite.B);
        assertEquals(Seite.B, e.sieger());
        assertEquals(6, e.punkteB());
    }

    @Test
    void keinSatzNachEntscheidung() {
        assertThrows(IllegalArgumentException.class, () -> Matchwertung.werte(Matchformat.EINZEL_SATZ,
                List.of(30, 30, 30, 1), List.of(1, 1, 1, 30), null));
    }

    @Test
    void compoundKumulativUndGleichstand() {
        var s = Matchwertung.werte(Matchformat.EINZEL_KUMULATIV, List.of(29, 29, 30, 28, 29), List.of(30, 28, 29, 29, 29), null);
        assertEquals(Status.STECHEN_NOETIG, s.status());
        var t = Matchwertung.werte(Matchformat.EINZEL_KUMULATIV, List.of(30, 30, 30, 30, 30), List.of(29, 30, 30, 30, 30), null);
        assertEquals(Seite.A, t.sieger());
    }

    @Test
    void mannschaftSiegBeiFuenf() {
        var s = Matchwertung.werte(Matchformat.TEAM_SATZ, List.of(55, 56, 57), List.of(50, 51, 52), null);
        assertEquals(Status.ENTSCHIEDEN, s.status());
        assertEquals(6, s.punkteA());
    }

    @Test
    void finaltabelle32WieImAnhangDerSpo() {
        var p = Finaltabelle.ersteRunde(32, 32);
        assertEquals(16, p.size());
        assertEquals(new Finaltabelle.Paarung(1, 1, 32), p.get(0));
        assertEquals(new Finaltabelle.Paarung(2, 17, 16), p.get(1));
        assertEquals(new Finaltabelle.Paarung(8, 29, 4), p.get(7));
        assertEquals(new Finaltabelle.Paarung(16, 31, 2), p.get(15));
        Set<Integer> alle = new HashSet<>();
        for (var x : p) { assertEquals(33, x.setzOben() + x.setzUnten()); alle.add(x.setzOben()); alle.add(x.setzUnten()); }
        assertEquals(32, alle.size());
    }

    @Test
    void kleinereFelderAusDerselbenTabelle() {
        var p16 = Finaltabelle.ersteRunde(16, 16);
        assertEquals(new Finaltabelle.Paarung(1, 1, 16), p16.get(0));
        assertEquals(new Finaltabelle.Paarung(2, 9, 8), p16.get(1));
        assertEquals(new Finaltabelle.Paarung(8, 15, 2), p16.get(7));
        var p8 = Finaltabelle.ersteRunde(8, 8);
        assertEquals(List.of(new Finaltabelle.Paarung(1, 1, 8), new Finaltabelle.Paarung(2, 5, 4),
                new Finaltabelle.Paarung(3, 3, 6), new Finaltabelle.Paarung(4, 7, 2)), p8);
    }

    @Test
    void freilosBeiZuWenigTeilnehmern() {
        var p = Finaltabelle.ersteRunde(8, 6);
        assertTrue(p.get(0).freilos()); // 1 gegen 8 fehlt
        assertEquals(1, p.get(0).setzOben());
        assertEquals(2, p.stream().filter(Finaltabelle.Paarung::freilos).count());
    }

    @Test
    void finaleNurHalleUndFreiluft() {
        assertTrue(de.apollon.domain.model.Turniertyp.HALLE.finaleMoeglich());
        assertTrue(!de.apollon.domain.model.Turniertyp.FELD.finaleMoeglich());
        assertTrue(!de.apollon.domain.model.Turniertyp.DREI_D.finaleMoeglich());
    }
}
