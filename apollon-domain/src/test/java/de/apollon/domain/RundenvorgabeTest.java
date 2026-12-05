package de.apollon.domain;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.model.Wertungsschema;
import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.domain.wertung.Pfeilwertung;
import de.apollon.domain.wertung.Plausibilitaet;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RundenvorgabeTest {

    private static Rundenvorgabe r(Turniertyp typ, Bogenart b, Altersklasse ak, Auflage a) {
        return Rundenvorgabe.fuer(typ, 2, b, ak, false, a);
    }

    /** Höchstes Ergebnis: Halle 2 mal 30 Pfeile zu 10 Ringen (SpO 6.4.1.2.1), Spot ebenso, Feld 72 Pfeile zu 6. */
    @Test
    void hoechstmoeglich() {
        assertEquals(600, r(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, null).hoechstmoeglich());
        assertEquals(720, r(Turniertyp.FREILUFT, Bogenart.RECURVE, Altersklasse.HERREN, null).hoechstmoeglich());
        assertEquals(432, r(Turniertyp.FELD, Bogenart.RECURVE, Altersklasse.HERREN, null).hoechstmoeglich());
    }

    /** Tabelle aus 06_Umsetzung_Review 3a: SpO 6.4.1.2.1, 6.5.1.2.1, 6.6.2, 6.7.2. */
    @Test
    void jeTypNachSpo() {
        var halle = r(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, null);
        assertEquals(List.of(30, 2, 3), List.of(halle.pfeileProDistanz(), halle.distanzen(), halle.pfeileProPasse()));
        var frei = r(Turniertyp.FREILUFT, Bogenart.RECURVE, Altersklasse.HERREN, null);
        assertEquals(List.of(36, 2, 6), List.of(frei.pfeileProDistanz(), frei.distanzen(), frei.pfeileProPasse()));
        var feld = r(Turniertyp.FELD, Bogenart.RECURVE, Altersklasse.HERREN, null);
        assertEquals(List.of(36, 2, 3), List.of(feld.pfeileProDistanz(), feld.distanzen(), feld.pfeileProPasse()));
        assertEquals(72, feld.pfeileGesamt());
        var dreiD = r(Turniertyp.DREI_D, Bogenart.RECURVE, Altersklasse.HERREN, null);
        assertEquals(List.of(24, 2, 2), List.of(dreiD.pfeileProDistanz(), dreiD.distanzen(), dreiD.pfeileProPasse()));
        assertEquals(48, dreiD.pfeileGesamt());
    }

    /** SpO 6.4.1.2.1 und 6.5.1.2.1: Schüler C schießen 30 bzw. 36 Pfeile, also eine Distanz. */
    @Test
    void schuelerCEineDistanz() {
        assertEquals(1, r(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.SCHUELER_C, null).distanzen());
        assertEquals(1, r(Turniertyp.FREILUFT, Bogenart.RECURVE, Altersklasse.SCHUELER_C, null).distanzen());
        assertEquals(2, r(Turniertyp.FELD, Bogenart.RECURVE, Altersklasse.SCHUELER_C, null).distanzen());
        assertEquals(1, Rundenvorgabe.fuer(Turniertyp.HALLE, 1, Bogenart.RECURVE, Altersklasse.HERREN, false, null).distanzen());
    }

    /** SpO 6.4.1.2.1 bis 6.4.1.2.3: Spot 10 bis 6. 40er 10 bis 1. 6-Ring im Freien X, 10 bis 5 (6.5.1.2.1). */
    @Test
    void werteJeAuflage() {
        var spot = r(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, Auflage.DREIFACH_VERTIKAL);
        assertEquals(List.of("10", "9", "8", "7", "6", "M"), spot.werte());
        assertFalse(Pfeilwertung.pruefe(spot, List.of("5")).isEmpty());
        assertFalse(Pfeilwertung.pruefe(spot, List.of("3")).isEmpty());
        assertTrue(Pfeilwertung.pruefe(spot, List.of("6", "M")).isEmpty());
        assertTrue(Pfeilwertung.pruefe(spot, List.of("3")).get(0).contains("Spot"));

        var vierzig = r(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, Auflage.CM40);
        assertTrue(Pfeilwertung.pruefe(vierzig, List.of("3")).isEmpty());
        assertFalse(Pfeilwertung.pruefe(vierzig, List.of("X")).isEmpty());

        var lasVegas = r(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.JUGEND, Auflage.LAS_VEGAS);
        assertFalse(Pfeilwertung.pruefe(lasVegas, List.of("5")).isEmpty());

        var spot60 = r(Turniertyp.HALLE, Bogenart.COMPOUND, Altersklasse.SCHUELER_A, null);
        assertEquals(Auflage.CM60_SPOT, spot60.auflage());
        assertFalse(Pfeilwertung.pruefe(spot60, List.of("5")).isEmpty());

        var sechsRing = r(Turniertyp.FREILUFT, Bogenart.COMPOUND, Altersklasse.HERREN, null);
        assertEquals(Auflage.CM80_6RING, sechsRing.auflage());
        assertTrue(Pfeilwertung.pruefe(sechsRing, List.of("X", "5")).isEmpty());
        assertFalse(Pfeilwertung.pruefe(sechsRing, List.of("4")).isEmpty());

        assertEquals("X", r(Turniertyp.FREILUFT, Bogenart.RECURVE, Altersklasse.HERREN, null).werte().get(0));
        assertEquals(List.of("11", "10", "8", "5", "M"), r(Turniertyp.DREI_D, Bogenart.RECURVE, Altersklasse.HERREN, null).werte());
        assertEquals(List.of("6", "5", "4", "3", "2", "1", "M"), r(Turniertyp.FELD, Bogenart.RECURVE, Altersklasse.HERREN, null).werte());
    }

    @Test
    void zuVielePfeile() {
        var feld = r(Turniertyp.FELD, Bogenart.RECURVE, Altersklasse.HERREN, null);
        assertEquals(1, Pfeilwertung.pruefe(feld, java.util.Collections.nCopies(37, "6")).size());
        assertTrue(Pfeilwertung.pruefe(feld, java.util.Collections.nCopies(36, "6")).isEmpty());
    }

    /** Feld höchstens 36 x 6 = 216 Ringe je Distanz, 3D höchstens 24 x 11 = 264. */
    @Test
    void plausibilitaetFeldUnd3D() {
        int feld = r(Turniertyp.FELD, Bogenart.RECURVE, Altersklasse.HERREN, null).pfeileProDistanz();
        assertTrue(Plausibilitaet.pruefeNurRinge(216, feld, Wertungsschema.FELD).isEmpty());
        assertFalse(Plausibilitaet.pruefeNurRinge(217, feld, Wertungsschema.FELD).isEmpty());
        assertTrue(Plausibilitaet.pruefe(new Ergebnis(216, 36, 0), feld, Wertungsschema.FELD).isEmpty());
        int dreiD = r(Turniertyp.DREI_D, Bogenart.RECURVE, Altersklasse.HERREN, null).pfeileProDistanz();
        assertTrue(Plausibilitaet.pruefeNurRinge(264, dreiD, Wertungsschema.DREI_D).isEmpty());
        assertFalse(Plausibilitaet.pruefeNurRinge(265, dreiD, Wertungsschema.DREI_D).isEmpty());
    }
}
