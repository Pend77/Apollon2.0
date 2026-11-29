package de.apollon.domain;

import de.apollon.domain.klassen.KlassenKatalog;
import de.apollon.domain.klassen.Klassenermittlung;
import de.apollon.domain.klassen.Klassenschluessel;
import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KlassenermittlungTest {

    @Test
    void sportjahrBeginntImOktober() {
        assertEquals(2026, Klassenermittlung.sportjahr(LocalDate.of(2026, 9, 30)));
        assertEquals(2027, Klassenermittlung.sportjahr(LocalDate.of(2026, 10, 1)));
    }

    @Test
    void jugendlicheWerdenImOktoberSchonJunior() {
        LocalDate geb = LocalDate.of(2009, 6, 1);
        Klassenermittlung k = Klassenermittlung.standard();
        assertEquals(Altersklasse.JUGEND,
                k.ermittle(Bogenart.RECURVE, Geschlecht.MAENNLICH, geb, LocalDate.of(2026, 9, 1)).altersklasse());
        assertEquals(Altersklasse.JUNIOREN,
                k.ermittle(Bogenart.RECURVE, Geschlecht.MAENNLICH, geb, LocalDate.of(2026, 11, 1)).altersklasse());
    }

    @Test
    void schuelerBSindGemischt() {
        Klassenschluessel s = Klassenermittlung.standard()
                .ermittle(Bogenart.BLANKBOGEN, Geschlecht.WEIBLICH, LocalDate.of(2015, 3, 3), LocalDate.of(2026, 2, 1));
        assertEquals(Altersklasse.SCHUELER_B, s.altersklasse());
        assertEquals(Geschlecht.GEMISCHT, s.geschlecht());
    }

    @Test
    void spoZifferRecurveDamenHalle() {
        Klassenschluessel s = new Klassenschluessel(Bogenart.RECURVE, Altersklasse.HERREN, Geschlecht.WEIBLICH);
        assertEquals("6.20.11", s.spoZiffer(Turniertyp.HALLE).orElseThrow());
        assertEquals("Recurve Damen", s.bezeichnung());
        assertEquals("6.40.10", new Klassenschluessel(Bogenart.BLANKBOGEN, Altersklasse.HERREN, Geschlecht.MAENNLICH)
                .spoZiffer(Turniertyp.FELD).orElseThrow());
        assertTrue(new Klassenschluessel(Bogenart.LANGBOGEN, Altersklasse.HERREN, Geschlecht.MAENNLICH)
                .spoZiffer(Turniertyp.FREILUFT).isEmpty());
    }

    @Test
    void masterDarfInHerrenStartenAberNichtUmgekehrt() {
        assertTrue(Klassenermittlung.alterPasstZuKlasse(55, Altersklasse.HERREN));
        assertFalse(Klassenermittlung.alterPasstZuKlasse(30, Altersklasse.MASTER));
    }

    @Test
    void katalogEnthaeltJeBogen14Klassen() {
        // 6 Altersklassen getrennt (12) plus Schüler B und C gemischt (2)
        // Halle: Recurve, Compound, Blank, Langbogen
        assertEquals(4 * 14, KlassenKatalog.standard(Turniertyp.HALLE).size());
        // Freiluft ohne Langbogen, Meisterschaft ohne Schüler C
        assertEquals(3 * 13, KlassenKatalog.standard(Turniertyp.FREILUFT, true).size());
        // 3D mit Traditionellem Bogen, Feld nur drei Bogenarten
        assertEquals(5 * 14, KlassenKatalog.standard(Turniertyp.DREI_D).size());
        assertEquals(3 * 14, KlassenKatalog.standard(Turniertyp.FELD).size());
        assertEquals("Recurve Herren", KlassenKatalog.standard(Turniertyp.HALLE).get(0).bezeichnung());
    }
}
