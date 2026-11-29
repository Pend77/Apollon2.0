package de.apollon.domain;

import de.apollon.domain.mannschaft.Mannschaftsergebnis;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.mannschaft.Mannschaftswertung;
import de.apollon.domain.mannschaft.Mannschaftswertung.Mitglied;
import de.apollon.domain.mannschaft.Vereinsmannschaften;
import de.apollon.domain.mannschaft.Vereinsmannschaften.Kandidat;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Wertungsschema;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MannschaftTest {

    @Test
    void vierSchuetzenDieBestenDreiZaehlen() {
        Mannschaftsergebnis r = Mannschaftswertung.werte(List.of(
                new Mitglied("a", new Ergebnis(500, 10, 5)), new Mitglied("b", new Ergebnis(520, 11, 5)),
                new Mitglied("c", new Ergebnis(480, 8, 5)), new Mitglied("d", new Ergebnis(510, 9, 5))), Mannschaftsregel.APOLLON, Wertungsschema.HALLE);
        assertEquals(1530, r.summe().ringe());
        assertEquals(List.of("c"), r.gestrichen());
    }

    @Test
    void fehlendesErgebnisLaesstMannschaftPlatzen() {
        assertTrue(Mannschaftswertung.werte(List.of(new Mitglied("a", new Ergebnis(1, 0, 0)),
                new Mitglied("b", null)), Mannschaftsregel.APOLLON, Wertungsschema.HALLE).geplatzt());
    }

    @Test
    void nurZweiBisVierSchuetzen() {
        assertThrows(IllegalArgumentException.class,
                () -> Mannschaftswertung.werte(List.of(new Mitglied("a", Ergebnis.NULL)), Mannschaftsregel.APOLLON, Wertungsschema.HALLE));
    }

    @Test
    void vereinsmannschaftenWerdenNachLeistungGebildet() {
        List<Kandidat> k = List.of(
                new Kandidat("1", "BSV Nord", new Ergebnis(500, 0, 0)), new Kandidat("2", "bsv nord ", new Ergebnis(510, 0, 0)),
                new Kandidat("3", "BSV Nord", new Ergebnis(520, 0, 0)), new Kandidat("4", "BSV Nord", new Ergebnis(400, 0, 0)),
                new Kandidat("5", "BSV Nord", new Ergebnis(410, 0, 0)), new Kandidat("6", "BSV Nord", new Ergebnis(420, 0, 0)),
                new Kandidat("7", "BSV Nord", new Ergebnis(300, 0, 0)), new Kandidat("8", "SV Süd", new Ergebnis(450, 0, 0)));
        var v = Vereinsmannschaften.bilde(k, 3, Wertungsschema.HALLE);
        assertEquals(2, v.size());
        assertEquals("BSV Nord I", v.get(0).name());
        assertEquals(List.of("3", "2", "1"), v.get(0).mitglieder());
        assertEquals("BSV Nord II", v.get(1).name());
    }

    @Test
    void spoMannschaftGenauDreiGleicherVereinGleicheKlasse() {
        assertThrows(IllegalArgumentException.class, () -> Mannschaftswertung.werte(List.of(
                new Mitglied("a", Ergebnis.NULL), new Mitglied("b", Ergebnis.NULL)), Mannschaftsregel.SPO, Wertungsschema.HALLE));
        var m = Mannschaftswertung.pruefeZusammensetzung(Mannschaftsregel.SPO,
                List.of("BSV", "BSV", "SV Süd"), List.of("RC-H", "RC-H", "RC-M"));
        assertEquals(2, m.size());
        assertTrue(Mannschaftswertung.pruefeZusammensetzung(Mannschaftsregel.SPO,
                List.of("BSV", "bsv ", "BSV"), List.of("RC-H", "RC-H", "RC-H")).isEmpty());
    }
}
