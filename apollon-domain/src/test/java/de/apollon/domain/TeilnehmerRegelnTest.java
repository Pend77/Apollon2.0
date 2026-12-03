package de.apollon.domain;

import de.apollon.domain.klassen.Dubletten;
import de.apollon.domain.klassen.Dubletten.Person;
import de.apollon.domain.klassen.Klassenschluessel;
import de.apollon.domain.klassen.Klassenwahl;
import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Geschlecht;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeilnehmerRegelnTest {

    private static Klassenschluessel k(Altersklasse ak, Geschlecht g) {
        return new Klassenschluessel(Bogenart.RECURVE, ak, g);
    }

    @Test
    void angeboteneKlasseBleibt() {
        var v = Klassenwahl.vorschlag(k(Altersklasse.JUGEND, Geschlecht.WEIBLICH), Geschlecht.WEIBLICH,
                Set.of(k(Altersklasse.JUGEND, Geschlecht.WEIBLICH)));
        assertEquals(k(Altersklasse.JUGEND, Geschlecht.WEIBLICH), v.klasse().orElseThrow());
        assertFalse(v.ausgewichen());
    }

    /** SpO 0.7.1.1: Die Festschreibung der Jugend gilt nicht, wenn keine Jugendklasse ausgeschrieben ist. */
    @Test
    void jugendOhneJugendklasseGehtZuDenJunioren() {
        var v = Klassenwahl.vorschlag(k(Altersklasse.JUGEND, Geschlecht.WEIBLICH), Geschlecht.WEIBLICH,
                Set.of(k(Altersklasse.JUNIOREN, Geschlecht.WEIBLICH), k(Altersklasse.HERREN, Geschlecht.WEIBLICH)));
        assertEquals(k(Altersklasse.JUNIOREN, Geschlecht.WEIBLICH), v.klasse().orElseThrow());
        assertTrue(v.ausgewichen());
    }

    @Test
    void gemischteSchuelerBekommenBeimAusweichenIhrGeschlecht() {
        var v = Klassenwahl.vorschlag(k(Altersklasse.SCHUELER_B, Geschlecht.GEMISCHT), Geschlecht.WEIBLICH,
                Set.of(k(Altersklasse.SCHUELER_A, Geschlecht.WEIBLICH)));
        assertEquals(k(Altersklasse.SCHUELER_A, Geschlecht.WEIBLICH), v.klasse().orElseThrow());
    }

    @Test
    void seniorenWeichenZuMasterAus() {
        var v = Klassenwahl.vorschlag(k(Altersklasse.SENIOREN, Geschlecht.MAENNLICH), Geschlecht.MAENNLICH,
                Set.of(k(Altersklasse.MASTER, Geschlecht.MAENNLICH), k(Altersklasse.HERREN, Geschlecht.MAENNLICH)));
        assertEquals(k(Altersklasse.MASTER, Geschlecht.MAENNLICH), v.klasse().orElseThrow());
    }

    /** SpO 0.7.1.1: nächsthöhere Klasse, ist auch diese nicht ausgeschrieben, die leistungsstärkste. */
    @Test
    void ohneNaechsthoehereKlasseDieLeistungsstaerkste() {
        var v = Klassenwahl.vorschlag(k(Altersklasse.SCHUELER_C, Geschlecht.GEMISCHT), Geschlecht.WEIBLICH,
                Set.of(k(Altersklasse.SCHUELER_A, Geschlecht.WEIBLICH), k(Altersklasse.HERREN, Geschlecht.WEIBLICH)));
        assertEquals(k(Altersklasse.HERREN, Geschlecht.WEIBLICH), v.klasse().orElseThrow());
        assertTrue(v.ausgewichen());
    }

    @Test
    void ohnePassendeKlasseKeinVorschlag() {
        var v = Klassenwahl.vorschlag(k(Altersklasse.HERREN, Geschlecht.MAENNLICH), Geschlecht.MAENNLICH,
                Set.of(k(Altersklasse.JUGEND, Geschlecht.MAENNLICH)));
        assertTrue(v.klasse().isEmpty());
    }

    @Test
    void dublettenNachNameUndGeburtsdatumOderPass() {
        LocalDate d = LocalDate.of(1990, 5, 1);
        assertTrue(Dubletten.gleich(new Person("Jörg", "Müller", d, null), new Person(" jörg", "MÜLLER ", d, "")));
        assertFalse(Dubletten.gleich(new Person("Jörg", "Müller", d, null), new Person("Jörg", "Müller", d.plusDays(1), null)));
        assertFalse(Dubletten.gleich(new Person("Jörg", "Müller", null, null), new Person("Jörg", "Müller", null, null)));
        assertTrue(Dubletten.gleich(new Person("A", "B", null, "123"), new Person("C", "D", null, " 123 ")));
    }
}
