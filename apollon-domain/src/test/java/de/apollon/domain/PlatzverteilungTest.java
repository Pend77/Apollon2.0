package de.apollon.domain;

import de.apollon.domain.meldung.Platzverteilung;
import de.apollon.domain.meldung.Platzverteilung.Klasse;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plätze je Klasse aus Scheiben und Startgruppen (11 L1, 04 Nr. 61 bis 64). */
class PlatzverteilungTest {

    @Test
    void plaetzeGesamtAusScheibenStartgruppenUndSchuetzen() {
        assertEquals(160, Platzverteilung.summe(Platzverteilung.plaetzeJeStartgruppe(20, 2, 4)));
        assertEquals(120, Platzverteilung.summe(Platzverteilung.plaetzeJeStartgruppe(List.of(20, 10), 4)));
        assertThrows(IllegalArgumentException.class, () -> Platzverteilung.plaetzeJeStartgruppe(20, 2, 0));
        assertThrows(IllegalArgumentException.class, () -> Platzverteilung.plaetzeJeStartgruppe(-1, 1, 4));
    }

    @Test
    void klasseMitZehnProzentBekommtSechzehnVon160() {
        var klassen = List.of(new Klasse<>("Junioren", 10, null), new Klasse<>("Rest", 90, null));
        Map<String, Integer> p = Platzverteilung.vorschlag(klassen, Platzverteilung.plaetzeJeStartgruppe(20, 2, 4));
        assertEquals(16, p.get("Junioren"));
        assertEquals(144, p.get("Rest"));
    }

    @Test
    void fuenfzehnScheibenUndVierzigKlassenGebenGenauSechzig() {
        List<Klasse<Integer>> klassen = new ArrayList<>();
        for (int i = 0; i < 40; i++) klassen.add(new Klasse<>(i, 1 + i % 7, null));
        Map<Integer, Integer> p = Platzverteilung.vorschlag(klassen, Platzverteilung.plaetzeJeStartgruppe(15, 1, 4));
        assertEquals(60, p.values().stream().mapToInt(Integer::intValue).sum());
        assertTrue(p.values().stream().allMatch(v -> v >= 1));
    }

    @Test
    void festeStartgruppeBekommtNurPlaetzeAusIhrerStartgruppe() {
        // Die Klasse in Startgruppe 1 hätte nach Anteil 120 von 160, Startgruppe 1 hat aber nur 80
        var klassen = List.of(new Klasse<>("Fest", 75, 1), new Klasse<>("Frei", 25, null));
        Map<String, Integer> p = Platzverteilung.vorschlag(klassen, Platzverteilung.plaetzeJeStartgruppe(20, 2, 4));
        assertEquals(80, p.get("Fest"));
        assertEquals(80, p.get("Frei"));
        // Klein genug: nur ihr Anteil
        p = Platzverteilung.vorschlag(List.of(new Klasse<>("Fest", 10, 2), new Klasse<>("Frei", 90, null)),
                Platzverteilung.plaetzeJeStartgruppe(List.of(20, 10), 4));
        assertEquals(12, p.get("Fest"));
        assertEquals(108, p.get("Frei"));
    }

    @Test
    void ohneGewichteBleibtAllesBeiNull() {
        Map<String, Integer> p = Platzverteilung.vorschlag(List.of(new Klasse<>("A", 0, null), new Klasse<>("B", 0, null)),
                List.of(80));
        assertEquals(Map.of("A", 0, "B", 0), p);
    }

    @Test
    void standVolleKlasseUndMindestzahl() {
        var s = Platzverteilung.stand(160, Map.of("A", 100, "B", 52));
        assertEquals(152, s.verteilt());
        assertFalse(s.zuViel());
        assertTrue(Platzverteilung.stand(160, Map.of("A", 161)).zuViel());
        assertTrue(Platzverteilung.voll(16, 16));
        assertFalse(Platzverteilung.voll(16, 12));
        assertFalse(Platzverteilung.voll(null, 99));
        assertTrue(Platzverteilung.zuWenige(3, 2));
        assertFalse(Platzverteilung.zuWenige(3, 3));
        assertFalse(Platzverteilung.zuWenige(3, 0));
        assertFalse(Platzverteilung.zuWenige(null, 1));
    }
}
