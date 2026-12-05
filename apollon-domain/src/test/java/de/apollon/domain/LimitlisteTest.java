package de.apollon.domain;

import de.apollon.domain.meldung.Limitliste;
import de.apollon.domain.meldung.Limitliste.Grund;
import de.apollon.domain.meldung.Limitliste.Kandidat;
import de.apollon.domain.meldung.Limitliste.Spalte;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Limitzahlen einlesen und Klassen zuordnen (07 E2). */
class LimitlisteTest {

    private static final List<Kandidat> KLASSEN = List.of(
            new Kandidat(1, "6.20.10", "Recurve Herren"),
            new Kandidat(2, "6.20.11", "Recurve Damen"),
            new Kandidat(3, "6.20.30", "Recurve Junioren männlich"));

    /** 07 E2: CSV mit 3 Klassen, eine unbekannt. 2 Treffer und eine offene Zeile. */
    @Test
    void zweiTrefferUndEineOffeneZeile() {
        var tabelle = List.of(
                List.of("Klasse", "Limit", "Plätze"),
                List.of("Recurve Herren", "560", "40"),
                List.of("6.20.11", "540", ""),
                List.of("Blankbogen Herren", "480", "12"));
        var e = Limitliste.lies(tabelle, null, KLASSEN, Map.of());
        assertEquals(3, e.zeilen().size());
        assertEquals(1, e.zeilen().get(0).klasse());
        assertEquals(Grund.NAME, e.zeilen().get(0).grund());
        assertEquals(40, e.zeilen().get(0).plaetze());
        assertEquals(2, e.zeilen().get(1).klasse());
        assertEquals(Grund.KUERZEL, e.zeilen().get(1).grund());
        assertNull(e.zeilen().get(2).klasse());
        assertEquals(Grund.OFFEN, e.zeilen().get(2).grund());
    }

    /** Eine gemerkte Zuordnung greift beim nächsten Mal, Schreibweise egal. */
    @Test
    void gemerkteZuordnung() {
        var tabelle = List.of(List.of("Klasse", "Limit"), List.of("Jugend m. Recurve", "500"));
        var e = Limitliste.lies(tabelle, null, KLASSEN, Map.of(Limitliste.normal("Jugend M Recurve"), 3));
        assertEquals(3, e.zeilen().get(0).klasse());
        assertEquals(Grund.GEMERKT, e.zeilen().get(0).grund());
    }

    /** Spalten von Hand und Zahlen aus Excel wie "280.0". Ungültige Zahl macht nur die Zeile ungültig. */
    @Test
    void spaltenVonHandUndExcelZahlen() {
        var tabelle = List.of(List.of("A", "B", "C"), List.of("1", "Herren", "280.0"), List.of("2", "Damen", "viel"));
        var e = Limitliste.lies(tabelle, Map.of(Spalte.KUERZEL, 0, Spalte.KLASSE, 1, Spalte.RINGE, 2), KLASSEN, Map.of());
        assertEquals(280, e.zeilen().get(0).ringe());
        assertEquals(1, e.zeilen().get(0).klasse());
        assertEquals(Grund.NUMMER, e.zeilen().get(0).grund());
        assertEquals("Limitzahl „viel“ ist keine ganze Zahl.", e.zeilen().get(1).fehler());
    }

    /** Eine Limitzahl über dem höchsten möglichen Ergebnis ist ein Lesefehler (07 I1 Punkt 5). */
    @Test
    void limitzahlUeberDemHoechstwert() {
        assertNull(Limitliste.pruefeRinge(560, 600));
        assertNull(Limitliste.pruefeRinge(600, 600));
        assertNull(Limitliste.pruefeRinge(null, 600));
        assertEquals("Die Limitzahl 5600 ist höher als möglich (höchstens 600).", Limitliste.pruefeRinge(5600, 600));
    }
}
