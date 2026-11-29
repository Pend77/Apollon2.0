package de.apollon.domain;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.planung.Scheibenplan;
import de.apollon.domain.planung.Scheibenplan.Schuetze;
import de.apollon.domain.planung.Startplatz;
import de.apollon.domain.planung.Umgruppierung;
import de.apollon.domain.planung.Wettkampfvorgabe;
import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.util.Namen;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanungTest {

    @Test
    void zehnSchuetzenAufDreiScheibenGleichmaessig() {
        List<Schuetze> s = new ArrayList<>();
        for (int i = 0; i < 10; i++) s.add(new Schuetze("s" + i, "V" + (i % 5), "RC-Herren"));
        var plan = Scheibenplan.erstelle(s, 4, 1, Scheibenplan.Verteilung.MELDEREIHENFOLGE, new Random(1));
        assertEquals(3, plan.letzteScheibe());
        assertEquals(new Startplatz(1, 'A'), plan.plaetze().get("s0"));
        assertEquals(new Startplatz(3, 'C'), plan.plaetze().get("s9"));
    }

    @Test
    void jedeEinheitBeginntAufNeuerScheibe() {
        List<Schuetze> s = List.of(new Schuetze("a", "X", "RC"), new Schuetze("b", "X", "CU"));
        var plan = Scheibenplan.erstelle(s, 4, 5, Scheibenplan.Verteilung.MELDEREIHENFOLGE, new Random(1));
        assertEquals(5, plan.plaetze().get("a").scheibe());
        assertEquals(6, plan.plaetze().get("b").scheibe());
    }

    @Test
    void auslosungTrenntVereineUndVergibtJedenPlatzEinmal() {
        for (int seed = 0; seed < 50; seed++) {
            List<Schuetze> s = new ArrayList<>();
            for (int i = 0; i < 12; i++) s.add(new Schuetze("s" + i, i < 3 ? "Groß" : "V" + i, "E"));
            var plan = Scheibenplan.erstelle(s, 4, 1, Scheibenplan.Verteilung.AUSLOSEN_VEREINE_TRENNEN, new Random(seed));
            Set<Startplatz> eindeutig = new HashSet<>(plan.plaetze().values());
            assertEquals(12, eindeutig.size());
            Set<Integer> scheibenGross = new HashSet<>();
            for (int i = 0; i < 3; i++) scheibenGross.add(plan.plaetze().get("s" + i).scheibe());
            assertEquals(3, scheibenGross.size());
        }
    }

    @Test
    void umgruppierenNachErgebnisTag1() {
        Map<String, Startplatz> p = Umgruppierung.nachErgebnis(List.of(
                new Umgruppierung.Eintrag("a", "RC", new Ergebnis(300, 0, 0)),
                new Umgruppierung.Eintrag("b", "RC", new Ergebnis(350, 0, 0)),
                new Umgruppierung.Eintrag("c", "RC", null),
                new Umgruppierung.Eintrag("d", "CU", new Ergebnis(400, 0, 0))), 2, 1);
        assertEquals(new Startplatz(1, 'A'), p.get("b"));
        assertEquals(new Startplatz(1, 'B'), p.get("a"));
        assertEquals(new Startplatz(2, 'A'), p.get("c"));
        assertEquals(new Startplatz(3, 'A'), p.get("d"));
    }

    @Test
    void namenFuerUrkunde() {
        assertEquals("Anna Müller", Namen.fuerUrkunde("Müller, Anna"));
        assertEquals("Anna Müller", Namen.fuerUrkunde("Anna Müller"));
        assertTrue(Namen.fuerUrkunde(null).isEmpty());
    }

    @Test
    void vorgabenNachSpoTabellen() {
        var rcHerrenHalleDm = Wettkampfvorgabe.fuer(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, true);
        assertEquals(Wettkampfvorgabe.Auflage.DREIFACH_VERTIKAL, rcHerrenHalleDm.auflage());
        assertEquals(Wettkampfvorgabe.Auflage.CM40,
                Wettkampfvorgabe.fuer(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.HERREN, false).auflage());
        assertEquals(70, Wettkampfvorgabe.fuer(Turniertyp.FREILUFT, Bogenart.RECURVE, Altersklasse.JUNIOREN, true).entfernungMeter());
        assertEquals(60, Wettkampfvorgabe.fuer(Turniertyp.FREILUFT, Bogenart.RECURVE, Altersklasse.MASTER, true).entfernungMeter());
        assertEquals(30, Wettkampfvorgabe.fuer(Turniertyp.FREILUFT, Bogenart.BLANKBOGEN, Altersklasse.SCHUELER_A, true).entfernungMeter());
        assertEquals(Wettkampfvorgabe.Auflage.CM80_6RING,
                Wettkampfvorgabe.fuer(Turniertyp.FREILUFT, Bogenart.COMPOUND, Altersklasse.MASTER, true).auflage());
        assertTrue(Wettkampfvorgabe.fuer(Turniertyp.HALLE, Bogenart.RECURVE, Altersklasse.SCHUELER_C, false).empfehlung());
    }

    @Test
    void dreiDGruppenBisSechs() {
        List<Schuetze> s = new ArrayList<>();
        for (int i = 0; i < 6; i++) s.add(new Schuetze("s" + i, "V" + i, "3D"));
        var plan = Scheibenplan.erstelle(s, Turniertyp.DREI_D.maxSchuetzenProScheibe(), 1,
                Scheibenplan.Verteilung.MELDEREIHENFOLGE, new Random(1));
        assertEquals(1, plan.letzteScheibe());
        assertEquals(new Startplatz(1, 'F'), plan.plaetze().get("s5"));
    }
}
