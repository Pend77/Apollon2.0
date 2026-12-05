package de.apollon.domain;

import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.domain.regelwerk.Eingabeart;
import de.apollon.domain.regelwerk.Entfernungseinheit;
import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Pflock;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.regelwerk.ifaa.IfaaMeistertitel;
import de.apollon.domain.regelwerk.ifaa.IfaaMixedmannschaft;
import de.apollon.domain.wertung.Pfeilwertung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static de.apollon.domain.regelwerk.ifaa.IfaaRegelwerk.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 07 Aufgabe B6: IFAA nach der DFBV-Sportordnung, Daten in docs/08_Regelwerke.md Abschnitt 3. */
class RegelwerkIfaaTest {

    private final Regelwerksdefinition ifaa = Regelwerk.IFAA.definition();

    private Runde runde(String s) {
        return ifaa.runde(s);
    }

    private static Klassenkennung k(String stil, String alter, Geschlecht g) {
        return new Klassenkennung(stil, alter, g);
    }

    /** DFBV 4: Alter am ersten Wettkampftag. Wer am Tag nach dem Beginn 13 wird, startet noch als Schüler. */
    @Test
    void dreizehnAmTagNachDemBeginnBleibtSchueler() {
        LocalDate beginn = LocalDate.of(2026, 12, 12);
        LocalDate geburt = LocalDate.of(2013, 12, 13);
        assertEquals(SCHUELER, ifaa.altersgruppe(geburt, beginn, false).schluessel());
        assertEquals(JUNIOREN, ifaa.altersgruppe(LocalDate.of(2013, 12, 12), beginn, false).schluessel());
        assertFalse(ifaa.folgendesSportjahrErlaubt(runde(HALLE), Ebene.VEREIN, beginn));
    }

    /** DFBV 4.2 bis 4.6: Junioren, Junge Erwachsene, Junge Senioren und Senioren dürfen älter starten, Schüler nicht. */
    @Test
    void aeltereKlasseWaehlbar() {
        LocalDate tag = LocalDate.of(2026, 6, 1);
        LocalDate junior = LocalDate.of(2012, 1, 1);
        assertTrue(ifaa.alterPasst(junior, tag, false, JUNGE_ERWACHSENE));
        assertTrue(ifaa.alterPasst(junior, tag, false, ERWACHSENE));
        assertFalse(ifaa.alterPasst(junior, tag, false, JUNGE_SENIOREN));
        LocalDate senior = LocalDate.of(1955, 1, 1);
        assertTrue(ifaa.alterPasst(senior, tag, false, JUNGE_SENIOREN));
        assertFalse(ifaa.alterPasst(LocalDate.of(2016, 1, 1), tag, false, JUNIOREN));
        // Ist Junioren nicht angeboten, schlägt Apollon die nächste ältere Klasse vor
        var v = ifaa.klassenvorschlag(runde(FELD), BB_R, Geschlecht.MAENNLICH, junior, tag, false, null,
                Set.of(k(BB_R, ERWACHSENE, Geschlecht.MAENNLICH)));
        assertEquals(ERWACHSENE, v.klasse().orElseThrow().altersgruppe());
        assertTrue(v.ausgewichen());
        assertTrue(ifaa.hoehermeldungen(JUNIOREN).isEmpty());
    }

    /** DFBV 3 und 5.1: Wettbewerbsklasse ist Code der Stilart plus Code der Altersklasse. */
    @Test
    void klassennummerAusStilUndAlter() {
        assertEquals("01", ifaa.klasse(runde(HALLE), k(LB, ERWACHSENE, Geschlecht.MAENNLICH)).nummer());
        assertEquals("BD", ifaa.klasse(runde(HALLE), k(TRB, SENIOREN, Geschlecht.WEIBLICH)).nummer());
        assertEquals("1M", ifaa.klasse(runde(HALLE), k(FU, PROFI, Geschlecht.MAENNLICH)).nummer());
        assertEquals(12, ifaa.bogenklassen().size());
        // Profis nur Freestyle: 12 Stile mal 6 Altersklassen mal 2 plus 3 Stile mal 2 Profis
        assertEquals(12 * 6 * 2 + 3 * 2, ifaa.katalog(runde(HALLE), Ebene.VEREIN).size());
    }

    /** DFBV 7.1.4: Halle 300 zu 300, mehr Treffer gewinnt, dann X, dann 5er. */
    @Test
    void halleGleichstandMehrTrefferGewinnt() {
        Rundenvorgabe r = ifaa.rundenvorgabe(runde(HALLE), 2, k(BB_R, ERWACHSENE, Geschlecht.MAENNLICH), false, null);
        assertEquals(Auflage.IFAA_VOLL, r.auflage());
        Gleichstandsregel g = r.gleichstand();
        assertEquals(Gleichstandsregel.Sonderverfahren.KO_RUNDE, g.sonderverfahren());
        Ergebnis mehrTreffer = new Ergebnis(300, 60, 0, 10);
        Ergebnis mehrX = new Ergebnis(300, 59, 30, 50);
        assertTrue(g.vergleiche(mehrTreffer, mehrX) > 0);
        // Pfeile: 5, 5, 4, 1 sind 15 mit 4 Treffern, 5X, 5, 5, M sind 15 mit 3 Treffern
        Ergebnis vier = Pfeilwertung.werte(r, 1, List.of("5", "5", "4", "1")).ergebnis();
        Ergebnis drei = Pfeilwertung.werte(r, 1, List.of("5X", "5", "5", "M")).ergebnis();
        assertEquals(15, vier.ringe());
        assertEquals(15, drei.ringe());
        assertTrue(g.vergleiche(vier, drei) > 0);
    }

    /** DFBV 6.6.5.3 und 6.6.8: Spot frei wählbar, dort nur 5 und 4. Schüler 10 yd, sonst 20 yd. */
    @Test
    void halleSpotUndEntfernungInYards() {
        Klassenkennung herr = k(FS_C, ERWACHSENE, Geschlecht.MAENNLICH);
        assertEquals(List.of(Auflage.IFAA_VOLL, Auflage.IFAA_SPOT), ifaa.auflagen(runde(HALLE), herr, false));
        Rundenvorgabe spot = ifaa.rundenvorgabe(runde(HALLE), 2, herr, false, Auflage.IFAA_SPOT);
        assertFalse(Pfeilwertung.pruefe(spot, List.of("3")).isEmpty());
        assertTrue(Pfeilwertung.pruefe(spot, List.of("5X", "4", "M")).isEmpty());
        assertEquals(20, ifaa.vorgabe(runde(HALLE), herr, false).orElseThrow().entfernungMeter());
        assertEquals(10, ifaa.vorgabe(runde(HALLE), k(FS_C, SCHUELER, Geschlecht.MAENNLICH), false).orElseThrow()
                .entfernungMeter());
        assertEquals(Entfernungseinheit.YARD, runde(HALLE).einheit());
        assertTrue(runde(HALLE).hinweis().contains("höhere nicht"));
    }

    /** DFBV 6.7.8: 3D Drei-Pfeil, Vital mit dem 2. Pfeil ergibt 12. */
    @Test
    void dreiPfeilVitalMitDemZweitenPfeil() {
        Rundenvorgabe r = ifaa.rundenvorgabe(runde(DREI_PFEIL), 2, k(BH_R, ERWACHSENE, Geschlecht.MAENNLICH), false, null);
        assertEquals(Eingabeart.TREFFER_NACH_PFEIL, r.eingabeart());
        assertEquals("12", r.zonen(1).wert(2, "Vital"));
        assertEquals(12, Pfeilwertung.werte(r, 1, List.of("12")).ergebnis().ringe());
    }

    /** DFBV 6.7.10: Doppelhunter, beide Pfeile zählen. Kill und Wound ergeben 15. */
    @Test
    void doppelhunterKillUndWound() {
        Rundenvorgabe r = ifaa.rundenvorgabe(runde(DOPPELHUNTER), 2, k(BH_C, ERWACHSENE, Geschlecht.MAENNLICH), false, null);
        assertEquals(2, r.pfeileProPasse());
        Ergebnis e = Pfeilwertung.werte(r, 1, List.of("10", "5")).ergebnis();
        assertEquals(15, e.ringe());
        assertEquals(1, e.zaehler2(), "ein Kill");
    }

    /** DFBV 6.7.3.4, 6.7.4.4, 6.7.6.6: Pflöcke nach Runde und Altersklasse. */
    @Test
    void pfloeckeNachRundeUndAlter() {
        assertEquals(Pflock.WEISS, ifaa.pflock(runde(FELD), k(FU, ERWACHSENE, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.ROT, ifaa.pflock(runde(JAGD), k(FU, ERWACHSENE, Geschlecht.WEIBLICH)).orElseThrow());
        assertEquals(Pflock.GELB, ifaa.pflock(runde(DREI_PFEIL), k(LB, SENIOREN, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.BLAU, ifaa.pflock(runde(FELD), k(FU, JUNIOREN, Geschlecht.MAENNLICH)).orElseThrow());
        assertEquals(Pflock.SCHWARZ, ifaa.pflock(runde(TIERBILD), k(FU, SCHUELER, Geschlecht.MAENNLICH)).orElseThrow());
        assertTrue(ifaa.pflock(runde(HALLE), k(FU, SCHUELER, Geschlecht.MAENNLICH)).isEmpty());
    }

    /** DFBV 6.7.6.8: Field Hunter mixed wechselt zwischen Pfeilwerten und Tierbildzielen. */
    @Test
    void fieldHunterMixedJeDurchgang() {
        Rundenvorgabe r = ifaa.rundenvorgabe(runde(FIELD_HUNTER), 4, k(BB_R, ERWACHSENE, Geschlecht.MAENNLICH), false, null);
        assertEquals(Eingabeart.PFEILWERTE, r.distanz(1).eingabeart());
        assertEquals(Eingabeart.TREFFER_NACH_PFEIL, r.distanz(2).eingabeart());
        assertEquals(4, r.distanz(4).pfeileProDistanz());
    }

    /** DFBV 7.2: Kein K.O.-Finale, Stilartmannschaften getrennt nach Geschlecht und Altersstufe. */
    @Test
    void keinFinaleUndMannschaftsgruppen() {
        assertTrue(ifaa.finale(runde(FELD), Wettbewerb.EINZEL).isEmpty());
        assertFalse(runde(FELD).finaleMoeglich());
        String erw = ifaa.mannschaftsgruppe(runde(FELD), k(BB_R, ERWACHSENE, Geschlecht.MAENNLICH), true);
        assertEquals(erw, ifaa.mannschaftsgruppe(runde(FELD), k(BB_R, SENIOREN, Geschlecht.MAENNLICH), true));
        assertFalse(erw.equals(ifaa.mannschaftsgruppe(runde(FELD), k(BB_R, JUNIOREN, Geschlecht.MAENNLICH), true)));
        assertFalse(erw.equals(ifaa.mannschaftsgruppe(runde(FELD), k(BB_R, ERWACHSENE, Geschlecht.WEIBLICH), true)));
    }

    /** DFBV 7.1.3: Mixed Mannschaft, Multiplikator auf zwei Stellen gerundet (1,12). */
    @Test
    void mixedMannschaftMultiplikator() {
        // Beste Klasse Mittelwert 560, eigene 500: 560 / 500 = 1,12
        Map<String, BigDecimal> m = IfaaMixedmannschaft.multiplikatoren(Map.of(
                "11", List.of(570, 565, 560, 555, 550, 400),
                "41", List.of(510, 505, 500, 495, 490)));
        assertEquals(new BigDecimal("1.00"), m.get("11"));
        assertEquals(new BigDecimal("1.12"), m.get("41"));
        // 1,1196 wird zu 1,12 gerundet
        Map<String, BigDecimal> r = IfaaMixedmannschaft.multiplikatoren(Map.of("a", List.of(5598), "b", List.of(5000)));
        assertEquals(new BigDecimal("1.12"), r.get("a").equals(BigDecimal.ONE.setScale(2)) ? r.get("b") : r.get("a"));
        assertEquals(new BigDecimal("560.00"), IfaaMixedmannschaft.gewichtet(500, new BigDecimal("1.12")));

        var gut = List.of(new IfaaMixedmannschaft.Mitglied(FU, ERWACHSENE, "11"),
                new IfaaMixedmannschaft.Mitglied(BB_R, ERWACHSENE, "41"),
                new IfaaMixedmannschaft.Mitglied(LB, SENIOREN, "0C"),
                new IfaaMixedmannschaft.Mitglied(LB, ERWACHSENE, "02"),
                new IfaaMixedmannschaft.Mitglied(FU, JUNGE_ERWACHSENE, "13"));
        assertTrue(IfaaMixedmannschaft.pruefe(gut).isEmpty());
        var nurOhneVisier = List.of(new IfaaMixedmannschaft.Mitglied(BB_R, ERWACHSENE, "41"),
                new IfaaMixedmannschaft.Mitglied(BB_C, ERWACHSENE, "51"),
                new IfaaMixedmannschaft.Mitglied(LB, ERWACHSENE, "01"),
                new IfaaMixedmannschaft.Mitglied(LB, ERWACHSENE, "01"),
                new IfaaMixedmannschaft.Mitglied(HB, JUNIOREN, "A5"));
        assertEquals(2, IfaaMixedmannschaft.pruefe(nurOhneVisier).size());
    }

    /** DFBV 2: Einzelstarter in Halle, Feld und Jagd nur mit Limit Meister, Schüler ausgenommen. */
    @Test
    void meistertitelNurMitLimit() {
        assertTrue(IfaaMeistertitel.medaille(HALLE, ERWACHSENE, 1, 1, 540, 550).isEmpty());
        assertEquals(IfaaMeistertitel.Medaille.GOLD, IfaaMeistertitel.medaille(HALLE, ERWACHSENE, 1, 1, 550, 550).orElseThrow());
        assertTrue(IfaaMeistertitel.medaille(HALLE, SCHUELER, 1, 1, 100, 550).isPresent());
        assertTrue(IfaaMeistertitel.medaille(DREI_PFEIL, ERWACHSENE, 1, 1, 100, 550).isPresent());
        assertEquals(IfaaMeistertitel.Medaille.SILBER, IfaaMeistertitel.medaille(FELD, ERWACHSENE, 2, 2, 100, 550).orElseThrow());
        assertTrue(IfaaMeistertitel.medaille(FELD, ERWACHSENE, 2, 3, 100, null).isEmpty());
    }
}
