package de.apollon.domain;

import de.apollon.domain.meldung.Meldeklasse;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Klasse der nächsten Meisterschaft (14 M9): Beispiel 2 aus 02_Wizards, Bezirk an das Land. */
class MeldeklasseTest {

    private final de.apollon.domain.regelwerk.Regelwerksdefinition dsb = Regelwerk.DSB.definition();

    private de.apollon.domain.regelwerk.Runde runde(String schluessel) {
        return dsb.runden().stream().filter(r -> r.schluessel().equals(schluessel)).findFirst().orElseThrow();
    }

    /** SpO 0.7.1.1: Senioren weichen auf Master aus, danach auf Herren. */
    @Test
    void festgelegteKlasse() {
        var senioren = new Klassenkennung("COMPOUND", "SENIOREN", Geschlecht.MAENNLICH);
        assertEquals(List.of("SENIOREN", "MASTER", "HERREN"), Meldeklasse.wahl(dsb, runde("HALLE"), senioren));
        LocalDate geboren = LocalDate.of(1950, 1, 1);
        var gleich = Meldeklasse.ermittle(dsb, runde("HALLE"), senioren, Geschlecht.MAENNLICH, geboren, 2026, 2026, Map.of());
        assertEquals(senioren, gleich.klasse());
        assertNull(gleich.vergleich());
        var als = Meldeklasse.ermittle(dsb, runde("HALLE"), senioren, Geschlecht.MAENNLICH, geboren, 2026, 2026, Map.of(senioren, "MASTER"));
        assertEquals("MASTER", als.klasse().altersgruppe());
        assertNull(als.wechsel());
    }

    /** Jahrgang 2009: 2026 noch Jugend, 2027 Junior. Wer freiwillig höher gestartet ist, bleibt dort. */
    @Test
    void neuesSportjahr() {
        LocalDate geboren = LocalDate.of(2009, 6, 1);
        String alt = dsb.altersgruppe(geboren, LocalDate.of(2026, 1, 1), false).schluessel();
        String neu = dsb.altersgruppe(geboren, LocalDate.of(2027, 1, 1), false).schluessel();
        assertEquals("JUGEND", alt);
        assertEquals("JUNIOREN", neu);
        var jugend = new Klassenkennung("RECURVE", "JUGEND", Geschlecht.MAENNLICH);
        var e = Meldeklasse.ermittle(dsb, runde("FREILUFT"), jugend, Geschlecht.MAENNLICH, geboren, 2026, 2027, Map.of());
        assertEquals("JUNIOREN", e.klasse().altersgruppe());
        assertEquals("wechselt mit dem Sportjahr von Jugend zu Junioren", e.wechsel());
        assertNotNull(e.vergleich(), "60 m und 70 m sind nicht vergleichbar");
        assertNull(Meldeklasse.ermittle(dsb, runde("FREILUFT"), jugend, Geschlecht.MAENNLICH, geboren, 2026, 2026, Map.of()).wechsel());
        // SpO 6.4.1.2.1: Jugend 40 cm oder Las Vegas, Junioren bei Meisterschaften Spot
        assertEquals("geschossen auf 40er, dort ist es Spot. Die Ringe sind nicht vergleichbar",
                Meldeklasse.ermittle(dsb, runde("HALLE"), jugend, Geschlecht.MAENNLICH, geboren, 2026, 2027, Map.of()).vergleich());
        var herren = new Klassenkennung("RECURVE", "HERREN", Geschlecht.MAENNLICH);
        assertEquals(herren, Meldeklasse.ermittle(dsb, runde("FREILUFT"), herren, Geschlecht.MAENNLICH, geboren, 2026, 2027, Map.of()).klasse());
    }

    @Test
    void sportjahrVorschlag() {
        assertEquals(2027, Meldeklasse.sportjahrVorschlag(LocalDate.of(2026, 11, 14), 2026));
        assertEquals(2027, Meldeklasse.sportjahrVorschlag(LocalDate.of(2026, 11, 14), 2027));
        assertEquals(2027, Meldeklasse.sportjahrVorschlag(LocalDate.of(2027, 1, 16), 2027));
    }
}
