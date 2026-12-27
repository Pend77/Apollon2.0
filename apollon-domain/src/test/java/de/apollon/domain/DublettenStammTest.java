package de.apollon.domain;

import de.apollon.domain.klassen.Dubletten;
import de.apollon.domain.klassen.Dubletten.Person;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Vorschläge zum Zusammenführen im Stamm (14 M4). */
class DublettenStammTest {

    private static final LocalDate D = LocalDate.of(1990, 2, 1);

    @Test
    void ohneGeburtsdatumNurVielleicht() {
        assertTrue(Dubletten.vielleicht(new Person("Anton", "Müller", D, null), new Person("anton", "Müller", null, "9")));
        assertFalse(Dubletten.vielleicht(new Person("Anton", "Müller", D, null), new Person("Anton", "Müller", D.plusDays(1), null)));
        assertFalse(Dubletten.vielleicht(new Person("Anton", "Müller", D, "8"), new Person("Anton", "Müller", null, "9")));
    }

    @Test
    void vereinOhneZusatz() {
        assertEquals(Dubletten.verein("BSC Hamm"), Dubletten.verein("BSC Hamm e. V."));
        assertEquals(Dubletten.verein("BSC-Hamm eV"), Dubletten.verein("bsc hamm"));
        assertNotEquals(Dubletten.verein("SV Hamm 1"), Dubletten.verein("SV Hamm 2"));
        assertNotEquals(Dubletten.verein("SV Neveda"), Dubletten.verein("SV Nda"));
    }
}
