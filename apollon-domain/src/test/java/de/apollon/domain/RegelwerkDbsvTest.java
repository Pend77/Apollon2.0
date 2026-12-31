package de.apollon.domain;

import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.domain.regelwerk.Eingabeart;
import de.apollon.domain.regelwerk.Eroeffnungsvorschlag;
import de.apollon.domain.regelwerk.Finalregel;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Pflock;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.regelwerk.dbsv.DbsvFinale;
import de.apollon.domain.wertung.Gleichstandsfall;
import de.apollon.domain.wertung.Pfeilwertung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static de.apollon.domain.regelwerk.dbsv.DbsvRegelwerk.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 07 Aufgabe B5: DBSV nach docs/08_Regelwerke.md Abschnitt 2 (WKO 2026-1). */
class RegelwerkDbsvTest {

    private final Regelwerksdefinition dbsv = Regelwerk.DBSV.definition();

    private Runde runde(String s) {
        return dbsv.runde(s);
    }

    private static Klassenkennung k(String bogen, String alter, Geschlecht g) {
        return new Klassenkennung(bogen, alter, g);
    }

    /** WKO 1.11.2: Herren unter 5 Meldungen nicht eröffnet, U15 schon ab 3. */
    @Test
    void herrenMit4WerdenNichtEroeffnetU15Mit3Schon() {
        Map<Klassenkennung, Integer> m = new LinkedHashMap<>();
        m.put(k(RC, ALLGEMEIN, Geschlecht.MAENNLICH), 4);
        m.put(k(RC, U15, Geschlecht.MAENNLICH), 3);
        m.put(k(RC, ALLGEMEIN, Geschlecht.WEIBLICH), 7);
        List<Eroeffnungsvorschlag> v = dbsv.klasseneroeffnung(runde(R720), m, dbsv.eroeffnung());
        assertEquals(1, v.size());
        Eroeffnungsvorschlag herren = v.get(0);
        assertEquals(k(RC, ALLGEMEIN, Geschlecht.MAENNLICH), herren.klasse());
        assertEquals(5, herren.mindestens());
        // Herren ist die höchste Klasse: Einordnung bei den Damen (WKO 1.11.2), die schießen dieselbe Entfernung
        assertEquals(Eroeffnungsvorschlag.Art.ANDERES_GESCHLECHT, herren.art());
        assertEquals(k(RC, ALLGEMEIN, Geschlecht.WEIBLICH), herren.ziel());
        assertFalse(herren.wildcard());
        // Eine angebotene Klasse ohne Meldung ist kein Ziel
        m.put(k(RC, ALLGEMEIN, Geschlecht.WEIBLICH), 0);
        assertEquals(Eroeffnungsvorschlag.Art.KEIN_ZIEL, dbsv.klasseneroeffnung(runde(R720), m, dbsv.eroeffnung()).get(0).art());
    }

    /** WKO 1.11.2: Aufrücken in die nächsthöhere angebotene Klasse, Wildcard bei anderer Entfernung. */
    @Test
    void aufrueckenMitWildcardBeiAndererEntfernung() {
        Map<Klassenkennung, Integer> m = new LinkedHashMap<>();
        m.put(k(RC, U15, Geschlecht.WEIBLICH), 2);
        m.put(k(RC, U21, Geschlecht.WEIBLICH), 6);
        var v = dbsv.klasseneroeffnung(runde(R720), m, dbsv.eroeffnung()).get(0);
        assertEquals(Eroeffnungsvorschlag.Art.AUFRUECKEN, v.art());
        assertEquals(U21, v.ziel().altersgruppe());
        assertTrue(v.wildcard(), "U15 schießt 40 m, U21 70 m");
        // Landesverbände dürfen abweichen (WKO 1.10.3): mit Mindestzahl 2 wird U15 eröffnet
        assertTrue(dbsv.klasseneroeffnung(runde(R720), m, new de.apollon.domain.regelwerk.Klasseneroeffnung(5, 2, 3)).isEmpty());
    }

    /** WKO 7.5.1: Damen Rc 400 Ringe ergeben 400 mal 0,70 mal 1,1 = 308. */
    @Test
    void damenRecurve400Ergeben308() {
        assertEquals(new BigDecimal("308.00"), DbsvFinale.gewichtet(400, RC, Geschlecht.WEIBLICH));
        assertEquals(new BigDecimal("268.00"), DbsvFinale.gewichtet(400, CU, Geschlecht.MAENNLICH));
        var liste = DbsvFinale.setzliste(List.of(
                new DbsvFinale.Eintrag("cu", 400, CU, ALLGEMEIN, Geschlecht.MAENNLICH),
                new DbsvFinale.Eintrag("rc", 400, RC, ALLGEMEIN, Geschlecht.WEIBLICH),
                new DbsvFinale.Eintrag("jung", 500, PB, U15, Geschlecht.MAENNLICH)));
        assertEquals(List.of("rc", "cu"), liste.stream().map(DbsvFinale.Eintrag::id).toList());
        // Die besten 16, bei weniger die größte volle Größe (Annahme), unter 4 kein Finale
        assertEquals(16, DbsvFinale.groesse(40));
        assertEquals(8, DbsvFinale.groesse(12));
        assertEquals(4, DbsvFinale.groesse(4));
        assertEquals(0, DbsvFinale.groesse(3));
        // WKO 1.10.4: Einspruchsfrist 15 Minuten nach dem ersten Aushang, DSB ohne
        assertEquals(java.time.Duration.ofMinutes(15), dbsv.einspruchsfrist().orElseThrow());
        assertTrue(Regelwerk.DSB.definition().einspruchsfrist().isEmpty());
        // WKO 1.11.2: Mannschaftswertung ab 3 Mannschaften
        assertFalse(EROEFFNUNG.mannschaftswertung(2));
        assertTrue(EROEFFNUNG.mannschaftswertung(3));
        assertTrue(de.apollon.domain.regelwerk.Klasseneroeffnung.KEINE.mannschaftswertung(1));
        // Paarung 1-16, 9-8, 5-12, 13-4, 3-14, 11-6, 7-10, 15-2 (WKO 7.5.1)
        var p = Finaltabelle.ersteRunde(16, 16);
        assertEquals(List.of(1, 16, 9, 8, 5, 12, 13, 4, 3, 14, 11, 6, 7, 10, 15, 2),
                p.stream().flatMap(x -> java.util.stream.Stream.of(x.setzOben(), x.setzUnten())).toList());
        Finalregel f = dbsv.finale(runde(FELD), Wettbewerb.EINZEL).orElseThrow();
        assertEquals(Finalregel.Art.DBSV_PARCOURS, f.art());
        assertEquals(Matchformat.DBSV_FELD, dbsv.matchformat(runde(FELD), RC, Wettbewerb.EINZEL));
        assertEquals(Matchformat.DBSV_TIER, dbsv.matchformat(runde(DREI_D), RC, Wettbewerb.EINZEL));
        assertEquals(Matchformat.EINZEL_SATZ, dbsv.matchformat(runde(R720), CU, Wettbewerb.EINZEL));
    }

    private static DbsvFinale.Bewerber bewerber(String id, int ringe, String bogen, int zaehler, int stechen, int los) {
        return new DbsvFinale.Bewerber(new DbsvFinale.Eintrag(id, ringe, bogen, ALLGEMEIN, Geschlecht.MAENNLICH),
                new de.apollon.domain.wertung.Wertungseintrag(id, new Ergebnis(ringe, zaehler, 0), stechen, los));
    }

    /** 04 Nr. 92: völlig Gleiche stechen an der Grenze des Finalfelds, innerhalb des Felds lost W6 die Setzposition. */
    @Test
    void gesamtfinaleGleichstand() {
        var regel = dbsv.gleichstand(runde(FELD));
        var a = bewerber("a", 300, RC, 10, 0, 0);
        var b = bewerber("b", 300, RC, 10, 0, 0);
        var c = bewerber("c", 290, RC, 9, 0, 0);
        var d = bewerber("d", 290, RC, 9, 0, 0);
        var e = bewerber("e", 290, RC, 9, 0, 0);
        var f = bewerber("f", 290, RC, 8, 0, 0);
        var faelle = DbsvFinale.gleichstaende(List.of(f, e, d, c, b, a), regel, 4);
        assertEquals(List.of(Gleichstandsfall.Art.LOS, Gleichstandsfall.Art.STECHEN), faelle.stream().map(Gleichstandsfall::art).toList());
        assertEquals(2, faelle.get(1).plaetze());
        // f hat weniger 5er und 6er und ist nicht beteiligt
        assertEquals(3, faelle.get(1).beteiligte().size());
        assertFalse(faelle.get(1).erledigt());

        // d und e kommen weiter, um ihre Setzposition wird danach gelost
        var nachStechen = List.of(bewerber("a", 300, RC, 10, 0, 1), bewerber("b", 300, RC, 10, 0, 2),
                bewerber("c", 290, RC, 9, 1, 0), bewerber("d", 290, RC, 9, 2, 0), bewerber("e", 290, RC, 9, 2, 0), f);
        faelle = DbsvFinale.gleichstaende(nachStechen, regel, 4);
        assertEquals(List.of(true, true, false), faelle.stream().map(Gleichstandsfall::erledigt).toList());
        assertEquals(Gleichstandsfall.Art.LOS, faelle.get(2).art());
        assertEquals(List.of("b", "a", "d", "e", "c", "f"), DbsvFinale.setzliste(nachStechen, regel).stream()
                .map(x -> x.eintrag().id()).toList());
        // Gleich hinter dem Finalfeld ist egal
        assertTrue(DbsvFinale.gleichstaende(List.of(c, d, a), regel, 1).isEmpty());
    }

    /** WKO 7.4.5: im Feld erst 5er und 6er zusammen, dann die 6er. */
    @Test
    void feldGleichstand5erUnd6erZusammenVorDen6ern() {
        var regel = dbsv.gleichstand(runde(FELD));
        Ergebnis mehrZusammen = new Ergebnis(250, 30, 10);
        Ergebnis mehr6er = new Ergebnis(250, 29, 20);
        assertTrue(regel.vergleiche(mehrZusammen, mehr6er) > 0);
        var w = Pfeilwertung.werte(dbsv.rundenvorgabe(runde(FELD), 2, k(BB, ALLGEMEIN, Geschlecht.MAENNLICH), false, null),
                1, List.of("6", "5", "4"));
        assertEquals(2, w.ergebnis().zaehler1());
        assertEquals(1, w.ergebnis().zaehler2());
    }

    /** WKO 10.7.4: Gleichstand im 3D über die Jagdrunde. */
    @Test
    void dreiDGleichstandUeberDieJagdrunde() {
        var r = dbsv.rundenvorgabe(runde(DREI_D), 2, k(LB, ALLGEMEIN, Geschlecht.MAENNLICH), false, null);
        assertEquals(Eingabeart.TREFFER_NACH_PFEIL, r.distanz(1).eingabeart());
        assertEquals(28, r.distanz(2).pfeileProDistanz());
        // Jagdrunde: nur ein Pfeil, innere Killzone 15
        assertEquals(List.of("15", "12", "7"), r.zonen(2).werte().get(0));
        var wald = Pfeilwertung.werte(r, 1, List.of("15", "10")).ergebnis();
        var jagd = Pfeilwertung.werte(r, 2, List.of("12", "7")).ergebnis();
        assertEquals(19, jagd.zaehler1(), "die Summe der Jagdrunde zählt in der Jagdrunde");
        assertEquals(0, wald.zaehler1());
        assertEquals(1, wald.zaehler2(), "15er der Waldrunde");
        var regel = dbsv.gleichstand(runde(DREI_D));
        assertTrue(regel.vergleiche(new Ergebnis(400, 200, 5, 0), new Ergebnis(400, 190, 9, 0)) > 0);
    }

    /** WKO 8.5: Der 2. Pfeil in der inneren Killzone ergibt 10X. */
    @Test
    void waldZweiterPfeilInnereKillzoneIst10X() {
        var r = dbsv.rundenvorgabe(runde(WALD), 2, k(JB, ALLGEMEIN, Geschlecht.WEIBLICH), false, null);
        assertEquals("10X", r.zonen(1).wert(2, "Innere Killzone"));
        var w = Pfeilwertung.werte(r, 1, List.of("10X", "15X", "M")).ergebnis();
        assertEquals(25, w.ringe());
        assertEquals(1, w.zaehler1(), "15er");
        assertEquals(2, w.zaehler2(), "X");
    }

    /** FeWa (WKO 9): erst die Feldziele mit Pfeilwerten, dann die Waldziele mit Treffer nach Pfeil. */
    @Test
    void fewaHatFeldUndWaldziele() {
        var r = dbsv.rundenvorgabe(runde(FEWA), 2, k(BB, ALLGEMEIN, Geschlecht.MAENNLICH), false, null);
        assertEquals(Eingabeart.PFEILWERTE, r.distanz(1).eingabeart());
        assertEquals(36, r.distanz(1).pfeileProDistanz());
        assertNull(r.zonen(1));
        assertEquals(Eingabeart.TREFFER_NACH_PFEIL, r.distanz(2).eingabeart());
        assertEquals(12, r.distanz(2).pfeileProDistanz());
        assertEquals(48, r.pfeileGesamt());
        assertEquals(15, r.maxProPfeil());
        var feld = Pfeilwertung.werte(r, 1, List.of("6", "5", "5")).ergebnis();
        var wald = Pfeilwertung.werte(r, 2, List.of("15", "5", "15X")).ergebnis();
        assertEquals(3, feld.zaehler1());
        assertEquals(0, feld.zaehler3());
        assertEquals(0, wald.zaehler1(), "die 5 eines Waldziels ist kein Feld-5er");
        assertEquals(2, wald.zaehler3());
    }

    /** Tabelle 3.1.1: Herren Rc 30, 50, 70, 90 m, die erste Entfernung auf dem Spot in Passen zu 3 Pfeilen. */
    @Test
    void entfernungenDer144erRunde() {
        var r = dbsv.rundenvorgabe(runde(R144), 4, k(RC, ALLGEMEIN, Geschlecht.MAENNLICH), true, null);
        assertEquals(4, r.distanzen());
        assertEquals(3, r.distanz(1).pfeileProPasse());
        assertEquals(6, r.distanz(2).pfeileProPasse());
        assertEquals(Auflage.CM80_6RING, r.distanz(1).auflage());
        assertFalse(r.distanz(1).werte().contains("4"));
        assertTrue(r.distanz(4).werte().contains("1"));
        assertEquals(30, dbsv.vorgabe(runde(R144), k(RC, ALLGEMEIN, Geschlecht.MAENNLICH), true).orElseThrow().entfernungMeter());
        assertTrue(dbsv.einheit(runde(R144), k(RC, ALLGEMEIN, Geschlecht.MAENNLICH), true, null).contains("90m"));
        // Damen schießen 70 m als längste, Ü65 w 50 m, U10 nur zwei Entfernungen
        assertTrue(dbsv.einheit(runde(R144), k(RC, ALLGEMEIN, Geschlecht.WEIBLICH), true, null).endsWith("70mCM122"));
        assertEquals(2, dbsv.rundenvorgabe(runde(R144), 4, k(RC, U10, Geschlecht.WEIBLICH), true, null).distanzen());
        // Short Metric: die zwei kürzesten Entfernungen
        assertEquals(2, dbsv.rundenvorgabe(runde(SHORT_METRIC), 2, k(BB, U18, Geschlecht.WEIBLICH), true, null).distanzen());
        // Gleichstand 10er einschließlich X, dann X (WKO 3.7)
        assertEquals("10er", dbsv.gleichstand(runde(R144)).bezeichnung(1));
    }

    /** WKO 4.1: Hallenauflagen, 720er und 900er Entfernungen. */
    @Test
    void halleUnd720Und900() {
        assertEquals(Auflage.DREIFACH_VERTIKAL, dbsv.vorgabe(runde(HALLE_18), k(CU, U18, Geschlecht.MAENNLICH), true).orElseThrow().auflage());
        assertEquals(Auflage.CM40, dbsv.vorgabe(runde(HALLE_18), k(RC, U18, Geschlecht.MAENNLICH), true).orElseThrow().auflage());
        assertEquals(Auflage.CM60_SPOT, dbsv.vorgabe(runde(HALLE_25), k(RC, ALLGEMEIN, Geschlecht.MAENNLICH), true).orElseThrow().auflage());
        assertEquals(Auflage.CM60, dbsv.vorgabe(runde(HALLE_18), k(BB, U15, Geschlecht.MAENNLICH), true).orElseThrow().auflage());
        assertEquals(Auflage.CM80, dbsv.vorgabe(runde(HALLE_18), k(LB, U15, Geschlecht.MAENNLICH), true).orElseThrow().auflage());
        assertEquals(Auflage.CM40, dbsv.vorgabe(runde(HALLE_18), k(BB, UE50, Geschlecht.MAENNLICH), true).orElseThrow().auflage());
        assertEquals(50, dbsv.vorgabe(runde(R720), k(RC, UE65, Geschlecht.MAENNLICH), true).orElseThrow().entfernungMeter());
        assertEquals(40, dbsv.vorgabe(runde(R720), k(LB, ALLGEMEIN, Geschlecht.MAENNLICH), true).orElseThrow().entfernungMeter());
        assertEquals(30, dbsv.vorgabe(runde(R900), k(KB, ALLGEMEIN, Geschlecht.MAENNLICH), true).orElseThrow().entfernungMeter());
        assertEquals("9er", dbsv.gleichstand(runde(HALLE_18)).bezeichnung(2));
    }

    /** WKO 1.11: Alter im Sportjahr, U21 neu, Damen und Herren ab 22. Höhere Klasse auf Wunsch (1.11.3). */
    @Test
    void altersklassenNachAlterImSportjahr() {
        LocalDate t = LocalDate.of(2026, 5, 1);
        assertEquals(U21, dbsv.altersgruppe(LocalDate.of(2005, 12, 31), t, false).schluessel());
        assertEquals(ALLGEMEIN, dbsv.altersgruppe(LocalDate.of(2004, 1, 1), t, false).schluessel());
        assertEquals(UE50, dbsv.altersgruppe(LocalDate.of(1975, 1, 1), t, false).schluessel());
        assertEquals(UE65, dbsv.altersgruppe(LocalDate.of(1960, 1, 1), t, false).schluessel());
        assertEquals(U10, dbsv.altersgruppe(LocalDate.of(2016, 1, 1), t, false).schluessel());
        assertTrue(dbsv.alterPasst(LocalDate.of(2012, 1, 1), t, false, U18));
        assertTrue(dbsv.alterPasst(LocalDate.of(1960, 1, 1), t, false, UE50));
        assertFalse(dbsv.alterPasst(LocalDate.of(1990, 1, 1), t, false, UE50));
        assertEquals("Rc-U15-w", dbsv.klasse(runde(R720), k(RC, U15, Geschlecht.WEIBLICH)).nummer());
        assertEquals("Lb-H", dbsv.klasse(runde(R720), k(LB, ALLGEMEIN, Geschlecht.MAENNLICH)).nummer());
        // U10 nur bis zur Landesmeisterschaft
        assertTrue(dbsv.katalog(runde(R720), Ebene.LAND).stream().anyMatch(x -> x.kennung().altersgruppe().equals(U10)));
        assertTrue(dbsv.katalog(runde(R720), Ebene.DEUTSCH).stream().noneMatch(x -> x.kennung().altersgruppe().equals(U10)));
        // WKO 1.9: vorgeschaltete Hallenmeisterschaft ab Oktober, auf jeder Ebene
        assertTrue(dbsv.folgendesSportjahrErlaubt(runde(HALLE_18), Ebene.LAND, LocalDate.of(2026, 10, 3)));
        assertFalse(dbsv.folgendesSportjahrErlaubt(runde(HALLE_18), Ebene.LAND, LocalDate.of(2026, 9, 3)));
        assertFalse(dbsv.folgendesSportjahrErlaubt(runde(R720), Ebene.LAND, LocalDate.of(2026, 11, 3)));
    }

    /** WKO 1.13 und 7.1.3: Der Name der Mannschaftswertung sagt, wer zusammen schießt (13 B2). */
    @Test
    void mannschaftsnameNenntDieGruppe() {
        Runde r720 = runde(R720);
        var herren = k(RC, ALLGEMEIN, Geschlecht.MAENNLICH);
        var damen = k(RC, ALLGEMEIN, Geschlecht.WEIBLICH);
        assertEquals("Recurve Damen und Herren", dbsv.mannschaftsname(r720, herren, "Rc Herren", java.util.List.of(herren, damen)));
        // Nur eine Klasse im Turnier: ihr eigener Name
        assertEquals("Rc Herren", dbsv.mannschaftsname(r720, herren, "Rc Herren", java.util.List.of(herren)));
        var u18m = k(RC, U18, Geschlecht.MAENNLICH);
        var u18w = k(RC, U18, Geschlecht.WEIBLICH);
        var u21w = k(RC, U21, Geschlecht.WEIBLICH);
        assertEquals("Recurve U18", dbsv.mannschaftsname(r720, u18m, "x", java.util.List.of(u18m, u18w)));
        assertEquals("Recurve U18 und U21", dbsv.mannschaftsname(r720, u18m, "x", java.util.List.of(u21w, u18m)));
        assertEquals("Recurve U18 und U21 weiblich", dbsv.mannschaftsname(r720, u18w, "x", java.util.List.of(u18w, u21w)));
        var ue50 = k(RC, UE50, Geschlecht.MAENNLICH);
        var ue65 = k(RC, UE65, Geschlecht.WEIBLICH);
        assertEquals("Recurve Ü50 und Ü65", dbsv.mannschaftsname(r720, ue50, "x", java.util.List.of(ue50, ue65)));
        // Feld: eine Wertung je Bogenklasse (WKO 7.1.3)
        assertEquals("Recurve", dbsv.mannschaftsname(runde(FELD), herren, "Rc Herren", java.util.List.of(herren, u18w, ue50)));
    }

    /** WKO 1.13 und 7.1.3: Mannschaften aus Frauen und Männern einer Altersstufe, im Feld je Bogenklasse. */
    @Test
    void mannschaftsgruppen() {
        Runde r720 = runde(R720);
        assertEquals(dbsv.mannschaftsgruppe(r720, k(RC, ALLGEMEIN, Geschlecht.WEIBLICH), true),
                dbsv.mannschaftsgruppe(r720, k(RC, ALLGEMEIN, Geschlecht.MAENNLICH), true));
        assertNotEquals(dbsv.mannschaftsgruppe(r720, k(RC, ALLGEMEIN, Geschlecht.MAENNLICH), true),
                dbsv.mannschaftsgruppe(r720, k(CU, ALLGEMEIN, Geschlecht.MAENNLICH), true));
        assertNotEquals(dbsv.mannschaftsgruppe(r720, k(RC, ALLGEMEIN, Geschlecht.MAENNLICH), true),
                dbsv.mannschaftsgruppe(r720, k(RC, U15, Geschlecht.MAENNLICH), true));
        Runde feld = runde(FELD);
        assertEquals(dbsv.mannschaftsgruppe(feld, k(RC, U15, Geschlecht.MAENNLICH), true),
                dbsv.mannschaftsgruppe(feld, k(RC, UE50, Geschlecht.WEIBLICH), true));
        // DSB: dieselbe Klasse
        var dsb = Regelwerk.DSB.definition();
        Runde halle = dsb.runden().get(0);
        assertNotEquals(dsb.mannschaftsgruppe(halle, k("RECURVE", "HERREN", Geschlecht.WEIBLICH), true),
                dsb.mannschaftsgruppe(halle, k("RECURVE", "HERREN", Geschlecht.MAENNLICH), true));
    }

    /** WKO 7.2.2: Pflöcke, U10 angenommen Gelb. */
    @Test
    void pfloeckeImFeld() {
        Runde feld = runde(FELD);
        assertEquals(Pflock.ROT, dbsv.pflock(feld, k(CU, U21, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.BLAU, dbsv.pflock(feld, k(RC, U18, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.BLAU, dbsv.pflock(feld, k(LB, UE50, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.WEISS, dbsv.pflock(feld, k(BB, U18, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.WEISS, dbsv.pflock(feld, k(PB, ALLGEMEIN, Geschlecht.WEIBLICH)).orElseThrow());
        assertEquals(Pflock.GELB, dbsv.pflock(feld, k(RC, U15, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.GELB, dbsv.pflock(feld, k(RC, U10, Geschlecht.MAENNLICH)).orElseThrow());
        assertTrue(dbsv.pflock(runde(R720), k(RC, U15, Geschlecht.MAENNLICH)).isEmpty());
    }
}
