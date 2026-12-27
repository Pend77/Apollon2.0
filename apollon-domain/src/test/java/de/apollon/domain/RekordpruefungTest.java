package de.apollon.domain;

import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.rekord.Rekord;
import de.apollon.domain.rekord.Rekordebene;
import de.apollon.domain.rekord.Rekordpruefung;
import de.apollon.domain.rekord.Rekordpruefung.Leistung;
import de.apollon.domain.rekord.Rekordpruefung.Markierung;
import de.apollon.domain.rekord.Rekordpruefung.Wertung;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rekorde automatisch markieren (07 Aufgabe F2, SpO 0.14, 04_Offene_Fragen Nr. 28). */
class RekordpruefungTest {

    private static final LocalDate TAG = LocalDate.of(2027, 1, 16);
    private static final Klassenkennung RH = new Klassenkennung("RECURVE", "HERREN", Geschlecht.MAENNLICH);
    private static final Klassenkennung RJ = new Klassenkennung("RECURVE", "JUNIOREN", Geschlecht.MAENNLICH);

    private static long naechsteId = 1;

    private static Rekord rekord(Rekordebene ebene, String gebiet, Klassenkennung k, boolean mannschaft, int ringe, LocalDate datum) {
        return new Rekord(naechsteId++, Regelwerk.DSB, "HALLE", 2, k, mannschaft, ebene, gebiet, ringe, "Alt", null, null, datum, null);
    }

    private static Rekord lr(Klassenkennung k, int ringe) {
        return rekord(Rekordebene.LAND, "Westfalen", k, false, ringe, LocalDate.of(2020, 1, 1));
    }

    private static Rekordpruefung.Turnier turnier(Ebene ebene, boolean gleichstand, Wertung... weitere) {
        List<Wertung> w = new java.util.ArrayList<>(List.of(new Wertung(Rekordebene.LAND, "Westfalen", gleichstand)));
        w.addAll(List.of(weitere));
        return new Rekordpruefung.Turnier(Regelwerk.DSB, Regelwerk.DSB.definition().runde("HALLE"), TAG, ebene,
                ebene != null, false, w);
    }

    private static Leistung einzel(Klassenkennung k, int ringe) {
        return new Leistung(k, false, 2, ringe, "BSC", true);
    }

    /** Landesrekord 580, Ergebnis 581 ergibt LR. */
    @Test
    void einRingMehrIstLandesrekord() {
        List<Markierung> m = Rekordpruefung.pruefe(turnier(null, false), einzel(RH, 581), List.of(lr(RH, 580)));
        assertEquals(1, m.size());
        assertEquals("LR", Rekordpruefung.text(m));
        assertEquals(580, m.get(0).bisher().ringe());
        assertTrue(Rekordpruefung.pruefe(turnier(null, false), einzel(RH, 579), List.of(lr(RH, 580))).isEmpty());
    }

    /** Drei über dem alten Rekord: Nur das beste Ergebnis trägt ihn, bei gleichen Ringen alle Besten (04 Nr. 82). */
    @Test
    void nurDasBesteErgebnisTraegtDenRekord() {
        List<Rekord> stamm = List.of(lr(RH, 580), lr(RJ, 560));
        var t = turnier(null, false);
        var a = Rekordpruefung.pruefe(t, einzel(RH, 585), stamm);
        var b = Rekordpruefung.pruefe(t, einzel(RH, 583), stamm);
        var c = Rekordpruefung.pruefe(t, einzel(RJ, 582), stamm);
        var beste = Rekordpruefung.beste(List.of(new Rekordpruefung.Fund(a, 585), new Rekordpruefung.Fund(b, 583),
                new Rekordpruefung.Fund(c, 582)));
        assertEquals("LR", Rekordpruefung.text(Rekordpruefung.nurBeste(a, 585, beste)));
        assertTrue(Rekordpruefung.nurBeste(b, 583, beste).isEmpty());
        // Der Junior verliert nur den Rekord der Herren, seinen eigenen behält er
        assertEquals("LR", Rekordpruefung.text(Rekordpruefung.nurBeste(c, 582, beste)));
        var gleich = Rekordpruefung.beste(List.of(new Rekordpruefung.Fund(a, 585), new Rekordpruefung.Fund(a, 585)));
        assertEquals(1, Rekordpruefung.nurBeste(a, 585, gleich).size());
    }

    /** Ergebnis 580 bei Rekord 580 nur, wenn für die Ebene Gleichstand eingestellt ist. */
    @Test
    void gleichstandNurWennEingestellt() {
        assertTrue(Rekordpruefung.pruefe(turnier(null, false), einzel(RH, 580), List.of(lr(RH, 580))).isEmpty());
        List<Markierung> m = Rekordpruefung.pruefe(turnier(null, true), einzel(RH, 580), List.of(lr(RH, 580)));
        assertEquals(1, m.size());
        assertTrue(m.get(0).gleichstand());
    }

    /** Ein Junior schlägt den Herrenrekord und bekommt die Markierung der Herren (SpO 0.14). */
    @Test
    void juniorSchlaegtHerrenrekord() {
        List<Rekord> stamm = List.of(lr(RJ, 590), lr(RH, 575));
        List<Markierung> m = Rekordpruefung.pruefe(turnier(null, false), einzel(RJ, 580), stamm);
        assertEquals(1, m.size());
        assertEquals(RH, m.get(0).andereKlasse());
        assertEquals("LR (Herren)", Rekordpruefung.text(m));
        // Ein Herr kann keinen Juniorenrekord aufstellen
        assertTrue(Rekordpruefung.pruefe(turnier(null, false), einzel(RH, 595), List.of(lr(RJ, 590))).isEmpty());
        // Beide Rekorde zugleich, die eigene Klasse zuerst
        assertEquals("LR LR (Herren)", Rekordpruefung.text(
                Rekordpruefung.pruefe(turnier(null, false), einzel(RJ, 591), stamm)));
    }

    /** Deutsche Rekorde nur bei der DM (SpO 0.14). Mehrere Ebenen zugleich, die höchste zuerst. */
    @Test
    void deutscherRekordNurBeiDerDm() {
        Wertung dr = new Wertung(Rekordebene.DEUTSCH, null, false);
        List<Rekord> stamm = List.of(lr(RH, 580), rekord(Rekordebene.DEUTSCH, null, RH, false, 585, LocalDate.of(2019, 3, 1)));
        assertEquals("LR", Rekordpruefung.text(Rekordpruefung.pruefe(turnier(Ebene.LAND, false, dr), einzel(RH, 590), stamm)));
        assertEquals("DR LR", Rekordpruefung.text(Rekordpruefung.pruefe(turnier(Ebene.DEUTSCH, false, dr), einzel(RH, 590), stamm)));
    }

    /** Zwischenstände, andere Gebiete, spätere Rekorde und Vereinsrekorde anderer Vereine zählen nicht. */
    @Test
    void wasNichtZaehlt() {
        assertTrue(Rekordpruefung.pruefe(turnier(null, false), new Leistung(RH, false, 2, 600, "BSC", false),
                List.of(lr(RH, 580))).isEmpty());
        assertTrue(Rekordpruefung.pruefe(turnier(null, false), einzel(RH, 600),
                List.of(rekord(Rekordebene.LAND, "Hessen", RH, false, 580, LocalDate.of(2020, 1, 1)))).isEmpty());
        // Ohne Rekord im Stamm keine Markierung
        assertTrue(Rekordpruefung.pruefe(turnier(null, false), einzel(RH, 600), List.of()).isEmpty());
        // Ein Rekord nach dem Turniertag zählt nicht, der davor gilt
        List<Rekord> stamm = List.of(lr(RH, 570), rekord(Rekordebene.LAND, "Westfalen", RH, false, 590, TAG.plusDays(1)));
        assertEquals(570, Rekordpruefung.pruefe(turnier(null, false), einzel(RH, 580), stamm).get(0).bisher().ringe());
        // Vereinsrekord nur für den eigenen Verein
        Wertung vr = new Wertung(Rekordebene.VEREIN, "BSC Hamm", false);
        Rekord vereinsrekord = rekord(Rekordebene.VEREIN, "bsc hamm", RH, false, 500, LocalDate.of(2020, 1, 1));
        assertEquals("VR", Rekordpruefung.text(Rekordpruefung.pruefe(turnier(null, false, vr),
                new Leistung(RH, false, 2, 510, "BSC Hamm", true), List.of(vereinsrekord))));
        assertTrue(Rekordpruefung.pruefe(turnier(null, false, vr),
                new Leistung(RH, false, 2, 510, "SV Soest", true), List.of(vereinsrekord)).isEmpty());
        // Ein Rekord über 60 Pfeile gilt nicht für 30 Pfeile
        assertTrue(Rekordpruefung.pruefe(turnier(null, false), new Leistung(RH, false, 1, 590, "BSC", true),
                List.of(lr(RH, 580))).isEmpty());
    }

    /** Mannschaftsrekorde werden nur mit Mannschaftsrekorden verglichen. */
    @Test
    void mannschaftsrekord() {
        Rekord team = rekord(Rekordebene.LAND, "Westfalen", RH, true, 1700, LocalDate.of(2020, 1, 1));
        List<Markierung> m = Rekordpruefung.pruefe(turnier(null, false), new Leistung(RH, true, 2, 1701, "BSC", true),
                List.of(team, lr(RH, 580)));
        assertEquals(1, m.size());
        assertEquals(1700, m.get(0).bisher().ringe());
        assertNull(m.get(0).andereKlasse());
    }

    /** DBSV regelt keine Rekorde. IFAA nur bei Regional- und Deutschen Meisterschaften (DFBV 8.3). */
    @Test
    void regelwerkeOhneRekordeOderNurBeiMeisterschaften() {
        var dbsv = Regelwerk.DBSV.definition();
        assertTrue(!dbsv.rekordMoeglich(dbsv.runden().get(0), Ebene.DEUTSCH, true, false, Rekordebene.DEUTSCH));
        var ifaa = Regelwerk.IFAA.definition();
        var halle = ifaa.runde("HALLE");
        assertTrue(ifaa.rekordMoeglich(halle, Ebene.LAND, true, false, Rekordebene.LAND));
        assertTrue(!ifaa.rekordMoeglich(halle, Ebene.KREIS, true, false, Rekordebene.LAND));
        assertTrue(!ifaa.rekordMoeglich(halle, null, false, false, Rekordebene.LAND));
    }
}
