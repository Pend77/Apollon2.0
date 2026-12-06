package de.apollon.domain;

import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.rekord.Rekord;
import de.apollon.domain.rekord.Rekordbestand;
import de.apollon.domain.rekord.Rekordebene;
import de.apollon.domain.rekord.Rekordpruefung;
import de.apollon.domain.rekord.Rekordpruefung.Leistung;
import de.apollon.domain.rekord.Rekordpruefung.Wertung;
import de.apollon.domain.rekord.Rekorduebernahme;
import de.apollon.domain.rekord.Rekorduebernahme.Kandidat;
import de.apollon.domain.rekord.Rekorduebernahme.Vorschlag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Neue Rekorde in den Stamm übernehmen (07 Aufgabe F3, SpO 0.14). */
class RekorduebernahmeTest {

    private static final LocalDate TAG = LocalDate.of(2027, 1, 16);
    private static final Klassenkennung RH = new Klassenkennung("RECURVE", "HERREN", Geschlecht.MAENNLICH);
    private static final Klassenkennung RJ = new Klassenkennung("RECURVE", "JUNIOREN", Geschlecht.MAENNLICH);

    private static final Rekord LR_HERREN = new Rekord(1L, Regelwerk.DSB, "HALLE", 2, RH, false, Rekordebene.LAND,
            "Westfalen", 575, "Alt", "SV Alt", null, LocalDate.of(2020, 1, 1), null);

    private static final Rekordpruefung.Turnier TURNIER = new Rekordpruefung.Turnier(Regelwerk.DSB,
            Regelwerk.DSB.definition().runde("HALLE"), TAG, null, false, false,
            List.of(new Wertung(Rekordebene.LAND, "Westfalen", false)));

    private static Kandidat kandidat(String name, Klassenkennung k, int ringe) {
        var m = Rekordpruefung.pruefe(TURNIER, new Leistung(k, false, 2, ringe, "BSC", true), List.of(LR_HERREN));
        assertEquals(1, m.size());
        return new Kandidat(name, "BSC", ringe, m.get(0));
    }

    /** Ein Junior bricht den Herrenrekord: Der neue Rekord steht in der Herrenklasse und löst den alten ab. */
    @Test
    void juniorStehtInDerHerrenklasse() {
        Rekord neu = Rekorduebernahme.neuerRekord(kandidat("Carl", RJ, 580), TAG, "Hamm");
        assertEquals(RH, neu.klasse());
        assertEquals(Rekordebene.LAND, neu.ebene());
        assertEquals("Westfalen", neu.gebiet());
        assertEquals(580, neu.ringe());
        assertEquals(TAG, neu.datum());
        assertEquals(LR_HERREN.schluessel(), neu.schluessel());
        // Im Stamm löst er den alten ab
        Rekord gespeichert = new Rekord(2L, neu.regelwerk(), neu.runde(), neu.distanzen(), neu.klasse(), neu.mannschaft(),
                neu.ebene(), neu.gebiet(), neu.ringe(), neu.inhaber(), neu.inhaberVerein(), neu.ort(), neu.datum(), null);
        Map<Long, Long> abgeloest = Rekordbestand.abloesungen(List.of(LR_HERREN, gespeichert));
        assertEquals(2L, abgeloest.get(1L));
    }

    /** Mehrere brechen denselben Rekord: nur das beste Ergebnis wird vorgeschlagen, gleiche Ringe alle. */
    @Test
    void nurDasBesteWirdVorgeschlagen() {
        List<Kandidat> k = new ArrayList<>(List.of(kandidat("Anton", RH, 578), kandidat("Bert", RH, 582),
                kandidat("Carl", RJ, 582)));
        List<Vorschlag> v = Rekorduebernahme.vorschlaege(k, TAG, null);
        assertFalse(v.get(0).vorgeschlagen());
        assertEquals("Im selben Turnier übertroffen von Bert (582).", v.get(0).hinweis());
        assertTrue(v.get(1).vorgeschlagen());
        assertNull(v.get(1).hinweis());
        assertTrue(v.get(2).vorgeschlagen());
    }
}
