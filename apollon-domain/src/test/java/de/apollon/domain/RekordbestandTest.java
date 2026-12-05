package de.apollon.domain;

import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.rekord.Rekord;
import de.apollon.domain.rekord.Rekordbestand;
import de.apollon.domain.rekord.Rekordebene;
import de.apollon.domain.rekord.Rekordliste;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rekorde im Stamm: welcher gilt, welcher ist abgelöst, und Einlesen einer Rekordliste (07 Aufgabe F1). */
class RekordbestandTest {

    private static final Klassenkennung RH = new Klassenkennung("RECURVE", "HERREN", Geschlecht.MAENNLICH);

    private static Rekord r(long id, Rekordebene ebene, String gebiet, int ringe, String datum) {
        return new Rekord(id, Regelwerk.DSB, "HALLE", 2, RH, false, ebene, gebiet, ringe, "Schütze " + id, null, null,
                LocalDate.parse(datum), null);
    }

    /** Jeder Rekord wird vom nächsten derselben Ebene und desselben Gebiets abgelöst, auch wenn er später nachgetragen wird. */
    @Test
    void ketteNachDatum() {
        List<Rekord> alle = List.of(
                r(1, Rekordebene.LAND, "Westfalen", 570, "2019-01-20"),
                r(2, Rekordebene.LAND, "Westfalen", 580, "2024-01-21"),
                // später nachgetragen, aber älter
                r(3, Rekordebene.LAND, "Westfalen", 575, "2021-01-17"),
                // anderes Gebiet und andere Ebene bleiben eigene Ketten
                r(4, Rekordebene.LAND, "Hessen", 560, "2018-01-01"),
                r(5, Rekordebene.KREIS, "Kreis Münster", 550, "2018-01-01"));
        Map<Long, Long> ab = Rekordbestand.abloesungen(alle);
        assertEquals(Map.of(1L, 3L, 3L, 2L), ab);
        assertEquals(List.of(2L, 4L, 5L), Rekordbestand.geltende(alle).stream().map(Rekord::id).toList());
    }

    /** Gebiet ohne Groß- und Kleinschreibung. Gleicher Tag und gleiche Ringe sind gemeinsame Halter (WA Book 2, Art. 5). */
    @Test
    void gemeinsameHalter() {
        List<Rekord> alle = List.of(
                r(1, Rekordebene.LAND, "Westfalen", 570, "2019-01-20"),
                r(2, Rekordebene.LAND, "westfalen ", 580, "2024-01-21"),
                r(3, Rekordebene.LAND, "Westfalen", 580, "2024-01-21"));
        assertEquals(Map.of(1L, 2L), Rekordbestand.abloesungen(alle));
        assertEquals(2, Rekordbestand.geltende(alle).size());
    }

    /** Bei Deutschland und Welt zählt das Gebiet nicht. */
    @Test
    void deutscherRekordOhneGebiet() {
        List<Rekord> alle = List.of(
                r(1, Rekordebene.DEUTSCH, "DSB", 590, "2019-03-01"),
                r(2, Rekordebene.DEUTSCH, null, 592, "2023-03-01"));
        assertEquals(Map.of(1L, 2L), Rekordbestand.abloesungen(alle));
    }

    @Test
    void ebeneAusText() {
        assertEquals(Rekordebene.LAND, Rekordebene.ausText("LR").orElseThrow());
        assertEquals(Rekordebene.LAND, Rekordebene.ausText("Landesrekorde").orElseThrow());
        assertEquals(Rekordebene.DEUTSCH, Rekordebene.ausText("Deutscher Rekord").orElseThrow());
        assertEquals(Rekordebene.KREIS, Rekordebene.ausText("kreis").orElseThrow());
        assertTrue(Rekordebene.ausText("Europa").isEmpty());
    }

    /**
     * Rekordliste mit Klasse in einer Spalte. Ebene und Gebiet gibt das Büro vor, eine Spalte der Datei geht vor.
     * Mannschaften stehen in der Klasse, eine unbekannte Klasse wird nicht übernommen.
     */
    @Test
    void liesKlasseInEinerSpalte() {
        List<List<String>> tabelle = List.of(
                List.of("Klasse", "Ringe", "Name", "Verein", "Ort", "Datum", "Ebene"),
                List.of("Recurve Herren", "581", "Max Muster", "BSC", "Hamm", "20.01.2024", ""),
                List.of("Compound Damen Mannschaft", "1702", "BSC I", "BSC", "Hamm", "21.1.24", ""),
                List.of("Damen Blankbogen", "520", "Eva E", "SV", "", "2019", "DR"),
                List.of("Recurve Master weiblich", "560", "Uta U", "SV", "", "2020-02-02", ""),
                List.of("Armbrust Herren", "500", "Otto O", "", "", "", ""),
                List.of("", "", "", "", "", "", ""));
        var e = Rekordliste.lies(tabelle, null,
                new Rekordliste.Vorgabe(Regelwerk.DSB, Rekordebene.LAND, "Westfalen", "HALLE", 2));
        assertEquals(5, e.zeilen().size());

        Rekord max = e.zeilen().get(0).rekord();
        assertEquals(RH, max.klasse());
        assertFalse(max.mannschaft());
        assertEquals(Rekordebene.LAND, max.ebene());
        assertEquals("Westfalen", max.gebiet());
        assertEquals(LocalDate.of(2024, 1, 20), max.datum());
        assertEquals(2, max.distanzen());

        Rekord team = e.zeilen().get(1).rekord();
        assertTrue(team.mannschaft());
        assertEquals(new Klassenkennung("COMPOUND", "HERREN", Geschlecht.WEIBLICH), team.klasse());
        assertEquals(LocalDate.of(2024, 1, 21), team.datum());

        Rekord eva = e.zeilen().get(2).rekord();
        assertEquals(Rekordebene.DEUTSCH, eva.ebene());
        assertNull(eva.gebiet());
        assertEquals("BLANKBOGEN", eva.klasse().bogenklasse());
        assertEquals(LocalDate.of(2019, 1, 1), eva.datum());

        assertEquals(new Klassenkennung("RECURVE", "MASTER", Geschlecht.WEIBLICH), e.zeilen().get(3).rekord().klasse());

        assertNull(e.zeilen().get(4).rekord());
        assertNotNull(e.zeilen().get(4).fehler());
        assertEquals(6, e.zeilen().get(4).zeilennummer());
    }

    /** Bogen, Altersklasse und Geschlecht in eigenen Spalten, Runde aus der Datei. Ohne Ebene gibt es einen Fehler. */
    @Test
    void liesGetrennteSpalten() {
        List<List<String>> tabelle = List.of(
                List.of("Bogen", "Altersklasse", "Geschlecht", "Runde", "Ergebnis", "Inhaber"),
                List.of("R", "Junioren", "w", "Halle", "575", "Ina I"),
                List.of("C", "Jugend", "m", "Feld", "400", "Jan J"),
                List.of("C", "Jugend", "?", "Halle", "580", "Kai K"));
        var e = Rekordliste.lies(tabelle, null, new Rekordliste.Vorgabe(Regelwerk.DSB, Rekordebene.KREIS, "Kreis Hamm", null, null));
        Rekord ina = e.zeilen().get(0).rekord();
        assertEquals(new Klassenkennung("RECURVE", "JUNIOREN", Geschlecht.WEIBLICH), ina.klasse());
        assertEquals("HALLE", ina.runde());
        assertNull(ina.distanzen());
        assertEquals("FELD", e.zeilen().get(1).rekord().runde());
        assertTrue(e.zeilen().get(2).fehler().contains("Geschlecht"), e.zeilen().get(2).fehler());

        var ohneEbene = Rekordliste.lies(tabelle, null, new Rekordliste.Vorgabe(Regelwerk.DSB, null, null, null, null));
        assertEquals("Welche Ebene hat der Rekord?", ohneEbene.zeilen().get(0).fehler());
    }
}
