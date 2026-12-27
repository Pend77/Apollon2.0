package de.apollon.domain;

import de.apollon.domain.klassen.Klassenaufstieg;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.dbsv.DbsvRegelwerk;
import de.apollon.domain.regelwerk.ifaa.IfaaRegelwerk;
import de.apollon.domain.regelwerk.wa.WaRegelwerk;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Nächsthöhere Klasse bei zu wenigen Meldungen (04 Nr. 63), je Regelwerk. */
class KlassenaufstiegTest {

    private static final Geschlecht M = Geschlecht.MAENNLICH;
    private static final Geschlecht W = Geschlecht.WEIBLICH;

    private static Klassenkennung k(String bogen, String alter, Geschlecht g) {
        return new Klassenkennung(bogen, alter, g);
    }

    /** SpO 0.7.1.1: nächsthöhere Klasse, ist sie nicht ausgeschrieben, Herren bzw. Damen. */
    @Test
    void dsbNaechsthoehereSonstHerren() {
        var dsb = Regelwerk.DSB.definition();
        var senioren = k("RECURVE", "SENIOREN", M);
        var master = k("RECURVE", "MASTER", M);
        var herren = k("RECURVE", "HERREN", M);
        assertEquals(Optional.of(master), Klassenaufstieg.ziel(dsb, senioren, M, List.of(senioren, master, herren)));
        assertEquals(Optional.of(herren), Klassenaufstieg.ziel(dsb, senioren, M, List.of(senioren, herren)));
        // Ein anderer Bogen ist nie das Ziel
        assertEquals(Optional.empty(), Klassenaufstieg.ziel(dsb, senioren, M, List.of(senioren, k("COMPOUND", "HERREN", M))));
        assertFalse(Klassenaufstieg.geregelt(dsb, herren));
    }

    /** Aus einer gemischten Klasse geht jeder in die Klasse seines Geschlechts, sonst in die gemischte. */
    @Test
    void gemischteKlasseTeiltSichNachGeschlecht() {
        var dsb = Regelwerk.DSB.definition();
        var c = k("RECURVE", "SCHUELER_C", Geschlecht.GEMISCHT);
        var bm = k("RECURVE", "SCHUELER_B", M);
        var bw = k("RECURVE", "SCHUELER_B", W);
        assertEquals(Optional.of(bm), Klassenaufstieg.ziel(dsb, c, M, List.of(c, bm, bw)));
        assertEquals(Optional.of(bw), Klassenaufstieg.ziel(dsb, c, W, List.of(c, bm, bw)));
        var b = k("RECURVE", "SCHUELER_B", Geschlecht.GEMISCHT);
        assertEquals(Optional.of(b), Klassenaufstieg.ziel(dsb, c, W, List.of(c, b)));
    }

    /** WA Book 2 4.2, DFBV 4.2 bis 4.6, DBSV WKO 1.11.3. */
    @Test
    void andereRegelwerke() {
        var wa = Regelwerk.WA.definition();
        assertEquals(List.of(WaRegelwerk.U21, WaRegelwerk.ALLGEMEIN), wa.aufstieg(WaRegelwerk.U18));
        assertEquals(List.of(WaRegelwerk.ALLGEMEIN), wa.aufstieg(WaRegelwerk.AB50));
        assertFalse(Klassenaufstieg.geregelt(wa, k(WaRegelwerk.RECURVE, WaRegelwerk.ALLGEMEIN, M)));

        var ifaa = Regelwerk.IFAA.definition();
        assertEquals(List.of(IfaaRegelwerk.JUNGE_SENIOREN, IfaaRegelwerk.ERWACHSENE), ifaa.aufstieg(IfaaRegelwerk.SENIOREN));
        // Schüler dürfen beim DFBV keine ältere Klasse wählen
        assertTrue(ifaa.aufstieg(IfaaRegelwerk.SCHUELER).isEmpty());

        var dbsv = Regelwerk.DBSV.definition();
        assertEquals(dbsv.naechsthoehere(DbsvRegelwerk.ALLGEMEIN), dbsv.aufstieg(DbsvRegelwerk.ALLGEMEIN));
    }
}
