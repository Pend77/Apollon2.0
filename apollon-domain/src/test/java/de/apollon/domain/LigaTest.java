package de.apollon.domain;

import de.apollon.domain.liga.Aufstellung;
import de.apollon.domain.liga.Aufstellung.Einsatz;
import de.apollon.domain.liga.Ausschreibung;
import de.apollon.domain.liga.Ligamatch;
import de.apollon.domain.liga.Ligamatch.Satz;
import de.apollon.domain.liga.Ligamatch.Stand;
import de.apollon.domain.liga.Ligamatch.Wertung;
import de.apollon.domain.liga.Ligaregel;
import de.apollon.domain.liga.Ligatabelle;
import de.apollon.domain.liga.Ligatabelle.Begegnung;
import de.apollon.domain.liga.Ligatabelle.Mannschaft;
import de.apollon.domain.liga.Startnummern;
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
        assertEquals(46, Ligamatch.ringe("RECURVE", List.of("X", "10", "9", "m", "8", "9")));
        assertThrows(IllegalArgumentException.class, () -> Ligamatch.ringe("RECURVE", List.of("10", "10")));
        assertThrows(IllegalArgumentException.class, () -> Ligamatch.ringe("RECURVE", List.of("10", "10", "5", "9", "9", "9")));
    }

    private static List<Integer> plaetze(List<Ligatabelle.Zeile> t) {
        return t.stream().map(Ligatabelle.Zeile::platz).toList();
    }

    private static List<Long> ids(List<Ligatabelle.Zeile> t) {
        return t.stream().map(Ligatabelle.Zeile::id).toList();
    }

    private static List<Ligatabelle.Zeile> tabelle(List<Mannschaft> m, List<Begegnung> b) {
        return Ligatabelle.berechne(m, b, Ausschreibung.DSB, 4);
    }

    private static List<Long> setzliste(List<Mannschaft> m, List<Begegnung> b) {
        return Ligatabelle.setzliste(m, b, Ausschreibung.DSB, 4);
    }

    @Test
    void tabelleNachMatchpunktenDannDifferenz() {
        // 3 gewinnt 6:0, 2 gewinnt 6:4, 1 und 4 verlieren
        List<Ligatabelle.Zeile> t = tabelle(List.of(m(1), m(2), m(3), m(4)),
                List.of(new Begegnung(1, 1, 3, stand(B, B, B)), new Begegnung(1, 2, 4, stand(A, A, B, B, A))));
        assertEquals(List.of(3L, 2L, 4L, 1L), ids(t));
        assertEquals(List.of(1, 2, 3, 4), plaetze(t));
        assertEquals(2, t.get(1).differenz());
    }

    /** DSB 2.3 c: gleiche Matchpunkte und gleiche Differenz, der direkte Vergleich entscheidet. */
    @Test
    void direkterVergleich() {
        // 1 und 2 haben je 2 Matchpunkte und Differenz 0, 2 hat das Match gegen 1 gewonnen
        List<Begegnung> b = List.of(new Begegnung(1, 1, 2, stand(B, B, B)), new Begegnung(1, 1, 3, stand(A, A, A)), new Begegnung(1, 2, 3, stand(B, B, B)));
        List<Mannschaft> alle = List.of(m(1), m(2), m(3), m(4));
        List<Ligatabelle.Zeile> t = tabelle(alle, b);
        // Drei im Kreis mit je 6:0, der Vergleich trennt sie nicht
        assertEquals(List.of(1, 1, 1, 4), plaetze(t));
        assertTrue(t.get(0).gleich());

        List<Begegnung> zwei = List.of(new Begegnung(1, 1, 2, stand(B, B, A, A, B)), new Begegnung(1, 1, 3, stand(A, A, B, B, A)),
                new Begegnung(1, 2, 4, stand(B, B, A, A, B)));
        List<Ligatabelle.Zeile> z = tabelle(alle, zwei);
        assertEquals(List.of(4L, 2L, 1L, 3L), ids(z));
        assertEquals(List.of(1, 2, 3, 4), plaetze(z));
        assertFalse(z.get(1).gleich());
    }

    /** DSB 2.3 d: Das Stechen am letzten Wettkampftag trennt, was danach noch gleich ist. */
    @Test
    void stechenEntscheidetZuletzt() {
        List<Begegnung> b = List.of(new Begegnung(1, 1, 2, stand(A, B, A, B, GLEICH)));
        assertEquals(List.of(1, 1), plaetze(tabelle(List.of(m(1), m(2)), b)));
        List<Ligatabelle.Zeile> t = tabelle(List.of(new Mannschaft(1, 1, 0, 2, false), new Mannschaft(2, 2, 0, 1, false)), b);
        assertEquals(List.of(2L, 1L), ids(t));
        assertEquals(List.of(1, 2), plaetze(t));
    }

    /** RSB 3.9: Alle Ergebnisse mit einer ausgetretenen Mannschaft zählen nicht mehr. */
    @Test
    void gestricheneStehenAmEndeUndIhreGegnerVerlierenDiePunkte() {
        List<Begegnung> b = List.of(new Begegnung(1, 1, 2, stand(A, A, A)), new Begegnung(1, 3, 1, stand(A, A, B, B, A)));
        List<Ligatabelle.Zeile> t = tabelle(List.of(m(1), new Mannschaft(2, 2, 0, null, true), m(3)), b);
        assertEquals(List.of(3L, 1L, 2L), ids(t));
        assertEquals(0, t.get(1).matchpunkte());
        assertTrue(t.get(2).gestrichen() && t.get(2).platz() == null);
        assertEquals(List.of(3L, 1L), setzliste(List.of(m(1), new Mannschaft(2, 2, 0, null, true), m(3)), b));
    }

    /** DSB 10.6: abgezogene Satzpunkte senken die Differenz. */
    @Test
    void satzpunktabzug() {
        List<Begegnung> b = List.of(new Begegnung(1, 1, 3, stand(A, A, A)), new Begegnung(1, 2, 4, stand(A, A, A)));
        List<Ligatabelle.Zeile> t = tabelle(List.of(new Mannschaft(1, 1, 1, null, false), m(2), m(3), m(4)), b);
        assertEquals(List.of(2L, 1L), ids(t).subList(0, 2));
        assertEquals(5, t.get(1).differenz());
    }

    /** DSB 1.3 und 1.4: am ersten Tag der Setzplatz der Saison, danach die Tabelle. */
    @Test
    void setzliste() {
        assertEquals(List.of(1L, 2L, 3L), setzliste(List.of(m(3), m(1), m(2)), List.of()));
        assertEquals(List.of(3L, 2L, 1L), setzliste(List.of(m(3), m(1), m(2)), List.of(new Begegnung(1, 1, 3, stand(B, B, B)))));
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

    /** RSB-A 2.7.2: Der Blankbogen schießt auf Vollauflagen. Recurve und Compound bleiben bei 10 bis 6. */
    @Test
    void blankbogenZaehltBisEins() {
        assertEquals(20, Ligamatch.ringe("BLANKBOGEN", List.of("10", "5", "3", "1", "1", "M")));
        assertThrows(IllegalArgumentException.class, () -> Ligamatch.ringe("BLANKBOGEN", List.of("10", "0", "3", "1", "1", "M")));
        for (String bogen : List.of("RECURVE", "COMPOUND")) {
            assertThrows(IllegalArgumentException.class, () -> Ligamatch.ringe(bogen, List.of("10", "5", "9", "9", "9", "9")));
            assertEquals(List.of("X", "10", "9", "8", "7", "6", "M"), Ligamatch.pfeilwerte(bogen));
        }
        assertEquals(12, Ligamatch.pfeilwerte("BLANKBOGEN").size());
    }

    /** RSB-A 2.3 c: nur der aktuelle Wettkampftag, erst am vierten alle. DSB 2.3 c: immer alle. */
    @Test
    void direkterVergleichNachAusschreibung() {
        List<Mannschaft> alle = List.of(m(1), m(2), m(3), m(4));
        // Tag 1 gewinnt 1 gegen 2 mit 6:0, Tag 2 gewinnt 2 gegen 1 mit 6:4. Die übrigen Matches gleichen die Matchpunkte aus.
        List<Begegnung> b = new java.util.ArrayList<>(List.of(new Begegnung(1, 1, 2, stand(A, A, A)), new Begegnung(1, 2, 3, stand(A, A, B, B, A)),
                new Begegnung(2, 2, 1, stand(A, A, B, B, A)), new Begegnung(2, 3, 1, stand(B, B, A, A, GLEICH)), new Begegnung(2, 2, 4, stand(A, B, A, B, GLEICH))));
        b.add(new Begegnung(2, 1, 4, stand(B, A, A, B, B)));
        b.add(new Begegnung(2, 1, 3, stand(A, B, A, B, A)));
        List<Ligatabelle.Zeile> dsb = Ligatabelle.berechne(alle, b, Ausschreibung.DSB, 4);
        Ligatabelle.Zeile eins = dsb.stream().filter(z -> z.id() == 1).findFirst().orElseThrow();
        Ligatabelle.Zeile zwei = dsb.stream().filter(z -> z.id() == 2).findFirst().orElseThrow();
        assertEquals(eins.matchpunkte(), zwei.matchpunkte());
        int fehlt = eins.differenz() - zwei.differenz();
        // Gleiche Differenz über den Abzug, damit nur der direkte Vergleich entscheidet
        List<Mannschaft> gleich = List.of(new Mannschaft(1, 1, Math.max(fehlt, 0), null, false), new Mannschaft(2, 2, Math.max(-fehlt, 0), null, false), m(3), m(4));
        assertEquals(List.of(1L, 2L), nur12(Ligatabelle.berechne(gleich, b, Ausschreibung.DSB, 4)));
        assertEquals(List.of(2L, 1L), nur12(Ligatabelle.berechne(gleich, b, Ausschreibung.RSB, 4)));
        // Ist Tag 2 der letzte, zählen auch beim RSB alle Begegnungen
        assertEquals(List.of(1L, 2L), nur12(Ligatabelle.berechne(gleich, b, Ausschreibung.RSB, 2)));
    }

    private static List<Long> nur12(List<Ligatabelle.Zeile> t) {
        List<Ligatabelle.Zeile> z = t.stream().filter(x -> x.id() <= 2).toList();
        assertTrue(z.get(0).matchpunkte() == z.get(1).matchpunkte() && z.get(0).differenz() == z.get(1).differenz() && !z.get(0).gleich());
        return ids(z);
    }

    /** RSB-A 2.4 und 3.3: Die angetretene Mannschaft schießt allein, die Punkte bleiben 2:0 und 6:0. */
    @Test
    void alleinGeschossen() {
        List<Satz> s = Ligamatch.alleinGeschossen(Wertung.A_VERLIERT, List.of(A, B));
        assertEquals(List.of(new Satz(0, 50), new Satz(0, 55)), s);
        assertEquals(new Stand(0, 0, 6, true, 0, 2), Ligamatch.werte(Wertung.A_VERLIERT, s));
        assertEquals(List.of(), Ligamatch.alleinGeschossen(Wertung.BEIDE_VERLIEREN, List.of(A)));
        assertThrows(IllegalArgumentException.class, () -> Ligamatch.alleinGeschossen(Wertung.B_VERLIERT, List.of(A, A, A, A, A, A)));
    }

    /** RSB-A 3.7. */
    @Test
    void einsatzInMehrerenLigen() {
        Einsatz eins = new Einsatz("RhL", "Rheinlandliga", 1, LocalDate.of(2026, 11, 1));
        Einsatz zwei = new Einsatz("RhL", "Rheinlandliga", 2, LocalDate.of(2026, 12, 1));
        LocalDate januar = LocalDate.of(2027, 1, 10);
        assertEquals(List.of(), Aufstellung.pruefeEinsatz("Anna", "Landesliga", 3, januar, List.of(eins, eins)), "erst ein Wettkampftag");
        assertEquals(1, Aufstellung.pruefeEinsatz("Anna", "Landesliga", 3, januar, List.of(eins, zwei)).size());
        assertEquals(List.of(), Aufstellung.pruefeEinsatz("Anna", "Rheinlandliga", 3, januar, List.of(new Einsatz("LL", "Landesliga", 1, null), new Einsatz("LL", "Landesliga", 2, null))), "nach oben erlaubt");
        assertTrue(Aufstellung.pruefeEinsatz("Anna", "Landesoberliga", 2, null, List.of(zwei)).get(0).contains("2. Wettkampftag schon in der Liga RhL"));
        // Spätere Einsätze in der höheren Liga machen einen alten Start nicht falsch
        assertEquals(List.of(), Aufstellung.pruefeEinsatz("Anna", "Landesliga", 3, LocalDate.of(2026, 10, 1), List.of(eins, zwei)));
    }

    /** RSB-A 3.4 und Vorgabe des Anwenders vom 27.12.2026. */
    @Test
    void startnummern() {
        assertEquals(101, Startnummern.BEREICH.naechste(1, List.of()));
        assertEquals(803, Startnummern.BEREICH.naechste(8, List.of(801, 802, 5)));
        assertEquals(3, Startnummern.FORTLAUFEND.naechste(8, List.of(1, 2, 17)));
    }

    /** RSB-A 5. */
    @Test
    void aufUndAbstieg() {
        assertTrue(Ausschreibung.RSB.aufAbstieg("Landesliga").contains("Platz 1 und 2"));
        assertFalse(Ausschreibung.RSB.aufAbstieg("Rheinlandliga").contains("Platz 1 und 2"));
        assertEquals(null, Ausschreibung.DSB.aufAbstieg("Regionalliga"));
        assertEquals(List.of(0, 1, 2, -1), java.util.stream.Stream.of("Rheinlandliga", "Landesoberliga Recurve", "landesliga", "Regionalliga").map(Ausschreibung::rang).toList());
    }
}
