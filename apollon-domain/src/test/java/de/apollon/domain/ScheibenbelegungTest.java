package de.apollon.domain;

import de.apollon.domain.planung.Scheibenbelegung;
import de.apollon.domain.planung.Scheibenbelegung.Belag;
import de.apollon.domain.planung.Scheibenbelegung.Belegt;
import de.apollon.domain.planung.Scheibenbelegung.Haelfte;
import de.apollon.domain.planung.Scheibenplan;
import de.apollon.domain.planung.Scheibenplan.Schuetze;
import de.apollon.domain.planung.Startplatz;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.domain.planung.Wettkampfvorgabe.Platzbedarf;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Auflagen je Scheibenhälfte (07 K1, 04 Nr. 56 und 59, SpO 6.4.1.2, WA Book 3 11.1.2). */
class ScheibenbelegungTest {

    private static final Belag VIERZIG = new Belag(18, Auflage.CM40);
    private static final Belag SPOT = new Belag(18, Auflage.DREIFACH_VERTIKAL);
    private static final Belag SECHZIG = new Belag(18, Auflage.CM60);

    private static Belegt b(char p, Belag belag) {
        return new Belegt(p, belag);
    }

    @Test
    void linksAundCRechtsBundD() {
        assertEquals(Haelfte.LINKS, Haelfte.von('A'));
        assertEquals(Haelfte.LINKS, Haelfte.von('C'));
        assertEquals(Haelfte.RECHTS, Haelfte.von('B'));
        assertEquals(Haelfte.RECHTS, Haelfte.von('D'));
        assertEquals(List.of('A', 'C'), Haelfte.LINKS.positionen(4));
        assertEquals(List.of('B'), Haelfte.RECHTS.positionen(2));
    }

    @Test
    void platzbedarfNachSpo() {
        assertEquals(Platzbedarf.GANZE_SCHEIBE, Auflage.CM122.platzbedarf());
        assertEquals(Platzbedarf.GANZE_SCHEIBE, Auflage.CM80.platzbedarf());
        assertEquals(Platzbedarf.HAELFTE_GETEILT, Auflage.CM60.platzbedarf());
        assertEquals(Platzbedarf.HAELFTE_EINZELN, Auflage.CM40.platzbedarf());
        assertEquals(Platzbedarf.HAELFTE_EINZELN, Auflage.CM60_SPOT.platzbedarf());
        assertEquals(Platzbedarf.HAELFTE_EINZELN, Auflage.CM80_6RING.platzbedarf());
    }

    @Test
    void vierzigerLinksSpotsRechtsIstGueltig() {
        assertEquals(Optional.empty(),
                Scheibenbelegung.pruefe(3, List.of(b('A', VIERZIG), b('C', VIERZIG), b('B', SPOT), b('D', SPOT)), "m"));
    }

    @Test
    void sechzigerLinksVierzigerRechtsIstGueltig() {
        var belegt = List.of(b('A', SECHZIG), b('C', SECHZIG), b('B', VIERZIG), b('D', VIERZIG));
        assertTrue(Scheibenbelegung.passt(belegt));
        var bilder = Scheibenbelegung.bilder(belegt);
        assertEquals(2, (bilder).size());
        assertEquals(Haelfte.LINKS, bilder.get(0).haelfte());
        assertEquals(Auflage.CM60, bilder.get(0).auflage());
        assertEquals(1, bilder.get(0).anzahl());
        assertEquals(List.of('B', 'D'), bilder.get(1).positionen());
        assertEquals(2, bilder.get(1).anzahl());
    }

    @Test
    void unterschiedlicheAuflagenInEinerHaelfteSindUngueltig() {
        assertEquals(Optional.of("Auf der linken Hälfte von Scheibe 4 schießt A auf die 40er, C auf den Spot. "
                        + "A und C brauchen dieselbe Auflage."),
                Scheibenbelegung.pruefe(4, List.of(b('A', VIERZIG), b('C', SPOT)), "m"));
    }

    @Test
    void ganzeScheibeVertraegtKeineAndereAuflage() {
        var belegt = List.of(b('A', new Belag(70, Auflage.CM122)), b('B', new Belag(70, Auflage.CM40)));
        assertTrue(Scheibenbelegung.pruefe(7, belegt, "m").orElseThrow().startsWith("Auf Scheibe 7 hängt die 122-cm-Auflage für alle Schützen. B schießt auf die 40er"));
        var gleich = List.of(b('A', new Belag(70, Auflage.CM122)), b('B', new Belag(70, Auflage.CM122)));
        assertEquals(1, Scheibenbelegung.bilder(gleich).size());
        assertNull(Scheibenbelegung.bilder(gleich).get(0).haelfte());
    }

    @Test
    void unterschiedlicheEntfernungIstUngueltig() {
        assertEquals(Optional.of("Auf Scheibe 2 schießt A auf 18 m und B auf 25 m. Eine Scheibe hat nur eine Entfernung."),
                Scheibenbelegung.pruefe(2, List.of(b('A', VIERZIG), b('B', new Belag(25, Auflage.CM40))), "m"));
    }

    @Test
    void leereHaelfteIstKeinFehler() {
        assertTrue(Scheibenbelegung.passt(List.of(b('B', SPOT))));
    }

    @Test
    void sechsVierzigerUndZweiSpotsBrauchenZweiScheiben() {
        List<Schuetze> s = new ArrayList<>();
        for (int i = 0; i < 6; i++) s.add(new Schuetze("v" + i, "Verein " + i, "18m|CM40", VIERZIG));
        for (int i = 0; i < 2; i++) s.add(new Schuetze("s" + i, "Verein S" + i, "18m|DREIFACH_VERTIKAL", SPOT));
        for (var v : Scheibenplan.Verteilung.values()) {
            var plan = Scheibenplan.erstelle(s, 4, 1, v, new Random(3));
            assertEquals(2, plan.letzteScheibe(), v.name());
            assertEquals(8, (new HashSet<>(plan.plaetze().values())).size());
            pruefeAlleScheiben(s, plan.plaetze());
        }
    }

    @Test
    void ohneBelagBleibtJedeEinheitAufEigenerScheibe() {
        List<Schuetze> s = new ArrayList<>();
        for (int i = 0; i < 6; i++) s.add(new Schuetze("v" + i, "V", "18m|CM40"));
        for (int i = 0; i < 2; i++) s.add(new Schuetze("s" + i, "V", "18m|DREIFACH_VERTIKAL"));
        assertEquals(3, Scheibenplan.erstelle(s, 4, 1, Scheibenplan.Verteilung.MELDEREIHENFOLGE, new Random(1))
                .letzteScheibe());
    }

    @Test
    void ganzeScheibeUndAndereEntfernungTeilenNicht() {
        List<Schuetze> s = new ArrayList<>();
        s.add(new Schuetze("a", "V", "70m|CM122", new Belag(70, Auflage.CM122)));
        s.add(new Schuetze("b", "V", "70m|CM122", new Belag(70, Auflage.CM122)));
        s.add(new Schuetze("c", "V", "18m|CM40", VIERZIG));
        s.add(new Schuetze("d", "V", "25m|CM40", new Belag(25, Auflage.CM40)));
        var plan = Scheibenplan.erstelle(s, 4, 1, Scheibenplan.Verteilung.MELDEREIHENFOLGE, new Random(1));
        assertEquals(3, plan.letzteScheibe());
        assertEquals(new Startplatz(1, 'A'), plan.plaetze().get("a"));
        assertEquals(new Startplatz(1, 'B'), plan.plaetze().get("b"));
        pruefeAlleScheiben(s, plan.plaetze());
    }

    @Test
    void zweiJeScheibeALinksBRechts() {
        List<Schuetze> s = List.of(new Schuetze("v", "V", "18m|CM40", VIERZIG),
                new Schuetze("s", "V", "18m|DREIFACH_VERTIKAL", SPOT));
        var plan = Scheibenplan.erstelle(s, 2, 1, Scheibenplan.Verteilung.MELDEREIHENFOLGE, new Random(1));
        assertEquals(new Startplatz(1, 'A'), plan.plaetze().get("v"));
        assertEquals(new Startplatz(1, 'B'), plan.plaetze().get("s"));
    }

    @Test
    void nachmeldungFindetFreieHaelfte() {
        var vorhanden = List.of(
                new Scheibenplan.Belegung(new Startplatz(1, 'A'), "18m|CM40", VIERZIG),
                new Scheibenplan.Belegung(new Startplatz(1, 'B'), "18m|CM40", VIERZIG),
                new Scheibenplan.Belegung(new Startplatz(1, 'C'), "18m|CM40", VIERZIG),
                new Scheibenplan.Belegung(new Startplatz(2, 'A'), "18m|CM40", VIERZIG));
        var neu = Scheibenplan.ergaenze(List.of(new Schuetze("s", "V", "18m|DREIFACH_VERTIKAL", SPOT),
                new Schuetze("t", "V", "18m|DREIFACH_VERTIKAL", SPOT)), vorhanden, 4);
        // Scheibe 1 rechts hat schon einen 40er (B), also Scheibe 2 rechts
        assertEquals(new Startplatz(2, 'B'), neu.get("s"));
        assertEquals(new Startplatz(2, 'D'), neu.get("t"));
    }

    private static void pruefeAlleScheiben(List<Schuetze> s, Map<String, Startplatz> plaetze) {
        Map<Integer, List<Belegt>> jeScheibe = s.stream().collect(Collectors.groupingBy(x -> plaetze.get(x.id()).scheibe(),
                Collectors.mapping(x -> new Belegt(plaetze.get(x.id()).position(), x.belag()), Collectors.toList())));
        Set<Integer> fehler = new HashSet<>();
        jeScheibe.forEach((nr, b) -> {
            if (!Scheibenbelegung.passt(b)) fehler.add(nr);
        });
        assertTrue(fehler.isEmpty(), "ungültige Scheiben " + fehler);
    }
}
