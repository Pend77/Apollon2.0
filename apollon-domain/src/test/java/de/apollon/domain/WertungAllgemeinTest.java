package de.apollon.domain;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.regelwerk.Eingabeart;
import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.regelwerk.dbsv.DbsvWertung;
import de.apollon.domain.regelwerk.ifaa.IfaaWertung;
import de.apollon.domain.wertung.Gleichstandsfall;
import de.apollon.domain.wertung.Gleichstandspruefung;
import de.apollon.domain.wertung.Pfeilwertung;
import de.apollon.domain.wertung.Platzierung;
import de.apollon.domain.wertung.Plausibilitaet;
import de.apollon.domain.wertung.Rangliste;
import de.apollon.domain.wertung.Wertungseintrag;
import de.apollon.domain.wertung.Zonenwertung;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 07 Aufgabe B3: Wertung und Gleichstand allgemein, Treffer nach Pfeil, K.O.-Runde. */
class WertungAllgemeinTest {

    private static Rundenvorgabe treffer(int ziele, Gleichstandsregel g, Zonenwertung... zonen) {
        List<String> werte = new ArrayList<>();
        for (Zonenwertung z : zonen) z.alleWerte().forEach(w -> { if (!werte.contains(w)) werte.add(w); });
        return new Rundenvorgabe(ziele, zonen.length, ziele, werte, null, null, g, Eingabeart.TREFFER_NACH_PFEIL,
                List.of(zonen));
    }

    private static Rundenvorgabe pfeile(int anzahl, int jePasse, List<String> werte, Gleichstandsregel g) {
        return new Rundenvorgabe(anzahl, 1, jePasse, werte, null, null, g, Eingabeart.PFEILWERTE, List.of());
    }

    @Test
    void dbsvWaldZweiterPfeilAeussereKillzoneErgibtZehn() {
        assertEquals("10", DbsvWertung.WALD.wert(2, "Äußere Killzone"));
        assertEquals("10X", DbsvWertung.WALD.wert(2, "Innere Killzone"));
        assertEquals(10, Pfeilwertung.ringe("10X"));
        assertThrows(IllegalArgumentException.class, () -> DbsvWertung.WALD.wert(4, "Körper"));
    }

    @Test
    void ifaaTierbildDritterPfeilWoundErgibtZehn() {
        assertEquals("10", IfaaWertung.TIERBILD.wert(3, "Wound"));
        assertEquals("12", IfaaWertung.DREI_PFEIL.wert(2, "Vital"));
    }

    @Test
    void dbsvWaldZaehltFuenfzehnerUndX() {
        Rundenvorgabe r = treffer(4, DbsvWertung.GLEICHSTAND_WALD, DbsvWertung.WALD);
        var a = Pfeilwertung.werte(r, 1, List.of("15X", "15", "10X", "M"));
        assertEquals(new Ergebnis(40, 2, 2, 0), a.ergebnis());
        assertTrue(Pfeilwertung.pruefe(r, List.of("15X", "12", "M")).isEmpty());
        assertFalse(Pfeilwertung.pruefe(r, List.of("9")).isEmpty());
    }

    @Test
    void dbsvFeldFuenferUndSechserZusammenVorSechsern() {
        Gleichstandsregel g = DbsvWertung.GLEICHSTAND_FELD;
        Rundenvorgabe r = pfeile(3, 3, List.of("6", "5", "4", "3", "2", "1", "M"), g);
        Ergebnis a = Pfeilwertung.werte(r, 1, List.of("6", "6", "3")).ergebnis();   // 15, zwei 5/6, zwei 6
        Ergebnis b = Pfeilwertung.werte(r, 1, List.of("5", "5", "5")).ergebnis();   // 15, drei 5/6, keine 6
        assertTrue(g.vergleiche(b, a) > 0, "mehr 5er und 6er zusammen gewinnt, auch mit weniger 6ern");
    }

    @Test
    void dbsv3dGleichstandImWaldUeberDieJagdrunde() {
        Rundenvorgabe r = treffer(2, DbsvWertung.GLEICHSTAND_3D, DbsvWertung.DREI_D_WALD, DbsvWertung.DREI_D_JAGD);
        // Beide 27 Punkte gesamt. A: Wald 15+5, Jagd 7. B: Wald 10+5, Jagd 12
        Ergebnis a = Pfeilwertung.werte(r, 1, List.of("15", "5")).ergebnis()
                .plus(Pfeilwertung.werte(r, 2, List.of("7", "M")).ergebnis());
        Ergebnis b = Pfeilwertung.werte(r, 1, List.of("10", "5")).ergebnis()
                .plus(Pfeilwertung.werte(r, 2, List.of("12", "M")).ergebnis());
        assertEquals(27, a.ringe());
        assertEquals(27, b.ringe());
        assertEquals(7, a.zaehler1());
        assertEquals(1, a.zaehler2(), "nur die 15er der Waldrunde");
        List<Platzierung> p = Rangliste.berechne(DbsvWertung.GLEICHSTAND_3D,
                List.of(Wertungseintrag.von("a", a), Wertungseintrag.von("b", b)));
        assertEquals("b", p.get(0).eintrag().id());
        // Bei Eingabe nur der Summen rechnet das Programm die Jagdrunde selbst
        assertEquals(12, DbsvWertung.GLEICHSTAND_3D.ergaenze(2, new Ergebnis(12, 0, 0)).zaehler1());
        assertEquals(0, DbsvWertung.GLEICHSTAND_3D.ergaenze(1, new Ergebnis(15, 0, 1)).zaehler1());
    }

    /** 14 M20: Wald- und Jagdrunde an zwei Tagen ergeben zusammen dieselben Zähler wie an einem Tag (WKO 10.7.4). */
    @Test
    void dbsv3dAnZweiTagenZaehltWieAnEinem() {
        Rundenvorgabe beide = treffer(2, DbsvWertung.GLEICHSTAND_3D, DbsvWertung.DREI_D_WALD, DbsvWertung.DREI_D_JAGD);
        Rundenvorgabe wald = treffer(2, DbsvWertung.GLEICHSTAND_3D_WALD, DbsvWertung.DREI_D_WALD);
        Rundenvorgabe jagd = treffer(2, DbsvWertung.GLEICHSTAND_3D_JAGD, DbsvWertung.DREI_D_JAGD);
        List<String> w = List.of("15", "5");
        List<String> j = List.of("15", "7");
        assertEquals(Pfeilwertung.werte(beide, 1, w).ergebnis().plus(Pfeilwertung.werte(beide, 2, j).ergebnis()),
                Pfeilwertung.werte(wald, 1, w).ergebnis().plus(Pfeilwertung.werte(jagd, 1, j).ergebnis()));
        assertEquals(new Ergebnis(22, 22, 0), DbsvWertung.GLEICHSTAND_3D_JAGD.ergaenze(1, new Ergebnis(22, 0, 1)), "15er der Jagdrunde zählen nicht");
        assertEquals(new Ergebnis(20, 0, 1), DbsvWertung.GLEICHSTAND_3D_WALD.ergaenze(1, new Ergebnis(20, 9, 1)));
    }

    @Test
    void ifaaHalleMehrTrefferGewinnt() {
        Gleichstandsregel g = IfaaWertung.GLEICHSTAND_SCHEIBE;
        Rundenvorgabe r = pfeile(5, 5, List.of("5X", "5", "4", "3", "2", "1", "M"), g);
        Ergebnis a = Pfeilwertung.werte(r, 1, List.of("5X", "5X", "5", "5", "M")).ergebnis();  // 20, 4 Treffer
        Ergebnis b = Pfeilwertung.werte(r, 1, List.of("4", "4", "4", "4", "4")).ergebnis();    // 20, 5 Treffer
        assertEquals(new Ergebnis(20, 4, 2, 4), a);
        assertTrue(g.vergleiche(b, a) > 0);
        assertEquals("b", Rangliste.berechne(g, List.of(Wertungseintrag.von("a", a), Wertungseintrag.von("b", b)))
                .get(0).eintrag().id());
    }

    @Test
    void ifaaKoRundeBeiVoelligGleichenUmMedaillen() {
        Gleichstandsregel g = IfaaWertung.GLEICHSTAND_SCHEIBE;
        Ergebnis gleich = new Ergebnis(280, 60, 10, 30);
        List<Wertungseintrag> klasse = List.of(Wertungseintrag.von("a", gleich), Wertungseintrag.von("b", gleich),
                Wertungseintrag.von("c", new Ergebnis(250, 60, 0, 0)),
                Wertungseintrag.von("d", new Ergebnis(200, 50, 0, 0)), Wertungseintrag.von("e", new Ergebnis(200, 50, 0, 0)));
        List<Gleichstandsfall> f = Gleichstandspruefung.koRunde(klasse, g, 3);
        assertEquals(1, f.size(), "d und e liegen hinter Platz 3");
        assertEquals(Gleichstandsfall.Art.KO_RUNDE, f.get(0).art());
        assertFalse(f.get(0).erledigt());
        // b gewinnt die K.O.-Runde und steht danach vor a
        List<Wertungseintrag> nachKo = List.of(klasse.get(0).mitStechen(1), klasse.get(1).mitStechen(2),
                klasse.get(2), klasse.get(3), klasse.get(4));
        assertTrue(Gleichstandspruefung.koRunde(nachKo, g, 3).get(0).erledigt());
        List<Platzierung> p = Rangliste.berechne(g, nachKo);
        assertEquals("b", p.get(0).eintrag().id());
        assertEquals(2, p.get(1).platz());
        // DSB kennt keine K.O.-Runde
        assertTrue(Gleichstandspruefung.koRunde(klasse, DbsvWertung.GLEICHSTAND_HALLE, 3).isEmpty());
    }

    @Test
    void allgemeineWertungWieBisherBeimDsb() {
        Random z = new Random(11);
        String[][] werte = {{"10", "9", "8", "1", "M"}, {"X", "10", "9", "5", "M"}, {"6", "5", "4", "M"}, {"11", "10", "8", "5", "M"}};
        Turniertyp[] typen = {Turniertyp.HALLE, Turniertyp.FREILUFT, Turniertyp.FELD, Turniertyp.DREI_D};
        for (int t = 0; t < typen.length; t++) {
            Rundenvorgabe r = new Rundenvorgabe(typen[t].pfeileProDistanz(), 2, typen[t].pfeileProPasse(),
                    List.of(werte[t]), typen[t].schema(), null);
            for (int n = 0; n < 50; n++) {
                List<String> p = new ArrayList<>();
                for (int i = 0; i < 12; i++) p.add(werte[t][z.nextInt(werte[t].length)]);
                assertEquals(Pfeilwertung.werte(typen[t], p), Pfeilwertung.werte(r, 1, p), typen[t] + " " + p);
            }
        }
    }

    @Test
    void plausibilitaetOhneSchemaNachRundenvorgabe() {
        Rundenvorgabe r = treffer(28, DbsvWertung.GLEICHSTAND_WALD, DbsvWertung.WALD);
        assertTrue(Plausibilitaet.pruefe(new Ergebnis(420, 28, 28), 28, r).isEmpty());
        assertFalse(Plausibilitaet.pruefe(new Ergebnis(421, 0, 0), 28, r).isEmpty());
        assertFalse(Plausibilitaet.pruefe(new Ergebnis(100, 29, 0), 28, r).isEmpty());
        assertFalse(Plausibilitaet.pruefeNurRinge(-1, 28, r).isEmpty());
    }
}
