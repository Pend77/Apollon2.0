package de.apollon.domain;

import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.mannschaft.Mannschaftswertung;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.planung.Scheibenbelegung.Belag;
import de.apollon.domain.planung.Scheibenplan;
import de.apollon.domain.planung.Scheibenplan.Schuetze;
import de.apollon.domain.planung.Scheibenplan.Verteilung;
import de.apollon.domain.planung.Schiessleitung;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.domain.model.Wertungsschema;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Reine Mannschaftsturniere (07 H2, 04_Offene_Fragen Nr. 69): eine Mannschaft je Scheibe, 3 bis 4 feste Schützen. */
class MannschaftsturnierTest {

    private static final Belag HALLE = new Belag(18, Auflage.CM40);
    private static final Belag SPOT = new Belag(18, Auflage.DREIFACH_VERTIKAL);

    private static List<Schuetze> mannschaft(String name, int groesse, Belag b) {
        List<Schuetze> l = new ArrayList<>();
        for (int i = 1; i <= groesse; i++) l.add(new Schuetze(name + i, "V" + name, String.valueOf(b), b, name));
        return l;
    }

    private static Map<String, Set<Integer>> scheibenJeMannschaft(List<Schuetze> alle, Scheibenplan.Plan p) {
        Map<String, Set<Integer>> m = new HashMap<>();
        alle.forEach(s -> m.computeIfAbsent(String.valueOf(s.mannschaft()), k -> new HashSet<>()).add(p.plaetze().get(s.id()).scheibe()));
        return m;
    }

    @Test
    void jedeMannschaftBekommtGenauEineScheibeFuerSich() {
        List<Schuetze> alle = new ArrayList<>();
        for (String n : List.of("A", "B", "C", "D")) alle.addAll(mannschaft(n, n.equals("B") ? 3 : 4, HALLE));
        // Eine Zweiergruppe ohne Mannschaft darf nicht zu einer Mannschaft gesetzt werden
        alle.add(new Schuetze("x1", "X", String.valueOf(HALLE), HALLE));
        alle.add(new Schuetze("x2", "Y", String.valueOf(HALLE), HALLE));
        for (Verteilung v : Verteilung.values()) {
            for (int samen = 0; samen < 20; samen++) {
                var p = Scheibenplan.erstelle(alle, 4, 1, v, new Random(samen));
                var je = scheibenJeMannschaft(alle, p);
                Set<Integer> verschiedene = new HashSet<>();
                je.values().forEach(s -> {
                    assertEquals(1, s.size());
                    verschiedene.addAll(s);
                });
                assertEquals(5, verschiedene.size());
                assertEquals(5, p.letzteScheibe());
            }
        }
    }

    @Test
    void auslosenVertauschtDieScheibenDerMannschaften() {
        List<Schuetze> alle = new ArrayList<>();
        for (String n : List.of("A", "B", "C", "D", "E", "F")) alle.addAll(mannschaft(n, 3, HALLE));
        Set<Integer> scheibenVonA = new HashSet<>();
        for (int i = 0; i < 30; i++) {
            scheibenVonA.add(Scheibenplan.erstelle(alle, 4, 1, Verteilung.AUSLOSEN_VEREINE_TRENNEN, new Random(i)).plaetze().get("A1").scheibe());
        }
        assertEquals(6, scheibenVonA.size());
        assertEquals(1, Scheibenplan.erstelle(alle, 4, 1, Verteilung.MELDEREIHENFOLGE, new Random(1)).plaetze().get("A1").scheibe());
    }

    /** Zwei mit 40er und zwei mit Spot: jede Auflage auf ihrer Hälfte (04 Nr. 56), die Mannschaft bleibt zusammen. */
    @Test
    void verschiedeneAuflagenTeilenSichDieScheibeDerMannschaft() {
        List<Schuetze> alle = new ArrayList<>(mannschaft("A", 3, HALLE));
        for (int i = 0; i < 2; i++) alle.add(new Schuetze("B4" + i, "VB", "40", HALLE, "B"));
        for (int i = 0; i < 2; i++) alle.add(new Schuetze("Bs" + i, "VB", "S", SPOT, "B"));
        alle.addAll(mannschaft("C", 3, SPOT));
        var p = Scheibenplan.erstelle(alle, 4, 1, Verteilung.AUSLOSEN_VEREINE_TRENNEN, new Random(3));
        assertEquals(1, scheibenJeMannschaft(alle, p).get("B").size());
        assertEquals(3, p.letzteScheibe());
    }

    /** 09 K6: Die größte Entfernung liegt auf der Seite der Schießleitung, auch bei Mannschaften. */
    @Test
    void schiessleitungSortiertMannschaftenNachEntfernung() {
        List<Schuetze> alle = new ArrayList<>(mannschaft("A", 4, new Belag(10, Auflage.CM60)));
        alle.addAll(mannschaft("B", 4, HALLE));
        var p = Scheibenplan.erstelle(alle, 4, 1, Verteilung.MELDEREIHENFOLGE, new Random(1), Schiessleitung.LINKS);
        assertEquals(1, p.plaetze().get("B1").scheibe());
        assertEquals(2, p.plaetze().get("A1").scheibe());
    }

    @Test
    void nachmeldungKommtAufDieScheibeDerEigenenMannschaft() {
        List<Schuetze> alle = new ArrayList<>(mannschaft("A", 3, HALLE));
        alle.addAll(mannschaft("B", 3, HALLE));
        var p = Scheibenplan.erstelle(alle, 4, 1, Verteilung.MELDEREIHENFOLGE, new Random(1));
        var vorhanden = alle.stream().map(s -> new Scheibenplan.Belegung(p.plaetze().get(s.id()), s.einheit(), s.belag(), s.mannschaft())).toList();
        var neu = Scheibenplan.ergaenze(List.of(new Schuetze("B4", "VB", String.valueOf(HALLE), HALLE, "B"),
                new Schuetze("ohne", "Z", String.valueOf(HALLE), HALLE)), vorhanden, 4);
        assertEquals(2, neu.get("B4").scheibe());
        assertEquals(3, neu.get("ohne").scheibe());
    }

    @Test
    void dreiBisVierSchuetzen() {
        assertEquals(3, Mannschaftsregel.APOLLON.fuerMannschaftsturnier().minSchuetzen());
        assertEquals(4, Mannschaftsregel.APOLLON.fuerMannschaftsturnier().maxSchuetzen());
        assertEquals(Mannschaftsregel.SPO, Mannschaftsregel.SPO.fuerMannschaftsturnier());
    }

    @Test
    void zwischenstandZaehltDieBestenDrei() {
        var regel = Mannschaftsregel.APOLLON.fuerMannschaftsturnier();
        var schema = Wertungsschema.HALLE;
        assertNull(Mannschaftswertung.zwischenstand(List.of(new Mannschaftswertung.Mitglied("a", null)), regel, schema));
        assertEquals(270, Mannschaftswertung.zwischenstand(List.of(m("a", 80), m("b", 100), m("c", 90), m("d", 70)), regel, schema).ringe());
        assertEquals(170, Mannschaftswertung.zwischenstand(List.of(m("a", 80), m("b", null), m("c", 90)), regel, schema).ringe());
    }

    private static Mannschaftswertung.Mitglied m(String id, Integer ringe) {
        return new Mannschaftswertung.Mitglied(id, ringe == null ? null : new Ergebnis(ringe, 0, 0));
    }
}
