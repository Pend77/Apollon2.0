package de.apollon.domain;

import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Matchwertung;
import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.finale.Teamfinale;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.mannschaft.Mixedbildung;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.model.Wertungsschema;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamfinaleTest {

    /** SpO 6.5.3.3: Mannschaft im Finale mit 3 gewerteten Schützen, Mixed mit Frau und Mann. */
    @Test
    void finalfaehigNurMitVollerBesetzung() {
        assertFalse(Teamfinale.finalfaehig(Wettbewerb.MANNSCHAFT, 2));
        assertTrue(Teamfinale.finalfaehig(Wettbewerb.MANNSCHAFT, 3));
        assertFalse(Teamfinale.finalfaehig(Wettbewerb.MANNSCHAFT, 4));
        assertTrue(Teamfinale.finalfaehig(Wettbewerb.MIXED, 2));
        assertFalse(Teamfinale.finalfaehig(Wettbewerb.MIXED, 3));
    }

    /** SpO 6.5.3.3: nur im Freien, Teil 6.4 (Halle) kennt kein Mannschaftsfinale. */
    @Test
    void nurImFreien() {
        assertTrue(Teamfinale.moeglich(Turniertyp.FREILUFT));
        assertFalse(Teamfinale.moeglich(Turniertyp.HALLE));
        assertFalse(Teamfinale.moeglich(Turniertyp.FELD));
    }

    /** SpO 6.5.3.3 und 6.5.3.3.5 */
    @Test
    void formatNachBogenUndWettbewerb() {
        assertEquals(Matchformat.TEAM_SATZ, Teamfinale.format(Bogenart.RECURVE, Wettbewerb.MANNSCHAFT));
        assertEquals(Matchformat.MIXED_SATZ, Teamfinale.format(Bogenart.RECURVE, Wettbewerb.MIXED));
        assertEquals(Matchformat.TEAM_KUMULATIV, Teamfinale.format(Bogenart.COMPOUND, Wettbewerb.MANNSCHAFT));
        assertEquals(Matchformat.MIXED_KUMULATIV, Teamfinale.format(Bogenart.COMPOUND, Wettbewerb.MIXED));
        assertEquals(Matchformat.EINZEL_SATZ, Teamfinale.format(Bogenart.RECURVE, Wettbewerb.EINZEL));
    }

    @Test
    void teamsatzGewinntMitFuenfSatzpunkten() {
        var s = Matchwertung.werte(Matchformat.TEAM_SATZ, List.of(55, 56, 50), List.of(50, 52, 49), null);
        assertEquals(Matchwertung.Status.ENTSCHIEDEN, s.status());
        assertEquals(6, s.punkteA());
        // 4:4 nach 4 Sätzen: Stechen
        var offen = Matchwertung.werte(Matchformat.TEAM_SATZ, List.of(55, 50, 50, 50), List.of(50, 55, 50, 50), null);
        assertEquals(Matchwertung.Status.STECHEN_NOETIG, offen.status());
    }

    @Test
    void groesseNachZahlDerTeams() {
        assertEquals(0, Teamfinale.groesse(3));
        assertEquals(4, Teamfinale.groesse(5));
        assertEquals(8, Teamfinale.groesse(12));
        assertEquals(16, Teamfinale.groesse(40));
    }

    /** SpO 6.5.3.3.8: ein Pfeil je Mitglied, Summe, bei Gleichheit näher am Zentrum. */
    @Test
    void stechenNachSummeDannNaeher() {
        assertEquals(Seite.A, Teamfinale.stechen(Wettbewerb.MANNSCHAFT, List.of(10, 9, 8), List.of(9, 9, 8), null));
        assertNull(Teamfinale.stechen(Wettbewerb.MANNSCHAFT, List.of(10, 9, 8), List.of(9, 9, 9), null));
        assertEquals(Seite.B, Teamfinale.stechen(Wettbewerb.MANNSCHAFT, List.of(10, 9, 8), List.of(9, 9, 9), Seite.B));
        assertEquals(Seite.B, Teamfinale.stechen(Wettbewerb.MIXED, List.of(7, 8), List.of(10, 9), null));
        assertThrows(IllegalArgumentException.class,
                () -> Teamfinale.stechen(Wettbewerb.MIXED, List.of(7, 8, 9), List.of(10, 9), null));
        assertThrows(IllegalArgumentException.class,
                () -> Teamfinale.stechen(Wettbewerb.MIXED, List.of(11, 8), List.of(10, 9), null));
    }

    /** 06_Umsetzung_Review Aufgabe 12: Gruppiert wird nach Vereins-ID, die Schreibweise des Namens zählt nicht. */
    @Test
    void mixedUndVereinsmannschaftenNachVereinsId() {
        Wertungsschema s = Wertungsschema.FREILUFT;
        List<Mixedbildung.Paar> p = Mixedbildung.bilde(List.of(
                new Mixedbildung.Kandidat("m1", "7", "SV Musterstadt", false, new Ergebnis(600, 10, 5)),
                new Mixedbildung.Kandidat("w1", "7", "sv musterstadt", true, new Ergebnis(590, 10, 5)),
                // gleicher Name, aber ein anderer Verein
                new Mixedbildung.Kandidat("w2", "8", "SV Musterstadt", true, new Ergebnis(650, 10, 5)),
                // ohne Verein zählt nicht
                new Mixedbildung.Kandidat("m2", null, null, false, new Ergebnis(700, 10, 5))), s);
        assertEquals(1, p.size());
        assertEquals("7", p.get(0).vereinId());
        assertEquals("w1", p.get(0).frau());
        assertEquals("m1", p.get(0).mann());

        var v = de.apollon.domain.mannschaft.Vereinsmannschaften.bilde(List.of(
                new de.apollon.domain.mannschaft.Vereinsmannschaften.Kandidat("1", "7", "SV Musterstadt", new Ergebnis(600, 10, 5)),
                new de.apollon.domain.mannschaft.Vereinsmannschaften.Kandidat("2", "7", "sv musterstadt", new Ergebnis(590, 10, 5)),
                new de.apollon.domain.mannschaft.Vereinsmannschaften.Kandidat("3", "8", "SV Musterstadt", new Ergebnis(580, 10, 5))), 2, s);
        assertEquals(1, v.size());
        assertEquals(List.of("1", "2"), v.get(0).mitglieder());
    }

    /** SpO 6.5.3.3.2: eine Frau und ein Mann. Annahme: je Verein die Besten der Qualifikation. */
    @Test
    void mixedAusBesterFrauUndBestemMannJeVerein() {
        Wertungsschema s = Wertungsschema.FREILUFT;
        List<Mixedbildung.Paar> p = Mixedbildung.bilde(List.of(
                new Mixedbildung.Kandidat("m1", "1", "BSC", false, new Ergebnis(600, 10, 5)),
                new Mixedbildung.Kandidat("m2", "1", "BSC", false, new Ergebnis(610, 10, 5)),
                new Mixedbildung.Kandidat("w1", "1", "BSC", true, new Ergebnis(590, 10, 5)),
                new Mixedbildung.Kandidat("w2", "1", "BSC", true, new Ergebnis(590, 12, 5)),
                // SV hat keine Frau, also kein Mixed-Team
                new Mixedbildung.Kandidat("m3", "2", "SV", false, new Ergebnis(650, 10, 5)),
                // ohne Ergebnis zählt nicht
                new Mixedbildung.Kandidat("w3", "2", "SV", true, null)), s);
        assertEquals(1, p.size());
        assertEquals("w2", p.get(0).frau());
        assertEquals("m2", p.get(0).mann());
        assertEquals(1200, p.get(0).summe().ringe());
    }
}
