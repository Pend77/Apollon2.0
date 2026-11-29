package de.apollon.domain;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.planung.Einheiten;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EinheitenTest {

    /** SpO 6.4.1.2.1: Recurve Herren und Master schießen 18 m auf 40 cm, Schüler B dagegen auf 80 cm. */
    @Test
    void halleTeiltNachEntfernungUndAuflage() {
        String rh = Einheiten.einheit(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, false);
        String rm = Einheiten.einheit(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.MASTER, false);
        String sb = Einheiten.einheit(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.SCHUELER_B, false);
        assertEquals(rh, rm);
        assertNotEquals(rh, sb);
    }

    @Test
    void feldTeiltNachBogenUndAlter() {
        assertEquals("RECURVE|HERREN", Einheiten.einheit(Turniertyp.FELD, Bogenart.RECURVE, Altersklasse.HERREN, false));
        assertTrue(Einheiten.vorgabe(Turniertyp.DREI_D, Bogenart.RECURVE, Altersklasse.HERREN, false).isEmpty());
    }

    /** SpO 6.4.1.2.1 und 6.5.1.2.1: Schüler C schießen in der Halle 30 und im Freien 36 Pfeile, also eine Distanz. */
    @Test
    void schuelerCSchiessenWenigerDistanzen() {
        assertEquals(2, Einheiten.distanzen(Turniertyp.HALLE, 2, Bogenart.RECURVE, Altersklasse.HERREN, false));
        assertEquals(1, Einheiten.distanzen(Turniertyp.HALLE, 2, Bogenart.RECURVE, Altersklasse.SCHUELER_C, false));
        assertEquals(1, Einheiten.distanzen(Turniertyp.FREILUFT, 2, Bogenart.RECURVE, Altersklasse.SCHUELER_C, false));
        assertEquals(2, Einheiten.distanzen(Turniertyp.FELD, 2, Bogenart.RECURVE, Altersklasse.SCHUELER_C, false));
        assertEquals(1, Einheiten.distanzen(Turniertyp.HALLE, 1, Bogenart.RECURVE, Altersklasse.HERREN, false));
    }

    @Test
    void nurRingePrueftNurDieObergrenze() {
        assertTrue(de.apollon.domain.wertung.Plausibilitaet.pruefeNurRinge(280, 30, de.apollon.domain.model.Wertungsschema.HALLE).isEmpty());
        assertEquals(1, de.apollon.domain.wertung.Plausibilitaet.pruefeNurRinge(301, 30, de.apollon.domain.model.Wertungsschema.HALLE).size());
    }

    /** Nachmeldungen nach der Automatik: freie Plätze gleicher Einheit, sonst neue Scheibe. Bestehendes bleibt. */
    @Test
    void nachmeldungenErgaenzen() {
        var vorhanden = java.util.List.of(
                new de.apollon.domain.planung.Scheibenplan.Belegung(new de.apollon.domain.planung.Startplatz(1, 'A'), "18m|CM40"),
                new de.apollon.domain.planung.Scheibenplan.Belegung(new de.apollon.domain.planung.Startplatz(1, 'C'), "18m|CM40"),
                new de.apollon.domain.planung.Scheibenplan.Belegung(new de.apollon.domain.planung.Startplatz(2, 'A'), "18m|CM80"));
        var neu = de.apollon.domain.planung.Scheibenplan.ergaenze(java.util.List.of(
                new de.apollon.domain.planung.Scheibenplan.Schuetze("x", "V", "18m|CM40"),
                new de.apollon.domain.planung.Scheibenplan.Schuetze("y", "V", "18m|CM40"),
                new de.apollon.domain.planung.Scheibenplan.Schuetze("z", "V", "18m|CM40"),
                new de.apollon.domain.planung.Scheibenplan.Schuetze("k", "V", "18m|CM80")), vorhanden, 4);
        assertEquals("1B", neu.get("x").toString());
        assertEquals("1D", neu.get("y").toString());
        assertEquals("3A", neu.get("z").toString());
        assertEquals("2B", neu.get("k").toString());
    }

    /** SpO 6.4.1.2: Halle 40er oder Spot frei wählbar, bei Meisterschaften Spot Pflicht. Blank und Schüler fest. */
    @Test
    void auflagenwahlHalle() {
        var w = de.apollon.domain.planung.Wettkampfvorgabe.wahl(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, false);
        assertEquals(java.util.List.of(de.apollon.domain.planung.Wettkampfvorgabe.Auflage.CM40,
                de.apollon.domain.planung.Wettkampfvorgabe.Auflage.DREIFACH_VERTIKAL), w);
        assertEquals("40er", w.get(0).kurz());
        assertEquals("Spot", w.get(1).kurz());
        assertEquals(1, de.apollon.domain.planung.Wettkampfvorgabe.wahl(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, true).size());
        assertEquals(2, de.apollon.domain.planung.Wettkampfvorgabe.wahl(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.JUGEND, true).size());
        assertEquals(1, de.apollon.domain.planung.Wettkampfvorgabe.wahl(Turniertyp.HALLE, Bogenart.BLANKBOGEN, Altersklasse.HERREN, false).size());
        assertEquals(1, de.apollon.domain.planung.Wettkampfvorgabe.wahl(Turniertyp.HALLE, Bogenart.COMPOUND, Altersklasse.SCHUELER_A, false).size());
        assertEquals(1, de.apollon.domain.planung.Wettkampfvorgabe.wahl(Turniertyp.FREILUFT, Bogenart.RECURVE, Altersklasse.HERREN, false).size());
        // 40er und Spot teilen sich keine Scheibe
        assertNotEquals(
                Einheiten.einheit(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, false, w.get(0)),
                Einheiten.einheit(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, false, w.get(1)));
    }

    /** SpO 6.3.2.3 und 6.7.8.2: Halle bis 4 je Scheibe, 3D bis 6 je Gruppe. */
    @Test
    void positionenJeTyp() {
        assertDoesNotThrow(() -> Einheiten.pruefePosition(Turniertyp.HALLE, 'D'));
        assertThrows(IllegalArgumentException.class, () -> Einheiten.pruefePosition(Turniertyp.HALLE, 'E'));
        assertDoesNotThrow(() -> Einheiten.pruefePosition(Turniertyp.DREI_D, 'F'));
    }
}
