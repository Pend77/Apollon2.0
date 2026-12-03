package de.apollon.domain;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Wertungsschema;
import de.apollon.domain.wertung.Gleichstandsfall;
import de.apollon.domain.wertung.Gleichstandspruefung;
import de.apollon.domain.wertung.Platzierung;
import de.apollon.domain.wertung.Rangliste;
import de.apollon.domain.wertung.Wertungseintrag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RanglisteTest {

    private static final Wertungsschema H = Wertungsschema.HALLE;

    private static Wertungseintrag e(String id, int r, int z1, int z2) {
        return Wertungseintrag.von(id, new Ergebnis(r, z1, z2));
    }

    @Test
    void sortiertNachRingenDannZaehlern() {
        List<Platzierung> p = Rangliste.berechne(H, List.of(e("a", 550, 20, 15), e("b", 560, 10, 10),
                e("c", 550, 22, 1), Wertungseintrag.von("d", null)));
        assertEquals(List.of("b", "c", "a", "d"), p.stream().map(x -> x.eintrag().id()).toList());
        assertEquals(List.of(1, 2, 3), p.stream().limit(3).map(Platzierung::platz).toList());
        assertEquals(null, p.get(3).platz());
    }

    @Test
    void voelligGleicheTeilenDenPlatz() {
        List<Platzierung> p = Rangliste.berechne(H, List.of(e("a", 500, 5, 5), e("b", 500, 5, 5), e("c", 400, 1, 1)));
        assertEquals(1, p.get(0).platz());
        assertEquals(1, p.get(1).platz());
        assertTrue(p.get(0).gleichstand());
        assertEquals(3, p.get(2).platz());
    }

    @Test
    void stechenSchlaegtZehner() {
        List<Platzierung> p = Rangliste.berechne(H, List.of(e("a", 500, 9, 0), e("b", 500, 2, 0).mitStechen(2),
                e("a2", 500, 1, 0)));
        assertEquals("b", p.get(0).eintrag().id());
        assertEquals("S", p.get(0).kennzeichen());
    }

    @Test
    void stechenAnDerFinalgrenzeWirdErkannt() {
        List<Wertungseintrag> k = List.of(e("1", 580, 0, 0), e("2", 570, 0, 0), e("3", 560, 9, 0),
                e("4", 560, 1, 0), e("5", 500, 0, 0));
        List<Gleichstandsfall> f = Gleichstandspruefung.stechen(k, 3);
        assertEquals(1, f.size());
        assertEquals(2, f.get(0).beteiligte().size());
        assertFalse(f.get(0).erledigt());
        assertTrue(Gleichstandspruefung.stechen(k, 2).isEmpty());
        assertTrue(Gleichstandspruefung.stechen(k, 0).isEmpty());
    }

    /** Setzt die Antwort "Wer kommt weiter?" als Stechwerte in die Einträge. */
    private static List<Wertungseintrag> gestochen(List<Wertungseintrag> k, Gleichstandsfall f, java.util.Set<String> weiter) {
        Map<String, Integer> w = Gleichstandspruefung.stechenWerte(
                f.beteiligte().stream().map(Wertungseintrag::id).toList(), weiter);
        return k.stream().map(x -> w.containsKey(x.id()) ? x.mitStechen(w.get(x.id())) : x).toList();
    }

    private static List<Wertungseintrag> klasse(int vorne, int gleich, int ringe) {
        List<Wertungseintrag> k = new java.util.ArrayList<>();
        for (int i = 1; i <= vorne; i++) k.add(e("v" + i, 600 - i, 0, 0));
        // Unterschiedliche Zähler: das Stechen entscheidet trotzdem allein über das Weiterkommen
        for (int i = 1; i <= gleich; i++) k.add(e("g" + i, ringe, 20 - i, 0));
        k.add(e("hinten", 400, 0, 0));
        return k;
    }

    @Test
    void dreiGleicheAufPlatzAchtBisZehnStechenUmEinenPlatz() {
        // SpO 6.4.3.1.1: Das Stechen entscheidet nur, wer weiterkommt
        List<Wertungseintrag> k = klasse(7, 3, 550);
        Gleichstandsfall f = Gleichstandspruefung.stechen(k, 8).get(0);
        assertEquals(1, f.plaetze());
        assertEquals(3, f.beteiligte().size());
        List<Wertungseintrag> neu = gestochen(k, f, java.util.Set.of("g3"));
        assertTrue(Gleichstandspruefung.stechen(neu, 8).get(0).erledigt());
        List<Platzierung> p = Rangliste.berechne(H, neu);
        assertEquals("g3", p.get(7).eintrag().id());
        // Die beiden Ausgeschiedenen bleiben untereinander nach Zählern geordnet
        assertEquals(List.of("g1", "g2"), List.of(p.get(8).eintrag().id(), p.get(9).eintrag().id()));
    }

    @Test
    void vierGleicheAufPlatzSiebenBisZehnStechenUmZweiPlaetze() {
        List<Wertungseintrag> k = klasse(6, 4, 550);
        Gleichstandsfall f = Gleichstandspruefung.stechen(k, 8).get(0);
        assertEquals(2, f.plaetze());
        // Nur einer weiter: noch nicht erledigt
        assertFalse(Gleichstandspruefung.stechen(gestochen(k, f, java.util.Set.of("g4")), 8).get(0).erledigt());
        List<Wertungseintrag> neu = gestochen(k, f, java.util.Set.of("g4", "g2"));
        assertTrue(Gleichstandspruefung.stechen(neu, 8).get(0).erledigt());
        List<Platzierung> p = Rangliste.berechne(H, neu);
        // Weitergekommen auf 7 und 8, untereinander nach Zählern: g2 vor g4
        assertEquals(List.of("g2", "g4", "g1", "g3"), p.subList(6, 10).stream().map(x -> x.eintrag().id()).toList());
    }

    @Test
    void losNurBeiVoelligGleichenWerten() {
        List<Wertungseintrag> k = List.of(e("63D", 550, 10, 5), e("70B", 550, 10, 5), e("73B", 550, 12, 5));
        List<Gleichstandsfall> f = Gleichstandspruefung.los(k, H);
        assertEquals(1, f.size());
        assertEquals(2, f.get(0).beteiligte().size()); // 73B braucht neu kein Los
    }

    @Test
    void reihenfolgeWirdZuSortierwerten() {
        Map<String, Integer> w = Gleichstandspruefung.reihenfolgeZuWerten(List.of("x", "y", "z"));
        assertEquals(3, w.get("x"));
        assertEquals(1, w.get("z"));
    }

    @Test
    void losWirdPerZufallEntschiedenUndIstDanachEindeutig() {
        List<Wertungseintrag> k = List.of(e("a", 550, 10, 5), e("b", 550, 10, 5), e("c", 550, 10, 5), e("d", 500, 1, 1));
        Map<String, Integer> los = Gleichstandspruefung.lose(Gleichstandspruefung.los(k, H), new Random(7));
        assertEquals(3, los.size());
        List<Wertungseintrag> neu = k.stream().map(x -> los.containsKey(x.id()) ? x.mitLos(los.get(x.id())) : x).toList();
        assertTrue(Gleichstandspruefung.los(neu, H).get(0).erledigt());
        List<Platzierung> p = Rangliste.berechne(H, neu);
        // Ergebnisliste: gleichwertig. Setzliste: eindeutig durch Los (SpO 6.4.3.1.1)
        assertEquals(List.of(1, 1, 1, 4), p.stream().map(Platzierung::platz).toList());
        assertEquals(List.of(1, 2, 3, 4), p.stream().map(Platzierung::setzposition).toList());
        assertEquals("L", p.get(0).kennzeichen());
        assertEquals("", p.get(3).kennzeichen());
    }

    @Test
    void imFreienEntscheidenErstDieX() {
        // a: mehr 10er, b: mehr X. SpO 6.5.3.1.1: zuerst Innen-10er (X)
        List<Platzierung> p = Rangliste.berechne(Wertungsschema.FREILUFT,
                List.of(e("a", 650, 30, 10), e("b", 650, 25, 12)));
        assertEquals("b", p.get(0).eintrag().id());
    }

    @Test
    void feldUnd3dNachSpo() {
        assertTrue(Wertungsschema.FELD.vergleiche(new Ergebnis(400, 20, 1), new Ergebnis(400, 19, 30)) > 0);
        assertTrue(Wertungsschema.DREI_D.vergleiche(new Ergebnis(400, 5, 1), new Ergebnis(400, 5, 2)) < 0);
    }
}
