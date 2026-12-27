package de.apollon.domain;

import de.apollon.domain.planung.Startgruppenverteilung;
import de.apollon.domain.planung.Startgruppenverteilung.Start;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Schützen ohne Startgruppe auf alle Startgruppen verteilen (14 M22 Fund P2). */
class StartgruppenverteilungTest {

    private static List<Start> klasse(String klasse, int anzahl) {
        List<Start> l = new ArrayList<>();
        for (int i = 0; i < anzahl; i++) l.add(new Start(klasse + i, klasse, klasse + i, "V" + i % 5));
        return l;
    }

    private static Map<Integer, Long> jeGruppe(Map<String, Integer> plan) {
        return plan.values().stream().collect(Collectors.groupingBy(g -> g, TreeMap::new, Collectors.counting()));
    }

    /** Der Fall aus dem Probelauf: 512 Schützen, 4 Startgruppen zu 128 Plätzen. Vorher standen alle in der ersten. */
    @Test
    void fuelltAlleGruppenGleichUndHoechstensBisZurPlatzzahl() {
        List<Start> alle = new ArrayList<>(klasse("RH", 300));
        alle.addAll(klasse("RD", 112));
        alle.addAll(klasse("CH", 100));
        assertEquals(Map.of(1, 128L, 2, 128L, 3, 128L, 4, 128L),
                jeGruppe(Startgruppenverteilung.verteile(alle, List.of(), 4, 128)));
    }

    @Test
    void kleineKlassenBleibenZusammen() {
        List<Start> alle = new ArrayList<>(klasse("A", 10));
        alle.addAll(klasse("B", 10));
        alle.addAll(klasse("C", 10));
        alle.addAll(klasse("D", 10));
        Map<String, Integer> plan = Startgruppenverteilung.verteile(alle, List.of(), 2, 40);
        for (String k : List.of("A", "B", "C", "D")) {
            assertEquals(1, plan.entrySet().stream().filter(e -> e.getKey().startsWith(k)).map(Map.Entry::getValue).distinct().count(), k);
        }
        assertEquals(Map.of(1, 20L, 2, 20L), jeGruppe(plan));
    }

    /** Eine zweite Datei: Wer schon da ist, bleibt und zählt mit. */
    @Test
    void rechnetVorhandeneMit() {
        List<Startgruppenverteilung.Belegt> da = new ArrayList<>();
        for (int i = 0; i < 20; i++) da.add(new Startgruppenverteilung.Belegt(1, "A", "alt" + i));
        assertEquals(Map.of(2, 20L), jeGruppe(Startgruppenverteilung.verteile(klasse("B", 20), da, 2, 20)));
    }

    /** Wer mit zwei Bögen startet, kann nicht zweimal gleichzeitig schießen. */
    @Test
    void zweiStartsEinerPersonInVerschiedenenGruppen() {
        List<Start> alle = new ArrayList<>(klasse("R", 3));
        alle.add(new Start("hansR", "R", "hans", "V"));
        alle.add(new Start("hansB", "B", "hans", "V"));
        alle.addAll(klasse("C", 3));
        Map<String, Integer> plan = Startgruppenverteilung.verteile(alle, List.of(), 2, 40);
        assertNotEquals(plan.get("hansR"), plan.get("hansB"));
        // auch wenn der erste Start schon vorher gemeldet war
        for (int g = 1; g <= 2; g++) {
            assertEquals(3 - g, Startgruppenverteilung.verteile(List.of(new Start("x", "B", "hans", "V")),
                    List.of(new Startgruppenverteilung.Belegt(g, "R", "hans")), 2, 40).get("x"));
        }
    }

    /** Mehr Schützen als Plätze: Niemand fällt weg, die Gruppen laufen gleichmäßig über. Station 3 warnt dann. */
    @Test
    void ueberzaehligeGleichmaessig() {
        Map<Integer, Long> g = jeGruppe(Startgruppenverteilung.verteile(klasse("A", 11), List.of(), 2, 4));
        assertEquals(11, g.values().stream().mapToLong(Long::longValue).sum());
        assertTrue(Math.abs(g.get(1) - g.get(2)) <= 1, g.toString());
    }

    @Test
    void eineGruppe() {
        assertEquals(Map.of(1, 7L), jeGruppe(Startgruppenverteilung.verteile(klasse("A", 7), List.of(), 1, 4)));
    }
}
