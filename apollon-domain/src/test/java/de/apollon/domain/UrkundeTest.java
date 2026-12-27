package de.apollon.domain;

import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.urkunde.Meistertitel;
import de.apollon.domain.urkunde.Platzhalter;
import de.apollon.domain.urkunde.Urkundenvorlage;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Urkunden (14 M14): Meistertitel nach SpO 0.14.1, Platzhalter und mitgelieferte Vorlagen. */
class UrkundeTest {

    private static Optional<String> titel(Ebene ebene, String gruppe, Geschlecht g, String name, int platz) {
        return Meistertitel.einzel(Regelwerk.DSB, ebene, new Klassenkennung("RECURVE", gruppe, g), name, platz);
    }

    /** SpO 0.14.1: „Bei der Herren- und Damenklasse entfällt die Nennung der Wettkampfklasse.“ */
    @Test
    void herrenUndDamenOhneKlasse() {
        assertEquals("Landesmeister", titel(Ebene.LAND, "HERREN", Geschlecht.MAENNLICH, "Recurve Herren", 1).orElseThrow());
        assertEquals("Landesmeisterin", titel(Ebene.LAND, "HERREN", Geschlecht.WEIBLICH, "Recurve Damen", 1).orElseThrow());
        assertEquals("Deutscher Meister", titel(Ebene.DEUTSCH, "HERREN", Geschlecht.MAENNLICH, "Recurve Herren", 1).orElseThrow());
        assertEquals("Deutsche Meisterin", titel(Ebene.DEUTSCH, "HERREN", Geschlecht.WEIBLICH, "Recurve Damen", 1).orElseThrow());
    }

    /** SpO 0.14.1: „mit Nennung der Wettkampfklasse, z. B. Vereinsmeister Jugendklasse“ */
    @Test
    void andereKlassenMitNamen() {
        assertEquals("Vereinsmeister Recurve Jugend", titel(Ebene.VEREIN, "JUGEND", Geschlecht.MAENNLICH, "Recurve Jugend", 1).orElseThrow());
    }

    @Test
    void titelNurFuerDenErstenEinerMeisterschaftDesDsb() {
        assertTrue(titel(Ebene.KREIS, "HERREN", Geschlecht.MAENNLICH, "Recurve Herren", 2).isEmpty());
        assertTrue(titel(null, "HERREN", Geschlecht.MAENNLICH, "Recurve Herren", 1).isEmpty());
        assertTrue(Meistertitel.einzel(Regelwerk.WA, Ebene.LAND, new Klassenkennung("RECURVE", "HERREN", Geschlecht.MAENNLICH), "x", 1).isEmpty());
    }

    @Test
    void platzhalterUndKlammern() {
        Map<Platzhalter, String> w = Map.of(Platzhalter.NAME, "Eva $1", Platzhalter.PLATZ, "2", Platzhalter.DATUM, "am 6. März 2027");
        assertEquals("Eva $1", Platzhalter.setzeEin("{Name}", w));
        assertEquals("Bei der am 6. März 2027 ausgetragenen", Platzhalter.setzeEin("Bei der {Datum}[ in {Ort}] ausgetragenen", w));
        assertNull(Platzhalter.setzeEin("Rekord: {Rekord}", w), "ohne Rekord entfällt die Zeile");
        assertEquals("Urkunde", Platzhalter.setzeEin("Urkunde", w));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Platzhalter.pruefe("{Nahme}")).getMessage().contains("{Nahme}"));
    }

    @Test
    void mitgelieferteVorlagenSindGueltig() {
        Urkundenvorlage.schlicht().geprueft();
        Urkundenvorlage.vordruck().geprueft();
        assertThrows(IllegalArgumentException.class, () -> new Urkundenvorlage(10, 100, true, false, List.of(), List.of()).geprueft());
        assertThrows(IllegalArgumentException.class, () -> new Urkundenvorlage(300, 100, true, false,
                Urkundenvorlage.schlicht().zeilen(), List.of()).geprueft());
    }
}
