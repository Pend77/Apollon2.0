package de.apollon.domain;

import de.apollon.domain.altdaten.Altabgleich;
import de.apollon.domain.altdaten.Altabgleich.Treffer;
import de.apollon.domain.altdaten.Altbestand;
import de.apollon.domain.altdaten.Altdatum;
import de.apollon.domain.altdaten.Altklasse;
import de.apollon.domain.altdaten.Altmeldung;
import de.apollon.domain.altdaten.Altperson;
import de.apollon.domain.altdaten.Altrekorde;
import de.apollon.domain.altdaten.Altturnier;
import de.apollon.domain.altdaten.Altvergleich;
import de.apollon.domain.altdaten.Altzeile;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.regelwerk.Klassenkennung;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Daten des alten Apollon deuten (14 M15, docs/15_Import_mdb.md). */
class AltdatenTest {

    private final List<Altmeldung> meldungen = new ArrayList<>();

    /** Zeile aus Paaren Spalte, Wert. */
    static Altzeile z(Object... paare) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i < paare.length; i += 2) m.put((String) paare[i], paare[i + 1] == null ? null : paare[i + 1].toString());
        return new Altzeile(m);
    }

    private static Klassenkennung kennung(int nr) {
        return Altklasse.zu(nr, null).orElseThrow().kennung();
    }

    private boolean gemeldet(String teil) {
        return meldungen.stream().anyMatch(m -> m.text().contains(teil));
    }

    @Test
    void klassenAusDerNummer() {
        assertEquals(new Klassenkennung("RECURVE", "HERREN", Geschlecht.MAENNLICH), kennung(10));
        assertEquals(new Klassenkennung("COMPOUND", "HERREN", Geschlecht.WEIBLICH), kennung(111));
        assertEquals(Altklasse.Art.MIXED, Altklasse.zu(840, null).orElseThrow().art());
        assertEquals(Geschlecht.GEMISCHT, kennung(840).geschlecht());
        // Umbenannte Klasse: nicht raten
        assertEquals(Optional.empty(), Altklasse.zu(10, "Compound Herren"));
        assertEquals(Optional.empty(), Altklasse.zu(999, "Para"));
        assertEquals(600, Altklasse.hoechstens(Turniertyp.HALLE, Altklasse.Art.EINZEL));
        assertEquals(1800, Altklasse.hoechstens(Turniertyp.HALLE, Altklasse.Art.MANNSCHAFT));
    }

    @Test
    void datumAusFreiemText() {
        assertEquals(Optional.of(LocalDate.of(2026, 3, 6)), Altdatum.tag("Freitag 06.03.2026 10:00 Uhr"));
        assertEquals(Optional.of(LocalTime.of(10, 0)), Altdatum.uhrzeit("Freitag 06.03.2026 10:00 Uhr"));
        assertEquals(Optional.of(LocalDate.of(2026, 3, 6)), Altdatum.tag("Berlin, 06. - 08. März 2026"));
        assertEquals(Optional.of(LocalDate.of(2023, 12, 10)), Altdatum.tag("08.-10.12.2023"));
        assertEquals(Optional.of(LocalDate.of(2021, 8, 1)), Altdatum.tag("30.07.-01.08.21"));
        assertEquals(Optional.of(LocalDate.of(2023, 10, 7)), Altdatum.tag("07,10,2023"));
        assertEquals(Optional.empty(), Altdatum.tag("31.02.2024"));
        assertEquals(Optional.empty(), Altdatum.tag("Berlin"));
    }

    private static Altzeile rekord(int kl, int ringe, String name, String datum, String ort) {
        return z("Turniertyp", "H", "Kl_nr", kl, "E_Ges", ringe, "E_Name", name, "E_Datum", datum, "E_Ort", ort, "M_Name", "neu", "M_Ges", 1);
    }

    @Test
    void rekordeWerdenGeprueftUndPlatzhalterGezaehlt() {
        Altbestand b = new Altbestand();
        b.ergaenze("Rekorde", List.of(
                rekord(10, 590, "Muster, Max", "05.03.2023", "Berlin"),
                rekord(11, 696, "Muster, Eva", "05.03.2023", "Berlin"),
                rekord(20, 560, "Beispiel, Karl", "24.06.2022", "Berlin"),
                rekord(111, 580, "Test, Anna", "Berlin", "05.03.2023"),
                rekord(10, 590, "Anders, Otto", "06.03.2023", "Berlin"),
                rekord(12, 999, "neu", null, null)));
        Altrekorde.Ergebnis e = Altrekorde.lies(b);
        assertEquals(5, e.rekorde().size());
        assertEquals(1, e.platzhalterEinzel());
        assertEquals(6, e.platzhalterMannschaft());

        assertNull(e.rekorde().get(0).frage());
        assertEquals(Turniertyp.FREILUFT, e.rekorde().get(1).runde());
        assertTrue(e.rekorde().get(1).frage().contains("höchstens 600"));
        assertTrue(e.rekorde().get(2).frage().contains("im Sommer"));
        assertEquals("Berlin", e.rekorde().get(3).ort());
        assertEquals(LocalDate.of(2023, 3, 5), e.rekorde().get(3).datum());
        assertTrue(e.rekorde().get(4).frage().contains("wie Rekord 1"));
    }

    @Test
    void namenOhneKommaWerdenNichtGeraten() {
        Altbestand b = new Altbestand();
        b.ergaenze("NamenTabelle", List.of(
                z("NameT", "Muster, Max", "KlasseT", 10, "Pass_NrT", "12345", "VereinT", "SV Test", "VereinsNrVT", "2004.0", "Geb_datumT", "1990-05-01"),
                z("NameT", "Beispiel, Eva", "KlasseT", 11, "Pass_NrT", "6,050783010415"),
                z("NameT", "Karl Heinz Test", "KlasseT", 10),
                z("NameT", "Para, Paul", "KlasseT", 950)));
        var n = Altperson.lies(b, Map.of(), meldungen);
        assertEquals(2, n.personen().size());
        assertEquals(List.of("Karl Heinz Test"), n.ohneKomma());
        assertEquals("2004", n.personen().get(0).vereinsnummer());
        assertNull(n.personen().get(1).passnummer());
        assertTrue(gemeldet("beschädigt"));
        assertTrue(gemeldet("Para, Paul"));

        var ergaenzt = Altperson.lies(b, Map.of("Karl Heinz Test", "Test, Karl Heinz"), new ArrayList<>());
        assertEquals("Karl Heinz", ergaenzt.personen().get(2).vorname());
        assertTrue(ergaenzt.ohneKomma().isEmpty());
    }

    private static Altzeile starter(String nr, String name, int klasse, int r1, int z1, int n1, int r2, int z2, int n2, double gleich) {
        return z("Start_Nr", nr, "Name", name, "Klasse", klasse, "Verein", "SV Test", "Land", "BL", "Ring1", r1, "Zehn1", z1, "Neun1", n1,
                "Ring2", r2, "Zehn2", z2, "Neun2", n2, "GesSum", r1 + r2, "ZehnG", z1 + z2, "NeunG", n1 + n2, "Gleich", gleich);
    }

    private static Altbestand turnier(String typ) {
        Altbestand b = new Altbestand();
        b.ergaenze("Turnier_Typ", List.of(z("Turnier_typ", typ, "Anz_durchgang", 2)));
        b.ergaenze("TitelG", List.of(z("Titel_1", "SCHÜTZENBUND", "Titel_2", "Landesmeisterschaft Bogen", "Titel_4", "Berlin, 06. - 08. März 2026")));
        b.ergaenze("Startzeit_durch", List.of(z("Gruppe", 1, "Startzeit_d", "Freitag 06.03.2026 10:00 Uhr"), z("Gruppe", 2, "Startzeit_d", "Samstag")));
        return b;
    }

    @Test
    void turnierMitErgebnissenUndMannschaft() {
        Altbestand b = turnier("H");
        b.ergaenze("eGruppe1", List.of(
                starter("01A", "Muster, Max", 10, 290, 20, 10, 280, 15, 10, 0),
                starter("01B", "Beispiel, Karl", 10, 285, 18, 9, 285, 18, 9, 0),
                starter("01C", "Test, Otto", 10, 200, 1, 1, 200, 1, 1, 0),
                starter("01D", "Fehlt, Fritz", 10, 0, 0, 0, 0, 0, 0, 0),
                z("Start_Nr", "02A")));
        b.ergaenze("Einzel_Zusatz", List.of(z("Gruppe", 1, "Start_Nr", "1A", "Geb_Datum", "1990-05-01", "Pass_Nr", "4711", "Einzel_nein", "X", "Quali_Einzel", 555)));
        b.ergaenze("mGruppe1", List.of(z("Mannschaft", "SV Test 1", "Mklasse", 601, "Start_Nr1", "01A", "Start_Nr2", "01B", "Start_Nr3", "01C", "MGesSum", 1540)));
        b.ergaenze("MannschaftsTabelle", List.of(z("Mannschaft", "SV Test 1", "Mklasse", 601, "Start_Nr1", "01A", "Start_Nr2", "01B", "Start_Nr3", "01C", "Gruppe1", 1, "Gruppe2", 1, "Gruppe3", 1, "MGesSum", 1540)));
        Altturnier t = Altturnier.lies(b, Turniertyp.HALLE, Map.of(), meldungen);

        assertNull(t.hindernis());
        assertEquals("Landesmeisterschaft Bogen 2026", t.vorschlag().name());
        assertEquals("Berlin", t.vorschlag().ort());
        assertEquals(LocalDate.of(2026, 3, 6), t.vorschlag().datum());
        assertEquals(Ebene.LAND, t.vorschlag().ebene());
        assertEquals(4, t.starter().size());
        var max = t.starter().get(0);
        assertEquals(1, max.scheibe());
        assertEquals('A', max.position());
        assertEquals("4711", max.person().passnummer());
        assertTrue(max.verzicht());
        assertEquals(555, max.vorleistung());
        assertFalse(t.starter().get(3).angetreten());
        assertTrue(gemeldet("Fehlt, Fritz"));

        assertEquals(1, t.teams().size(), "geladene Tabelle zählt nicht doppelt");
        assertTrue(Altabgleich.mannschaften(t.teams()).isEmpty());

        var plaetze = Altvergleich.vergleiche(Turniertyp.HALLE, t.starter()).values().iterator().next();
        assertTrue(plaetze.stream().allMatch(Altvergleich.Platz::gleich));
        // 570 gleich, 36 Zehner vor 35
        assertEquals("Beispiel", plaetze.get(0).starter().person().nachname());
        assertNull(plaetze.get(3).platzNeu());
    }

    /** Handbuch 11: Im Freien stehen im alten Apollon zuerst die X, dann die 10er. Apollon Neu zählt 10er mit X, dann X. */
    @Test
    void freiluftTauschtDieZaehler() {
        Altbestand b = turnier("F");
        b.ergaenze("eGruppe1", List.of(starter("01A", "Muster, Max", 10, 300, 5, 12, 300, 4, 10, 0)));
        assertEquals(new Ergebnis(600, 22, 9), Altturnier.lies(b, Turniertyp.FREILUFT, Map.of(), meldungen).starter().get(0).summe());
        b.ergaenze("eGruppe1", List.of(starter("01B", "Beispiel, Karl", 10, 300, 9, 2, 300, 4, 10, 0)));
        assertEquals(new Ergebnis(600, 31, 9), Altturnier.lies(b, Turniertyp.FREILUFT, Map.of(), meldungen).starter().get(0).summe());
        assertTrue(gemeldet("ohne die X"));
    }

    @Test
    void dreiDVerliertDieAchter() {
        Altbestand b = turnier("D");
        b.ergaenze("eGruppe1", List.of(starter("01A", "Muster, Max", 10, 200, 5, 7, 200, 4, 6, 0)));
        assertEquals(new Ergebnis(400, 9, 0), Altturnier.lies(b, Turniertyp.DREI_D, Map.of(), meldungen).starter().get(0).summe());
        assertTrue(gemeldet("13 Achter"));
    }

    @Test
    void stechenErklaertAnderePlaetze() {
        Altbestand b = turnier("H");
        b.ergaenze("eGruppe1", List.of(
                starter("01A", "Muster, Max", 10, 290, 20, 10, 280, 15, 10, 2),
                starter("01B", "Beispiel, Karl", 10, 285, 18, 9, 285, 18, 9, 1)));
        Altturnier t = Altturnier.lies(b, Turniertyp.HALLE, Map.of(), meldungen);
        var plaetze = Altvergleich.vergleiche(Turniertyp.HALLE, t.starter()).values().iterator().next();
        assertEquals(1, plaetze.get(0).platzNeu());
        assertEquals(2, plaetze.get(0).platzAlt());
        assertTrue(plaetze.get(0).grund().contains("Stechen oder Los"));
    }

    @Test
    void unpassendesKommtInDenBericht() {
        Altbestand b = turnier("H");
        b.ergaenze("eGruppe1", List.of(
                starter("01A", "Muster, Max", 10, 290, 20, 10, 280, 15, 10, 0),
                starter("01A", "Doppelt, Dora", 11, 1, 0, 0, 1, 0, 0, 0),
                starter("??", "Ohne, Platz", 10, 1, 0, 0, 1, 0, 0, 0),
                starter("01B", "Para, Paul", 950, 1, 0, 0, 1, 0, 0, 0),
                starter("01C", "Karl Heinz", 10, 1, 0, 0, 1, 0, 0, 0)));
        b.ergaenze("mGruppe1", List.of(z("Mannschaft", "SV Test 1", "Mklasse", 601, "Start_Nr1", "01A", "Start_Nr2", "01C", "Teiln2", "Karl Heinz", "MGesSum", 570)));
        Altturnier t = Altturnier.lies(b, Turniertyp.HALLE, Map.of(), meldungen);
        assertEquals(1, t.starter().size());
        assertEquals(List.of("Karl Heinz"), t.ohneKomma());
        assertTrue(t.teams().isEmpty());
        for (String s : List.of("doppelt belegt", "Startnummer ist nicht lesbar", "Para, Paul", "Nicht alle Schützen kommen mit")) assertTrue(gemeldet(s), s);
    }

    @Test
    void zuVieleDurchgaengeSindEinHindernis() {
        Altbestand b = new Altbestand();
        b.ergaenze("Turnier_Typ", List.of(z("Turnier_typ", "H", "Anz_durchgang", 4)));
        b.ergaenze("eGruppe1", List.of(starter("01A", "Muster, Max", 10, 290, 20, 10, 280, 15, 10, 0)));
        assertNotNull(Altturnier.lies(b, Turniertyp.HALLE, Map.of(), meldungen).hindernis());
        assertNull(Altturnier.lies(b, Turniertyp.FREILUFT, Map.of(), meldungen).hindernis());
        assertNull(Altturnier.lies(new Altbestand(), Turniertyp.HALLE, Map.of(), meldungen));
    }

    private static Altperson p(String nach, String geb, String pass, String verein) {
        return new Altperson("Max", nach, Geschlecht.MAENNLICH, "RECURVE", geb == null ? null : LocalDate.parse(geb), pass, verein, null, null);
    }

    @Test
    void gleichePerson() {
        assertEquals(Treffer.GLEICH, Altabgleich.person(p("Muster", null, "1", "A"), p("MUSTER", "1990-01-01", "1", "B")));
        // Gleicher Pass, anderer Name: Tippfehler oder beschädigter Pass, nie still zusammenlegen
        assertEquals(Treffer.NEIN, Altabgleich.person(p("Muster", null, "1", "A"), p("Meier", null, "1", "A")));
        assertEquals(Treffer.GLEICH, Altabgleich.person(p("Muster", "1990-01-01", "1", "A"), p("Muster", "1990-01-01", "2", "B")));
        assertEquals(Treffer.NUR_NAME, Altabgleich.person(p("Muster", "1990-01-01", null, "A"), p("Muster", "1960-01-01", null, "A")));
        assertEquals(Treffer.VIELLEICHT, Altabgleich.person(p("Muster", "1990-01-01", null, "SV Test e. V."), p("Muster", null, null, "SV Test")));
        assertEquals(Treffer.GLEICH, Altabgleich.person(p("Muster", null, null, "A"), p("Muster", null, null, "A")));
        assertEquals(Treffer.NUR_NAME, Altabgleich.person(p("Muster", null, null, "A"), p("Muster", null, null, "B")));
        Altperson z = Altabgleich.zusammen(p("Muster", null, "1", "A"), p("Muster", "1990-01-01", null, "A"));
        assertEquals("1", z.passnummer());
        assertEquals(LocalDate.of(1990, 1, 1), z.geburtsdatum());
    }
}
