package de.apollon.domain;

import de.apollon.domain.planung.Schiessleitung;
import de.apollon.domain.planung.Scheibenbelegung.Belag;
import de.apollon.domain.planung.Scheibenplan;
import de.apollon.domain.planung.Scheibenplan.Schuetze;
import de.apollon.domain.planung.Startplatz;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.domain.regelwerk.Regelwerk;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Entfernungen im Freien zur Schießleitung hin sortiert (09 K6, SpO 6.5.2.5, Anforderung des Anwenders). */
class SchiessleitungTest {

    /** Klassen in der Reihenfolge der Klassennummern, die Entfernungen gemischt. */
    private static List<Schuetze> gemischt() {
        List<Schuetze> s = new ArrayList<>();
        hinzu(s, "Schueler 30", 6, new Belag(30, Auflage.CM80));
        hinzu(s, "Herren 70", 9, new Belag(70, Auflage.CM122));
        hinzu(s, "Compound 50", 5, new Belag(50, Auflage.CM80_6RING));
        hinzu(s, "Master 60", 7, new Belag(60, Auflage.CM122));
        hinzu(s, "Damen 70", 3, new Belag(70, Auflage.CM122));
        hinzu(s, "Jugend 60", 4, new Belag(60, Auflage.CM122));
        return s;
    }

    private static void hinzu(List<Schuetze> s, String einheit, int anzahl, Belag belag) {
        for (int i = 0; i < anzahl; i++) s.add(new Schuetze(einheit + "-" + i, "Verein " + (i % 3), einheit, belag));
    }

    /** Entfernung je Scheibe aus dem Plan. */
    private static TreeMap<Integer, Integer> entfernungen(List<Schuetze> schuetzen, Scheibenplan.Plan plan) {
        TreeMap<Integer, Integer> out = new TreeMap<>();
        for (Schuetze s : schuetzen) {
            Startplatz p = plan.plaetze().get(s.id());
            Integer alt = out.put(p.scheibe(), s.belag().entfernung());
            assertTrue(alt == null || alt == s.belag().entfernung(), "eine Entfernung je Scheibe");
        }
        return out;
    }

    private static Scheibenplan.Plan plan(List<Schuetze> s, Schiessleitung leitung) {
        return Scheibenplan.erstelle(s, 4, 1, Scheibenplan.Verteilung.AUSLOSEN_VEREINE_TRENNEN, new Random(7), leitung);
    }

    @Test
    void linksLiegtDieGroessteEntfernungBeiScheibeEins() {
        List<Schuetze> s = gemischt();
        var e = entfernungen(s, plan(s, Schiessleitung.LINKS));
        assertEquals(70, e.firstEntry().getValue());
        Integer vorige = null;
        for (int m : e.values()) {
            if (vorige != null) assertTrue(m <= vorige, "Entfernungen steigen nie wieder an: " + e);
            vorige = m;
        }
        assertTrue(Schiessleitung.LINKS.pruefe(e, "m").isEmpty());
    }

    @Test
    void rechtsLiegtDieGroessteEntfernungBeiDerLetztenScheibe() {
        List<Schuetze> s = gemischt();
        var e = entfernungen(s, plan(s, Schiessleitung.RECHTS));
        assertEquals(30, e.firstEntry().getValue());
        assertEquals(70, e.lastEntry().getValue());
        Integer vorige = null;
        for (int m : e.values()) {
            if (vorige != null) assertTrue(m >= vorige, "Entfernungen steigen: " + e);
            vorige = m;
        }
        assertTrue(Schiessleitung.RECHTS.pruefe(e, "m").isEmpty());
    }

    @Test
    void ohneSchiessleitungBleibtDieKlassenfolge() {
        List<Schuetze> s = gemischt();
        var e = entfernungen(s, plan(s, Schiessleitung.KEINE));
        assertEquals(30, e.firstEntry().getValue());
        assertTrue(Schiessleitung.LINKS.pruefe(e, "m").isPresent());
        assertEquals(e, entfernungen(s, plan(s, null)));
    }

    @Test
    void gleicheEntfernungZweiAuflagenBrauchtNichtMehrScheiben() {
        // 6 × 40er und 2 × Spot auf 18 m wie in K1: 2 Scheiben, mit und ohne Sortierung
        List<Schuetze> s = new ArrayList<>();
        hinzu(s, "Recurve", 6, new Belag(18, Auflage.CM40));
        hinzu(s, "Compound", 2, new Belag(18, Auflage.DREIFACH_VERTIKAL));
        assertEquals(2, plan(s, Schiessleitung.KEINE).letzteScheibe());
        assertEquals(2, plan(s, Schiessleitung.LINKS).letzteScheibe());
        assertEquals(2, plan(s, Schiessleitung.RECHTS).letzteScheibe());
    }

    @Test
    void zweiStartgruppenWerdenJeFuerSichSortiert() {
        // W3 ruft den Plan je Startgruppe auf, jede beginnt wieder bei Scheibe 1
        List<Schuetze> erste = new ArrayList<>();
        hinzu(erste, "Schueler 30", 4, new Belag(30, Auflage.CM80));
        hinzu(erste, "Herren 70", 4, new Belag(70, Auflage.CM122));
        List<Schuetze> zweite = new ArrayList<>();
        hinzu(zweite, "Compound 50", 4, new Belag(50, Auflage.CM80_6RING));
        hinzu(zweite, "Master 60", 4, new Belag(60, Auflage.CM122));
        var e1 = entfernungen(erste, plan(erste, Schiessleitung.LINKS));
        var e2 = entfernungen(zweite, plan(zweite, Schiessleitung.LINKS));
        assertEquals(Map.of(1, 70, 2, 30), e1);
        assertEquals(Map.of(1, 60, 2, 50), e2);
    }

    @Test
    void pruefeNenntDieStelleOhneFehler() {
        var e = new TreeMap<>(Map.of(1, 70, 2, 60, 3, 30, 4, 70));
        var w = Schiessleitung.LINKS.pruefe(e, "m");
        assertEquals("Scheibe 4 mit 70 m liegt neben Scheibe 3 mit 30 m. Die größte Entfernung soll bei Scheibe 1 "
                + "liegen, dort steht die Schießleitung.", w.orElseThrow());
        assertTrue(Schiessleitung.KEINE.pruefe(e, "m").isEmpty());
        assertTrue(Schiessleitung.RECHTS.pruefe(Map.of(2, 30, 5, 30, 7, 70), "m").isEmpty());
    }

    @Test
    void neueNummernHaltenDieScheibenZusammen() {
        // Nachmeldung mit 70 m hinten angehängt: Scheibe 4 wird Scheibe 1, die anderen rücken nach
        var e = Map.of(1, 70, 2, 60, 3, 30, 4, 70);
        assertEquals(Map.of(4, 2, 2, 3, 3, 4), Schiessleitung.LINKS.neueNummern(e));
        assertEquals(Map.of(3, 1, 1, 3), Schiessleitung.RECHTS.neueNummern(e));
        assertTrue(Schiessleitung.LINKS.neueNummern(Map.of(1, 70, 2, 30)).isEmpty());
        // Lücken in den Nummern bleiben
        assertEquals(Map.of(5, 2, 2, 5), Schiessleitung.LINKS.neueNummern(Map.of(2, 30, 5, 70)));
    }

    @Test
    void w1FragtNurBeiEinerScheibenreihe() {
        var frei = Regelwerk.DSB.definition().runde("FREILUFT");
        var halle = Regelwerk.DSB.definition().runde("HALLE");
        var feld = Regelwerk.DSB.definition().runde("FELD");
        assertEquals(List.of(Schiessleitung.LINKS, Schiessleitung.RECHTS), Schiessleitung.wahl(frei));
        assertEquals(List.of(Schiessleitung.LINKS, Schiessleitung.RECHTS, Schiessleitung.KEINE), Schiessleitung.wahl(halle));
        assertTrue(Schiessleitung.wahl(feld).isEmpty());
        // Vorschlag links, auch in der Halle (04 Nr. 60)
        assertEquals(Schiessleitung.LINKS, Schiessleitung.vorschlag(halle));
        assertNull(Schiessleitung.vorschlag(feld));
        assertEquals(Schiessleitung.LINKS, Schiessleitung.fuer(frei, Schiessleitung.KEINE));
        assertEquals(Schiessleitung.KEINE, Schiessleitung.fuer(halle, Schiessleitung.KEINE));
        assertNull(Schiessleitung.fuer(feld, Schiessleitung.RECHTS));
        assertFalse(Schiessleitung.KEINE.sortiert());
    }
}
