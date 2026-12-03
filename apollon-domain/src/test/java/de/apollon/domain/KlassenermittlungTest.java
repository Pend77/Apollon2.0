package de.apollon.domain;

import de.apollon.domain.klassen.Hoehermeldung;
import de.apollon.domain.klassen.KlassenKatalog;
import de.apollon.domain.klassen.Klassenermittlung;
import de.apollon.domain.klassen.Klassenschluessel;
import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KlassenermittlungTest {

    /** SpO 0.1.5: Das Sportjahr entspricht dem Kalenderjahr, auch im Oktober. */
    @Test
    void sportjahrIstDasKalenderjahr() {
        assertEquals(2026, Klassenermittlung.sportjahr(LocalDate.of(2026, 9, 30)));
        assertEquals(2026, Klassenermittlung.sportjahr(LocalDate.of(2026, 10, 1)));
        assertEquals(2027, Klassenermittlung.sportjahr(LocalDate.of(2026, 10, 1), true));
    }

    private static final LocalDate GEB_2012 = LocalDate.of(2012, 4, 1);
    private static final LocalDate NOVEMBER = LocalDate.of(2026, 11, 15);

    @Test
    void imNovemberGiltDasLaufendeSportjahr() {
        int sj = Klassenermittlung.sportjahr(NOVEMBER);
        assertEquals(2026, sj);
        assertEquals(14, Klassenermittlung.alterImSportjahr(GEB_2012, sj));
        assertEquals(Altersklasse.SCHUELER_A, Klassenermittlung.standard()
                .ermittle(Bogenart.RECURVE, Geschlecht.MAENNLICH, GEB_2012, NOVEMBER).altersklasse());
    }

    @Test
    void mitKlassenDesFolgendenSportjahresSchonJugend() {
        int sj = Klassenermittlung.sportjahr(NOVEMBER, true);
        assertEquals(2027, sj);
        assertEquals(15, Klassenermittlung.alterImSportjahr(GEB_2012, sj));
        assertEquals(Altersklasse.JUGEND, Klassenermittlung.standard()
                .ermittle(Bogenart.RECURVE, Geschlecht.MAENNLICH, GEB_2012, sj, null).altersklasse());
    }

    /** SpO 0.1.5: nur unterhalb der Landesmeisterschaft und nur von Oktober bis Dezember, für alle Turnierarten. */
    @Test
    void folgendesSportjahrNurUnterhalbDerLandesmeisterschaftAbOktober() {
        assertTrue(Klassenermittlung.folgendesSportjahrVorschlagen(Ebene.KREIS, NOVEMBER));
        assertFalse(Klassenermittlung.folgendesSportjahrVorschlagen(Ebene.LAND, NOVEMBER));
        assertFalse(Klassenermittlung.folgendesSportjahrVorschlagen(Ebene.KREIS, LocalDate.of(2026, 9, 15)));
        assertTrue(Klassenermittlung.folgendesSportjahrErlaubt(Ebene.BEZIRK, LocalDate.of(2026, 12, 31)));
        assertFalse(Klassenermittlung.folgendesSportjahrErlaubt(Ebene.DEUTSCH, NOVEMBER));
        assertFalse(Klassenermittlung.folgendesSportjahrErlaubt(null, NOVEMBER));
        assertTrue(Ebene.VEREIN.unterhalbLand());
        assertFalse(Ebene.LAND.unterhalbLand());
    }

    /** SpO 0.7.1.1: Die Höhermeldung gilt ein Sportjahr lang und geht der Altersregel vor. */
    @Test
    void hoehermeldungJuniorZuHerrenNurIn2027() {
        LocalDate geb = LocalDate.of(2008, 5, 5); // 2027: 19 Jahre, 2028: 20 Jahre, Junioren
        List<Hoehermeldung> meldungen = List.of(new Hoehermeldung(2027, Altersklasse.HERREN));
        Klassenermittlung k = Klassenermittlung.standard();
        assertEquals(Altersklasse.HERREN, k.ermittle(Bogenart.RECURVE, Geschlecht.MAENNLICH, geb, 2027,
                Hoehermeldung.fuer(meldungen, 2027).orElse(null)).altersklasse());
        assertEquals(Altersklasse.JUNIOREN, k.ermittle(Bogenart.RECURVE, Geschlecht.MAENNLICH, geb, 2028,
                Hoehermeldung.fuer(meldungen, 2028).orElse(null)).altersklasse());
    }

    /**
     * Grafik "Leistungsstärkere Wettkampfklassen" in SpO 0.7.1.1 (Teil 0 S. 22), docs/05_SpO_Regeln.md:
     * Junioren zu Herren I, Herren II zu I, Herren III zu II oder I. Bogen: I Herren, II Master, III Senioren.
     */
    @Test
    void erlaubteHoehermeldungenNachDerGrafik() {
        assertTrue(Hoehermeldung.istHoeher(Altersklasse.JUNIOREN, Altersklasse.HERREN));
        assertTrue(Hoehermeldung.istHoeher(Altersklasse.MASTER, Altersklasse.HERREN));
        assertTrue(Hoehermeldung.istHoeher(Altersklasse.SENIOREN, Altersklasse.MASTER));
        assertTrue(Hoehermeldung.istHoeher(Altersklasse.SENIOREN, Altersklasse.HERREN));
    }

    /** SpO 0.7.1.1: Schüler- und Jugendklassen sind festgeschrieben. Junioren nur zu Herren, nie zu Master. */
    @Test
    void verboteneHoehermeldungenNachDerGrafik() {
        assertFalse(Hoehermeldung.istHoeher(Altersklasse.SCHUELER_C, Altersklasse.SCHUELER_B));
        assertFalse(Hoehermeldung.istHoeher(Altersklasse.SCHUELER_B, Altersklasse.SCHUELER_A));
        assertFalse(Hoehermeldung.istHoeher(Altersklasse.SCHUELER_A, Altersklasse.JUGEND));
        assertFalse(Hoehermeldung.istHoeher(Altersklasse.JUGEND, Altersklasse.JUNIOREN));
        assertFalse(Hoehermeldung.istHoeher(Altersklasse.JUGEND, Altersklasse.HERREN));
        assertFalse(Hoehermeldung.istHoeher(Altersklasse.JUNIOREN, Altersklasse.MASTER));
        assertFalse(Hoehermeldung.istHoeher(Altersklasse.JUNIOREN, Altersklasse.JUGEND));
        assertFalse(Hoehermeldung.istHoeher(Altersklasse.HERREN, Altersklasse.MASTER));
        assertFalse(Hoehermeldung.istHoeher(Altersklasse.MASTER, Altersklasse.SENIOREN));
        assertFalse(Hoehermeldung.istHoeher(Altersklasse.HERREN, Altersklasse.HERREN));
        // Eine nicht erlaubte Meldung wird bei der Klassenermittlung nicht beachtet
        assertEquals(Altersklasse.JUGEND, Klassenermittlung.standard().ermittle(Bogenart.RECURVE, Geschlecht.MAENNLICH,
                LocalDate.of(2011, 5, 5), 2027, Altersklasse.JUNIOREN).altersklasse());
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
