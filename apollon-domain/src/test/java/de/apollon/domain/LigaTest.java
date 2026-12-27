package de.apollon.domain;

import de.apollon.domain.liga.Aufstellung;
import de.apollon.domain.liga.Ligamatch;
import de.apollon.domain.liga.Ligamatch.Satz;
import de.apollon.domain.liga.Ligamatch.Stand;
import de.apollon.domain.liga.Ligamatch.Wertung;
import de.apollon.domain.liga.Ligaregel;
import de.apollon.domain.liga.Ligatabelle;
import de.apollon.domain.liga.Ligatabelle.Begegnung;
import de.apollon.domain.liga.Ligatabelle.Mannschaft;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 14 M21, docs/19_Liga.md. */
class LigaTest {

    private static final Satz A = new Satz(55, 50);
    private static final Satz B = new Satz(50, 55);
    private static final Satz GLEICH = new Satz(52, 52);

    private static Mannschaft m(long id) {
        return new Mannschaft(id, (int) id, 0, null, false);
    }

    private static Stand stand(Satz... s) {
        return Ligamatch.werte(Wertung.GESCHOSSEN, List.of(s));
    }

    @Test
    void jedeGegenJedeGenauEinmal() {
        List<Ligaregel.Paarung> p = Ligaregel.paarungen();
        assertEquals(28, p.size());
        Set<String> paare = new HashSet<>();
        for (int match = 1; match <= Ligaregel.MATCHES; match++) {
            int nr = match;
            Set<Integer> dabei = new HashSet<>();
            p.stream().filter(x -> x.match() == nr).forEach(x -> {
                assertTrue(dabei.add(x.setzplatzA()) && dabei.add(x.setzplatzB()), "keine Mannschaft zweimal in Match " + nr);
                paare.add(Math.min(x.setzplatzA(), x.setzplatzB()) + "-" + Math.max(x.setzplatzA(), x.setzplatzB()));
            });
            assertEquals(8, dabei.size());
        }
        assertEquals(28, paare.size());
        assertEquals(new Ligaregel.Paarung(1, 1, 5, 4), p.get(0));
        assertEquals(new Ligaregel.Paarung(7, 7, 7, 8), p.get(27));
    }

    @Test
    void matchEndetBeiSechsSatzpunkten() {
        assertFalse(stand(A, A).fertig());
        assertEquals(new Stand(3, 6, 0, true, 2, 0), stand(A, A, A));
        assertThrows(IllegalArgumentException.class, () -> stand(A, A, A, B));
        assertEquals(new Stand(5, 4, 6, true, 0, 2), stand(A, A, B, B, B));
    }

    /** DSB 2.2: 5:5 ist ein Unentschieden, jede Mannschaft bekommt einen Matchpunkt. Ein Stechen gibt es nicht. */
    @Test
    void unentschiedenNachFuenfSaetzen() {
        assertEquals(new Stand(5, 5, 5, true, 1, 1), stand(A, B, A, B, GLEICH));
        assertEquals(new Stand(4, 4, 4, false, 0, 0), stand(A, B, A, B));
    }

    /** DSB 10.1 und 10.2: Der Ringabzug kann den Satz drehen. */
    @Test
    void ringabzugZaehltImSatz() {
        assertEquals(2, stand(new Satz(58, 50, 10, 0)).satzpunkteB());
        assertThrows(IllegalArgumentException.class, () -> new Satz(58, 50, 5, 0));
        assertThrows(IllegalArgumentException.class, () -> new Satz(61, 50));
    }

    @Test
    void kampflos() {
        assertEquals(new Stand(0, 0, 6, true, 0, 2), Ligamatch.werte(Wertung.A_VERLIERT, List.of()));
        assertEquals(new Stand(0, 6, 0, true, 2, 0), Ligamatch.werte(Wertung.B_VERLIERT, List.of(A)));
        assertEquals(new Stand(0, 0, 0, true, 0, 0), Ligamatch.werte(Wertung.BEIDE_VERLIEREN, List.of()));
    }

    @Test
    void ringeAusPfeilen() {
        assertEquals(46, Ligamatch.ringe(List.of("X", "10", "9", "m", "8", "9")));
        assertThrows(IllegalArgumentException.class, () -> Ligamatch.ringe(List.of("10", "10")));
        assertThrows(IllegalArgumentException.class, () -> Ligamatch.ringe(List.of("10", "10", "5", "9", "9", "9")));
    }

    private static List<Integer> plaetze(List<Ligatabelle.Zeile> t) {
        return t.stream().map(Ligatabelle.Zeile::platz).toList();
    }

    private static List<Long> ids(List<Ligatabelle.Zeile> t) {
        return t.stream().map(Ligatabelle.Zeile::id).toList();
    }

    @Test
    void tabelleNachMatchpunktenDannDifferenz() {
        // 3 gewinnt 6:0, 2 gewinnt 6:4, 1 und 4 verlieren
        List<Ligatabelle.Zeile> t = Ligatabelle.berechne(List.of(m(1), m(2), m(3), m(4)),
                List.of(new Begegnung(1, 3, stand(B, B, B)), new Begegnung(2, 4, stand(A, A, B, B, A))));
        assertEquals(List.of(3L, 2L, 4L, 1L), ids(t));
        assertEquals(List.of(1, 2, 3, 4), plaetze(t));
        assertEquals(2, t.get(1).differenz());
    }

    /** DSB 2.3 c: gleiche Matchpunkte und gleiche Differenz, der direkte Vergleich entscheidet. */
    @Test
    void direkterVergleich() {
        // 1 und 2 haben je 2 Matchpunkte und Differenz 0, 2 hat das Match gegen 1 gewonnen
        List<Begegnung> b = List.of(new Begegnung(1, 2, stand(B, B, B)), new Begegnung(1, 3, stand(A, A, A)), new Begegnung(2, 3, stand(B, B, B)));
        List<Mannschaft> alle = List.of(m(1), m(2), m(3), m(4));
        List<Ligatabelle.Zeile> t = Ligatabelle.berechne(alle, b);
        // Drei im Kreis mit je 6:0, der Vergleich trennt sie nicht
        assertEquals(List.of(1, 1, 1, 4), plaetze(t));
        assertTrue(t.get(0).gleich());

        List<Begegnung> zwei = List.of(new Begegnung(1, 2, stand(B, B, A, A, B)), new Begegnung(1, 3, stand(A, A, B, B, A)),
                new Begegnung(2, 4, stand(B, B, A, A, B)));
        List<Ligatabelle.Zeile> z = Ligatabelle.berechne(alle, zwei);
        assertEquals(List.of(4L, 2L, 1L, 3L), ids(z));
        assertEquals(List.of(1, 2, 3, 4), plaetze(z));
        assertFalse(z.get(1).gleich());
    }

    /** DSB 2.3 d: Das Stechen am letzten Wettkampftag trennt, was danach noch gleich ist. */
    @Test
    void stechenEntscheidetZuletzt() {
        List<Begegnung> b = List.of(new Begegnung(1, 2, stand(A, B, A, B, GLEICH)));
        assertEquals(List.of(1, 1), plaetze(Ligatabelle.berechne(List.of(m(1), m(2)), b)));
        List<Ligatabelle.Zeile> t = Ligatabelle.berechne(List.of(new Mannschaft(1, 1, 0, 2, false), new Mannschaft(2, 2, 0, 1, false)), b);
        assertEquals(List.of(2L, 1L), ids(t));
        assertEquals(List.of(1, 2), plaetze(t));
    }

    /** RSB 3.9: Alle Ergebnisse mit einer ausgetretenen Mannschaft zählen nicht mehr. */
    @Test
    void gestricheneStehenAmEndeUndIhreGegnerVerlierenDiePunkte() {
        List<Begegnung> b = List.of(new Begegnung(1, 2, stand(A, A, A)), new Begegnung(3, 1, stand(A, A, B, B, A)));
        List<Ligatabelle.Zeile> t = Ligatabelle.berechne(List.of(m(1), new Mannschaft(2, 2, 0, null, true), m(3)), b);
        assertEquals(List.of(3L, 1L, 2L), ids(t));
        assertEquals(0, t.get(1).matchpunkte());
        assertTrue(t.get(2).gestrichen() && t.get(2).platz() == null);
        assertEquals(List.of(3L, 1L), Ligatabelle.setzliste(List.of(m(1), new Mannschaft(2, 2, 0, null, true), m(3)), b));
    }

    /** DSB 10.6: abgezogene Satzpunkte senken die Differenz. */
    @Test
    void satzpunktabzug() {
        List<Begegnung> b = List.of(new Begegnung(1, 3, stand(A, A, A)), new Begegnung(2, 4, stand(A, A, A)));
        List<Ligatabelle.Zeile> t = Ligatabelle.berechne(List.of(new Mannschaft(1, 1, 1, null, false), m(2), m(3), m(4)), b);
        assertEquals(List.of(2L, 1L), ids(t).subList(0, 2));
        assertEquals(5, t.get(1).differenz());
    }

    /** DSB 1.3 und 1.4: am ersten Tag der Setzplatz der Saison, danach die Tabelle. */
    @Test
    void setzliste() {
        assertEquals(List.of(1L, 2L, 3L), Ligatabelle.setzliste(List.of(m(3), m(1), m(2)), List.of()));
        assertEquals(List.of(3L, 2L, 1L), Ligatabelle.setzliste(List.of(m(3), m(1), m(2)), List.of(new Begegnung(1, 3, stand(B, B, B)))));
    }

    @Test
    void aufstellung() {
        var a = new Aufstellung.Schuetze(1, "Anna", true, false);
        var b = new Aufstellung.Schuetze(2, "Bernd", true, false);
        var c = new Aufstellung.Schuetze(3, "Carl", false, false);
        assertEquals(List.of(), Aufstellung.pruefe(List.of(a, c, new Aufstellung.Schuetze(4, "Dora", false, false)), Set.of(5L, 6L, 7L)));
        assertEquals(1, Aufstellung.pruefe(List.of(a, b, c), Set.of()).size(), "zwei Schützen mit A");
        assertTrue(Aufstellung.pruefe(List.of(a, c), Set.of()).get(0).contains("3 Schützen"));
        assertTrue(Aufstellung.pruefe(List.of(a, c, new Aufstellung.Schuetze(4, "Dora", false, true)), Set.of(5L, 6L, 7L, 8L)).size() == 2);
    }

    @Test
    void meldeliste() {
        assertEquals(List.of(), Aufstellung.pruefeMeldung(2026, 8, LocalDate.of(2026, 9, 30), null));
        assertEquals(3, Aufstellung.pruefeMeldung(2026, 9, LocalDate.of(2026, 10, 1), "SV Nord").size());
    }
}
