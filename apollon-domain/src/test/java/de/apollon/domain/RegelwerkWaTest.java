package de.apollon.domain;

import de.apollon.domain.finale.Finalbaum;
import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Matchwertung;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.domain.regelwerk.Finalregel;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Pflock;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.regelwerk.wa.WaRegelwerk;
import de.apollon.domain.wertung.Pfeilwertung;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static de.apollon.domain.regelwerk.wa.WaRegelwerk.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 07 Aufgabe B4: World Archery nach docs/08_Regelwerke.md Abschnitt 1. */
class RegelwerkWaTest {

    private final Regelwerksdefinition wa = Regelwerk.WA.definition();
    private final LocalDate turnier2026 = LocalDate.of(2026, 3, 1);

    private Runde runde(String s) {
        return wa.runde(s);
    }

    private static Klassenkennung k(String bogen, String alter, Geschlecht g) {
        return new Klassenkennung(bogen, alter, g);
    }

    /** Book 2, 4.2: U18 bis einschließlich dem Jahr des 17. Geburtstags. */
    @Test
    void geburtsjahr2009IstImTurnier2026U18() {
        assertEquals(U18, wa.altersgruppe(LocalDate.of(2009, 12, 31), turnier2026, false).schluessel());
        assertEquals(U18, wa.altersgruppe(LocalDate.of(2009, 1, 1), turnier2026, false).schluessel());
        assertEquals(U21, wa.altersgruppe(LocalDate.of(2008, 12, 31), turnier2026, false).schluessel());
        assertEquals(U15, wa.altersgruppe(LocalDate.of(2012, 1, 1), turnier2026, false).schluessel());
        // Book 2, 4.2: 50+ ab dem Jahr des 50. Geburtstags, auch wenn er erst im Dezember ist
        assertEquals(AB50, wa.altersgruppe(LocalDate.of(1976, 12, 31), turnier2026, false).schluessel());
        assertEquals(ALLGEMEIN, wa.altersgruppe(LocalDate.of(1977, 1, 1), turnier2026, false).schluessel());
        assertEquals(ALLGEMEIN, wa.altersgruppe(null, turnier2026, false).schluessel());
    }

    /** Book 2, 4.2: Jüngere dürfen älter starten, 50+ in der allgemeinen Klasse, Ältere nicht in U21. */
    @Test
    void alterPasstNachDemJahrDesGeburtstags() {
        LocalDate u18 = LocalDate.of(2009, 6, 1);
        assertTrue(wa.alterPasst(u18, turnier2026, false, U21));
        assertTrue(wa.alterPasst(u18, turnier2026, false, ALLGEMEIN));
        assertFalse(wa.alterPasst(u18, turnier2026, false, U15));
        assertFalse(wa.alterPasst(u18, turnier2026, false, AB50));
        assertTrue(wa.alterPasst(LocalDate.of(1970, 1, 1), turnier2026, false, ALLGEMEIN));
    }

    /** Book 2, 4.5.1.1: Recurve U18 und 50+ schießen 60 m, Recurve 70 m, Compound 50 m auf 80 cm. */
    @Test
    void recurve50PlusSchiesst60Meter() {
        Runde r = runde(FREI_72);
        assertEquals(60, wa.vorgabe(r, k(RECURVE, AB50, Geschlecht.MAENNLICH), false).orElseThrow().entfernungMeter());
        assertEquals(60, wa.vorgabe(r, k(RECURVE, U18, Geschlecht.WEIBLICH), false).orElseThrow().entfernungMeter());
        assertEquals(70, wa.vorgabe(r, k(RECURVE, U21, Geschlecht.WEIBLICH), false).orElseThrow().entfernungMeter());
        assertEquals(40, wa.vorgabe(r, k(RECURVE, U15, Geschlecht.WEIBLICH), false).orElseThrow().entfernungMeter());
        assertEquals(30, wa.vorgabe(r, k(BAREBOW, U15, Geschlecht.WEIBLICH), false).orElseThrow().entfernungMeter());
        var compound = wa.vorgabe(r, k(COMPOUND, ALLGEMEIN, Geschlecht.MAENNLICH), false).orElseThrow();
        assertEquals(50, compound.entfernungMeter());
        assertEquals(Auflage.CM80_6RING, compound.auflage());
        // Fußnote 2: außerhalb internationaler Turniere auch die Einfachauflage
        assertEquals(List.of(Auflage.CM80_6RING, Auflage.CM80),
                wa.auflagen(r, k(COMPOUND, ALLGEMEIN, Geschlecht.MAENNLICH), false));
        assertEquals(List.of(Auflage.CM80_6RING), wa.auflagen(r, k(COMPOUND, ALLGEMEIN, Geschlecht.MAENNLICH), true));
    }

    /** Book 2, 4.5.2.2: Pflöcke im Feld, 4.5.2.3 im 3D. */
    @Test
    void feldpflockBarebowU18IstGelb() {
        Runde feld = runde(FELD);
        assertEquals(Pflock.GELB, wa.pflock(feld, k(BAREBOW, U18, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.BLAU, wa.pflock(feld, k(BAREBOW, U21, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.BLAU, wa.pflock(feld, k(RECURVE, U18, Geschlecht.WEIBLICH)).orElseThrow());
        assertEquals(Pflock.ROT, wa.pflock(feld, k(COMPOUND, U21, Geschlecht.WEIBLICH)).orElseThrow());
        assertEquals(Pflock.GELB, wa.pflock(feld, k(LONGBOW, ALLGEMEIN, Geschlecht.WEIBLICH)).orElseThrow());
        assertEquals(Pflock.BLAU, wa.pflock(feld, k(TRADITIONAL, ALLGEMEIN, Geschlecht.WEIBLICH)).orElseThrow());
        Runde dreiD = runde(DREI_D);
        assertEquals(Pflock.ROT, wa.pflock(dreiD, k(COMPOUND, ALLGEMEIN, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.BLAU, wa.pflock(dreiD, k(LONGBOW, ALLGEMEIN, Geschlecht.MAENNLICH)).orElseThrow());
        assertTrue(wa.pflock(runde(FREI_72), k(RECURVE, ALLGEMEIN, Geschlecht.MAENNLICH)).isEmpty());
        // Gleicher Pflock heißt gleiche Gruppe
        assertEquals(wa.einheit(feld, k(BAREBOW, U18, Geschlecht.MAENNLICH), false, null),
                wa.einheit(feld, k(LONGBOW, ALLGEMEIN, Geschlecht.WEIBLICH), false, null));
    }

    /** Book 2, 4.3 und Fußnote zu 4.5.2.2: Langbogen im Feld nur mit Hinweis, im 3D ohne, Recurve nicht im 3D. */
    @Test
    void langbogenIstImFeldNurMitFreizeitHinweisWaehlbar() {
        Runde feld = runde(FELD);
        assertTrue(wa.bogenklassen(feld).stream().anyMatch(b -> b.schluessel().equals(LONGBOW)));
        assertNotNull(wa.hinweis(feld, LONGBOW));
        assertTrue(wa.hinweis(feld, LONGBOW).contains("Freizeit"));
        assertNull(wa.hinweis(feld, RECURVE));
        assertNull(wa.hinweis(runde(DREI_D), LONGBOW));
        assertTrue(wa.katalog(feld, null).stream().noneMatch(k -> k.kennung().bogenklasse().equals(LONGBOW)));
        assertTrue(wa.bogenklassen(runde(DREI_D)).stream().noneMatch(b -> b.schluessel().equals(RECURVE)));
        assertTrue(wa.bogenklassen(runde(HALLE_18)).stream().noneMatch(b -> b.schluessel().equals(LONGBOW)));
    }

    /** Book 4, 22.3.1: im Feld entscheiden erst die 6er, dann die 5er. */
    @Test
    void feldGleichstandNach6ern() {
        var regel = wa.gleichstand(runde(FELD));
        Ergebnis mehr6er = new Ergebnis(300, 20, 10);
        Ergebnis mehr5er = new Ergebnis(300, 19, 30);
        assertTrue(regel.vergleiche(mehr6er, mehr5er) > 0);
        assertEquals("6er", regel.bezeichnung(1));
        assertEquals("5er", regel.bezeichnung(2));
        var v = wa.rundenvorgabe(runde(FELD), 2, k(BAREBOW, ALLGEMEIN, Geschlecht.MAENNLICH), false, null);
        var w = Pfeilwertung.werte(v, 1, List.of("6", "6", "5"));
        assertEquals(17, w.ergebnis().ringe());
        assertEquals(2, w.ergebnis().zaehler1());
        assertEquals(1, w.ergebnis().zaehler2());
    }

    /** Book 3, 12.5.1: lange Entfernung erst X, dann 10er. Kurze Entfernung 10er, dann 9er. 3D 11er, dann 10er. */
    @Test
    void gleichstandNachEntfernung() {
        var lang = wa.gleichstand(runde(FREI_72));
        assertTrue(lang.vergleiche(new Ergebnis(650, 20, 10), new Ergebnis(650, 25, 9)) > 0, "mehr X gewinnt");
        var kurz = wa.gleichstand(runde(HALLE_18));
        assertTrue(kurz.vergleiche(new Ergebnis(570, 20, 10), new Ergebnis(570, 19, 30)) > 0, "mehr 10er gewinnt");
        var dreiD = wa.gleichstand(runde(DREI_D));
        assertEquals("11er", dreiD.bezeichnung(1));
        // 18 m hat kein X, im Freien X und die 6-Ring-Auflage nur bis 5
        var halle = wa.rundenvorgabe(runde(HALLE_18), 2, k(RECURVE, ALLGEMEIN, Geschlecht.MAENNLICH), false, Auflage.CM40);
        assertFalse(halle.werte().contains("X"));
        assertTrue(halle.werte().contains("1"));
        var compound = wa.rundenvorgabe(runde(FREI_72), 2, k(COMPOUND, ALLGEMEIN, Geschlecht.MAENNLICH), true, null);
        assertEquals(List.of("X", "10", "9", "8", "7", "6", "5", "M"), compound.werte());
    }

    /** Book 2, 4.4: Kategoriekürzel aus Bogen, Klasse und Geschlecht. */
    @Test
    void kategoriekuerzel() {
        Runde r = runde(FREI_72);
        assertEquals("RU18W", wa.klasse(r, k(RECURVE, U18, Geschlecht.WEIBLICH)).nummer());
        assertEquals("C50M", wa.klasse(r, k(COMPOUND, AB50, Geschlecht.MAENNLICH)).nummer());
        assertEquals("RW", wa.klasse(r, k(RECURVE, ALLGEMEIN, Geschlecht.WEIBLICH)).nummer());
        assertEquals("LM", wa.klasse(runde(DREI_D), k(LONGBOW, ALLGEMEIN, Geschlecht.MAENNLICH)).nummer());
        assertEquals("Recurve U18 Damen", wa.klasse(r, k(RECURVE, U18, Geschlecht.WEIBLICH)).name());
        // Scheibe: 3 Bogenarten mal 5 Klassen mal 2. 3D: Compound und Barebow mit 3 Klassen, Lang und Trad nur allgemein
        assertEquals(30, wa.katalog(r, null).size());
        assertEquals(16, wa.katalog(runde(DREI_D), null).size());
    }

    /** Wird U15 nicht angeboten, schlägt Apollon die nächstältere Klasse vor. Langbogen hat keine Altersklasse. */
    @Test
    void klassenvorschlagRueckenAuf() {
        Runde r = runde(FREI_72);
        var angeboten = Set.of(k(RECURVE, U18, Geschlecht.WEIBLICH), k(RECURVE, ALLGEMEIN, Geschlecht.WEIBLICH));
        var v = wa.klassenvorschlag(r, RECURVE, Geschlecht.WEIBLICH, LocalDate.of(2013, 5, 5), turnier2026, false, null, angeboten);
        assertEquals(U15, v.ermittelt().altersgruppe());
        assertEquals(U18, v.klasse().orElseThrow().altersgruppe());
        assertTrue(v.ausgewichen());
        var lang = wa.klassenvorschlag(runde(DREI_D), LONGBOW, Geschlecht.MAENNLICH, LocalDate.of(2012, 1, 1), turnier2026,
                false, null, Set.of(k(LONGBOW, ALLGEMEIN, Geschlecht.MAENNLICH)));
        assertEquals(ALLGEMEIN, lang.klasse().orElseThrow().altersgruppe());
        assertFalse(lang.ausgewichen());
    }

    /** Book 2, 4.5.1.2: Finale mit 24 Plätzen im Baum für 32, die besten 8 haben ein Freilos. */
    @Test
    void finaleMit24HatFreiloseFuerDieBesten8() {
        Finalregel f = wa.finale(runde(FREI_72), Wettbewerb.EINZEL).orElseThrow();
        assertTrue(f.groessen().containsAll(List.of(8, 16, 24, 32, 64, 104)));
        var paarungen = Finaltabelle.ersteRunde(24, 30);
        assertEquals(16, paarungen.size());
        assertEquals(8, paarungen.stream().filter(Finaltabelle.Paarung::freilos).count());
        assertTrue(paarungen.stream().filter(Finaltabelle.Paarung::freilos).allMatch(p -> p.setzOben() <= 8));
        assertEquals(5, Finalbaum.runden(24));
        assertEquals(7, Finalbaum.runden(104));
        assertEquals("1/64-Finale", Finalbaum.rundenname(104, 1));
        var gross = Finaltabelle.ersteRunde(104, 104);
        assertEquals(64, gross.size());
        assertEquals(24, gross.stream().filter(Finaltabelle.Paarung::freilos).count());
        assertTrue(gross.stream().anyMatch(p -> p.setzOben() == 1 && p.setzUnten() == 0));
        assertTrue(gross.stream().anyMatch(p -> p.setzOben() == 25 && p.setzUnten() == 104));
        assertThrows(IllegalArgumentException.class, () -> Finaltabelle.pruefeGroesse(12, f.groessen()));
        assertEquals(24, Finaltabelle.vorschlag(104, 30, f.groessen()));
    }

    /** Book 2, 4.5.2.5 und 4.5.2.6: Feld 6 Ziele zu 3 Pfeilen, Halbfinale und Medaillen 4 Ziele. */
    @Test
    void feldfinaleUeberZiele() {
        Finalregel f = wa.finale(runde(FELD), Wettbewerb.EINZEL).orElseThrow();
        assertEquals(Finalregel.Art.WA_PARCOURS, f.art());
        assertEquals(24, f.vorschlag());
        Matchformat m = wa.matchformat(runde(FELD), RECURVE, Wettbewerb.EINZEL);
        assertEquals(Matchformat.PARCOURS_FELD, m);
        var sechs = List.of(18, 17, 16, 15, 14, 13);
        var stand = Matchwertung.werte(m, false, sechs, List.of(17, 17, 16, 15, 14, 13), null);
        assertEquals(Matchwertung.Status.ENTSCHIEDEN, stand.status());
        assertEquals(Matchwertung.Status.LAEUFT, Matchwertung.werte(m, false, List.of(18, 17, 16, 15), List.of(18, 17, 16, 15), null).status());
        var halbfinale = Matchwertung.werte(m, true, List.of(18, 17, 16, 15), List.of(18, 17, 16, 14), null);
        assertEquals(Matchwertung.Status.ENTSCHIEDEN, halbfinale.status());
        assertThrows(IllegalArgumentException.class, () -> Matchwertung.werte(m, false, List.of(19), List.of(1), null));
        // 3D: 2 Pfeile zu höchstens 11
        Matchformat d = wa.matchformat(runde(DREI_D), COMPOUND, Wettbewerb.EINZEL);
        assertEquals(22, d.pfeileProPasse() * d.maxProPfeil());
    }

    /** Book 2, 4.5.2.7 und 5.1.2.2: je ein Schütze jeder Bogenart, beste 8 Teams, 4 Ziele. 3D zu viert (Book 4, 20.3.2). */
    @Test
    void mannschaftImParcours() {
        Runde feld = runde(FELD);
        Runde dreiD = runde(DREI_D);
        Finalregel f = wa.finale(feld, Wettbewerb.MANNSCHAFT).orElseThrow();
        assertEquals(List.of(4, 8), f.groessen());
        assertEquals(8, de.apollon.domain.finale.Teamfinale.groesse(20, f.vorschlag()));
        assertEquals(3, wa.mannschaftsregel(feld, de.apollon.domain.mannschaft.Mannschaftsregel.SPO).gewertet());
        assertEquals(4, wa.mannschaftsregel(dreiD, de.apollon.domain.mannschaft.Mannschaftsregel.SPO).gewertet());
        assertEquals(de.apollon.domain.mannschaft.Mannschaftsregel.APOLLON, wa.mannschaftsregel(feld, de.apollon.domain.mannschaft.Mannschaftsregel.APOLLON));
        assertEquals(4, wa.teamgroesse(dreiD, Wettbewerb.MANNSCHAFT));
        assertEquals(2, wa.teamgroesse(dreiD, Wettbewerb.MIXED));

        var r = k(RECURVE, ALLGEMEIN, Geschlecht.MAENNLICH);
        var c = k(COMPOUND, ALLGEMEIN, Geschlecht.MAENNLICH);
        var b = k(BAREBOW, ALLGEMEIN, Geschlecht.MAENNLICH);
        assertTrue(wa.pruefeMannschaft(feld, List.of(r, c, b)).isEmpty());
        assertEquals(1, wa.pruefeMannschaft(feld, List.of(r, r, b)).size());
        assertEquals(1, wa.pruefeMannschaft(dreiD, List.of(c, b, k(LONGBOW, ALLGEMEIN, Geschlecht.MAENNLICH))).size());
        assertTrue(wa.pruefeMannschaft(runde(FREI_72), List.of(r, r, r)).isEmpty());
        assertEquals(wa.mannschaftsgruppe(feld, r, true), wa.mannschaftsgruppe(feld, c, true));
        assertNotEquals(wa.mannschaftsgruppe(feld, r, true), wa.mannschaftsgruppe(feld, k(COMPOUND, U21, Geschlecht.MAENNLICH), true));

        // Schon im Viertelfinale nur 4 Ziele. Feld 3, Mixed und 3D 4 Pfeile je Ziel
        Matchformat team = wa.matchformat(feld, RECURVE, Wettbewerb.MANNSCHAFT);
        assertEquals(3, team.pfeileProPasse());
        assertEquals(4, team.maxPassen(false));
        assertEquals(4, wa.matchformat(feld, RECURVE, Wettbewerb.MIXED).pfeileProPasse());
        assertEquals(44, wa.matchformat(dreiD, COMPOUND, Wettbewerb.MANNSCHAFT).pfeileProPasse() * 11);
        assertTrue(team.parcours());
        // Book 4, 22.3.3.2: nach der Summe entscheidet der Pfeil näher am Zentrum, auf der Scheibe erst der beste Pfeil
        assertEquals(de.apollon.domain.finale.Stechregel.SUMME_NAEHER, wa.stechregel(feld, Wettbewerb.MANNSCHAFT));
        assertEquals(de.apollon.domain.finale.Stechregel.SUMME_BESTER_PFEIL, wa.stechregel(runde(FREI_72), Wettbewerb.MANNSCHAFT));
    }

    /** Book 2, Art. 5: ein Ring mehr, bei voller Ringzahl ein X mehr, gemeinsame Halter. */
    @Test
    void rekordregel() {
        var r = wa.rekorde();
        assertEquals(1, r.mindestensMehr());
        assertTrue(r.xBeiVoll());
        assertTrue(r.gleichstandGemeinsam());
        // 5.3.1.1: Weltrekorde nur auf der Scheibe, andere Ebenen regelt der Verband
        var welt = de.apollon.domain.rekord.Rekordebene.WELT;
        assertTrue(wa.rekordMoeglich(runde(FREI_72), null, false, true, welt));
        assertFalse(wa.rekordMoeglich(runde(FELD), null, false, true, welt));
        assertTrue(wa.rekordMoeglich(runde(FELD), null, false, false, de.apollon.domain.rekord.Rekordebene.LAND));
        // 04 Nr. 94: Mannschaften im Parcours mischen die Bogenarten und haben eine eigene Rekordklasse
        var herren = new de.apollon.domain.regelwerk.Klassenkennung(RECURVE, "ALLGEMEIN", de.apollon.domain.model.Geschlecht.MAENNLICH);
        assertEquals("ALLE", wa.rekordklasseMannschaft(runde(FELD), herren).orElseThrow().bogenklasse());
        assertEquals(herren, wa.rekordklasseMannschaft(runde(FREI_72), herren).orElseThrow());
        assertEquals("Alle Bogenarten", wa.rekordBogenklassen().getLast().name());
        assertTrue(wa.finale(runde(FREI_1440), Wettbewerb.EINZEL).isEmpty());
        assertFalse(wa.folgendesSportjahrErlaubt(runde(FREI_72), null, LocalDate.of(2026, 11, 1)));
    }
}
