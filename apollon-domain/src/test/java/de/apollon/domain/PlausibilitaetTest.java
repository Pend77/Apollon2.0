package de.apollon.domain;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Wertungsschema;
import de.apollon.domain.wertung.Plausibilitaet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlausibilitaetTest {

    @Test
    void gueltigesHallenergebnis() {
        assertTrue(Plausibilitaet.pruefe(new Ergebnis(270, 12, 10), 30, Wertungsschema.HALLE).isEmpty());
    }

    @Test
    void zuWenigRingeFuerDieZehner() {
        var m = Plausibilitaet.pruefe(new Ergebnis(100, 12, 0), 30, Wertungsschema.HALLE);
        assertEquals(1, m.size());
        assertTrue(m.get(0).contains("mindestens 120"));
    }

    @Test
    void zuVieleRingeFuerDieZehner() {
        // 2 Zehner, 0 Neuner, 28 Pfeile höchstens 8 = 244
        assertEquals(1, Plausibilitaet.pruefe(new Ergebnis(250, 2, 0), 30, Wertungsschema.HALLE).size());
    }

    @Test
    void xNichtMehrAlsZehnerImFreien() {
        var m = Plausibilitaet.pruefe(new Ergebnis(300, 5, 6), 36, Wertungsschema.FREILUFT);
        assertTrue(m.stream().anyMatch(t -> t.contains("nicht mehr X")));
    }

    @Test
    void feldMaximal6ProPfeil() {
        assertEquals(1, Plausibilitaet.pruefe(new Ergebnis(433, 72, 0), 72, Wertungsschema.FELD).size());
        assertTrue(Plausibilitaet.pruefe(new Ergebnis(432, 72, 0), 72, Wertungsschema.FELD).isEmpty());
    }
}
