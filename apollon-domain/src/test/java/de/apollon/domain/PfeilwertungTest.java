package de.apollon.domain;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.wertung.Pfeilwertung;
import de.apollon.domain.wertung.Plausibilitaet;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PfeilwertungTest {

    /** SpO 6.4.3.1.1: Halle zählt 10er und 9er. Passen zu 3 Pfeilen. */
    @Test
    void halle() {
        var a = Pfeilwertung.werte(Turniertyp.HALLE, List.of("10", "10", "9", "9", "8", "M", "7"));
        assertEquals(new Ergebnis(53, 2, 2), a.ergebnis());
        assertEquals(List.of(29, 17, 7), a.passen());
        assertEquals(7, a.anzahl());
    }

    /** SpO 6.5.3.1.1: im Freien zählen 10er einschließlich X, dann X. Passen zu 6 Pfeilen. */
    @Test
    void freiluftMitX() {
        var a = Pfeilwertung.werte(Turniertyp.FREILUFT, List.of("X", "10", "X", "9", "8", "7"));
        assertEquals(new Ergebnis(54, 3, 2), a.ergebnis());
        assertEquals(List.of(54), a.passen());
    }

    /** SpO 6.7.8.6: 3D zählt 11er und 10er, 2 Pfeile je Ziel. */
    @Test
    void dreiD() {
        var a = Pfeilwertung.werte(Turniertyp.DREI_D, List.of("11", "8", "10", "M", "5", "11"));
        assertEquals(new Ergebnis(45, 2, 1), a.ergebnis());
        assertEquals(List.of(19, 10, 16), a.passen());
    }

    @Test
    void feld() {
        var a = Pfeilwertung.werte(Turniertyp.FELD, List.of("6", "5", "5"));
        assertEquals(new Ergebnis(16, 1, 2), a.ergebnis());
    }

    @Test
    void pruefung() {
        var halle = de.apollon.domain.planung.Rundenvorgabe.fuer(Turniertyp.HALLE, 2,
                de.apollon.domain.model.Bogenart.RECURVE, de.apollon.domain.model.Altersklasse.HERREN, false, null);
        assertTrue(Pfeilwertung.pruefe(halle, List.of("10", "m")).isEmpty());
        assertFalse(Pfeilwertung.pruefe(halle, List.of("X")).isEmpty());
        var dreiD = de.apollon.domain.planung.Rundenvorgabe.fuer(Turniertyp.DREI_D, 2,
                de.apollon.domain.model.Bogenart.RECURVE, de.apollon.domain.model.Altersklasse.HERREN, false, null);
        assertFalse(Pfeilwertung.pruefe(dreiD, List.of("9")).isEmpty());
    }

    /** Aus Pfeilen berechnete Ergebnisse sind immer plausibel. */
    @Test
    void berechnetIstPlausibel() {
        List<String> dreissig = new java.util.ArrayList<>();
        for (int i = 0; i < 30; i++) dreissig.add(i % 3 == 0 ? "10" : i % 3 == 1 ? "9" : "8");
        var a = Pfeilwertung.werte(Turniertyp.HALLE, dreissig);
        assertTrue(Plausibilitaet.pruefe(a.ergebnis(), 30, Turniertyp.HALLE.schema()).isEmpty());
        assertEquals(270, a.ergebnis().ringe());
    }
}
