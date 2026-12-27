package de.apollon.domain;

import de.apollon.domain.ausschreibung.Ausschreibung;
import de.apollon.domain.ausschreibung.AusschreibungText;
import de.apollon.domain.ausschreibung.Ausschreibungsdaten;
import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.planung.Wettkampfvorgabe;
import de.apollon.domain.regelwerk.Regelwerk;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ausschreibung nach SpO 0.7.6.1 (11 L3). */
class AusschreibungTest {

    /** Kreismeisterschaft Halle mit allen Angaben, Klassen, Entfernungen und Auflagen aus dem DSB-Katalog. */
    static Ausschreibungsdaten kreismeisterschaftHalle(LocalDate meldeschluss) {
        var dsb = Regelwerk.DSB.definition();
        var runde = dsb.runde("HALLE");
        List<Ausschreibungsdaten.Klasse> klassen = new ArrayList<>();
        Object[][] auswahl = {
                {Bogenart.RECURVE, Altersklasse.HERREN, Geschlecht.MAENNLICH, 24, 16},
                {Bogenart.RECURVE, Altersklasse.HERREN, Geschlecht.WEIBLICH, 12, 8},
                {Bogenart.RECURVE, Altersklasse.MASTER, Geschlecht.MAENNLICH, 12, 0},
                {Bogenart.RECURVE, Altersklasse.JUNIOREN, Geschlecht.MAENNLICH, 8, 0},
                {Bogenart.RECURVE, Altersklasse.SCHUELER_A, Geschlecht.MAENNLICH, 8, 0},
                {Bogenart.COMPOUND, Altersklasse.HERREN, Geschlecht.MAENNLICH, 16, 16},
                {Bogenart.COMPOUND, Altersklasse.HERREN, Geschlecht.WEIBLICH, 8, 8},
                {Bogenart.BLANKBOGEN, Altersklasse.HERREN, Geschlecht.MAENNLICH, 12, 0},
        };
        for (Object[] z : auswahl) {
            Bogenart b = (Bogenart) z[0];
            Altersklasse ak = (Altersklasse) z[1];
            Geschlecht g = (Geschlecht) z[2];
            var w = Wettkampfvorgabe.fuer(Turniertyp.HALLE, b, ak, true);
            klassen.add(new Ausschreibungsdaten.Klasse(b.bezeichnung() + " " + ak.bezeichnung(g), w.entfernungMeter() + " m",
                    w.auflage().bezeichnung(), (Integer) z[3], null, (Integer) z[4]));
        }
        return new Ausschreibungsdaten("Kreismeisterschaft Halle 2027", "DSB", runde.name(), true, Ebene.KREIS,
                "BSC Hamm 1954 e. V.", "Am Sportplatz 1, 59063 Hamm", "Erika Muster, 02381 123456, sport@bsc-hamm.example",
                null, LocalDate.of(2027, 1, 16), "Hamm", "Sporthalle Nord, Nordstraße 5, 59065 Hamm",
                List.of(new Ausschreibungsdaten.Startgruppe(1, LocalDate.of(2027, 1, 16), LocalTime.of(9, 0),
                                List.of("Recurve", "Blankbogen")),
                        new Ausschreibungsdaten.Startgruppe(2, LocalDate.of(2027, 1, 17), LocalTime.of(13, 30),
                                List.of("Compound"))),
                2, 30, 3, dsb.schiesszeit(runde).orElse(null), klassen, 160, true, true,
                "Mannschaften nach SpO, je Verein und Klasse drei Schützen.", new BigDecimal("12.50"), null,
                dsb.einspruchsgebuehr().orElse(null), new BigDecimal("5"), meldeschluss,
                "per E-Mail an sport@bsc-hamm.example", "BSC Hamm, IBAN DE00 1234 5678 9012 3456 78",
                Ausschreibung.AUSZEICHNUNG_VORSCHLAG, null, "Bitte die Startkarte mitbringen.", dsb.regelverweis());
    }

    @Test
    void jederPunktDerSpoStehtImText() throws Exception {
        Ausschreibung a = Ausschreibung.baue(kreismeisterschaftHalle(LocalDate.of(2026, 12, 31)));
        String text = AusschreibungText.text(a);
        assertEquals(List.of(), a.offen());
        // 1 bis 9 aus SpO 0.7.6.1
        for (String s : List.of("BSC Hamm 1954 e. V.", "Am Sportplatz 1", "Alle Vereine des Kreises", "16.01.2027",
                "Sporthalle Nord", "2. Startgruppe: 17.01.2027, 13:30 Uhr (Compound)", "2 Durchgänge zu je 30 Pfeilen",
                "Je Passe 3 Pfeile", "3 Pfeile in 2 Minuten (SpO 6.4.3.1)", "Startgeld: 12,50 Euro",
                "Einspruchsgebühr: 50 Euro", "Ummeldegebühr: 5 Euro", "Meldeschluss: Donnerstag, 31.12.2026",
                "Der Meldeschluss ist bindend", "Urkunde", "Änderungen im Ablauf vor", "Sportordnung des Deutschen Schützenbundes",
                "160 Plätze in 2 Startgruppen", "Recurve Herren 24", "Recurve Herren (höchstens 16)", "Mannschaften nach SpO",
                "IBAN", "Bitte die Startkarte mitbringen.")) {
            assertTrue(text.contains(s), "fehlt: " + s + "\n" + text);
        }
        assertTrue(text.contains("\r\n"));
        assertFalse(text.contains(Ausschreibung.NOCH_OFFEN));
        // Beispiel zum Ansehen
        Path ziel = Path.of("target", "beispiel-ausschreibung.txt");
        Files.createDirectories(ziel.getParent());
        Files.write(ziel, AusschreibungText.datei(a));
    }

    /** Klassen mit gleicher Entfernung und Auflage stehen in einer Zeile. */
    @Test
    void gleicheEntfernungUndAuflageZusammen() {
        Ausschreibung a = Ausschreibung.baue(kreismeisterschaftHalle(LocalDate.of(2026, 12, 31)));
        List<String> wb = a.abschnitte().stream().filter(x -> x.ueberschrift().equals("Wettbewerbe und Klassen"))
                .findFirst().orElseThrow().zeilen();
        long mitRecurveHerren = wb.stream().filter(z -> z.contains("Recurve Herren")).count();
        assertEquals(1, mitRecurveHerren);
        assertTrue(wb.size() < 8, "zu viele Zeilen: " + wb);
    }

    @Test
    void fehlenderMeldeschlussIstNochOffen() {
        Ausschreibung a = Ausschreibung.baue(kreismeisterschaftHalle(null));
        assertEquals(List.of("Meldeschluss"), a.offen());
        assertTrue(AusschreibungText.text(a).contains("Meldeschluss: noch offen"));
    }

    @Test
    void dateiMitBomUndUmlauten() {
        byte[] d = AusschreibungText.datei(Ausschreibung.baue(kreismeisterschaftHalle(null)));
        assertEquals((byte) 0xEF, d[0]);
        assertEquals((byte) 0xBB, d[1]);
        assertEquals((byte) 0xBF, d[2]);
        assertTrue(new String(d, 3, d.length - 3, StandardCharsets.UTF_8).contains("Sportstätte"));
    }

    @Test
    void schiesszeitNurMitFundstelle() {
        var dsb = Regelwerk.DSB.definition();
        assertEquals("6 Pfeile in 4 Minuten (SpO 6.5.3.1)", dsb.schiesszeit(dsb.runde("FREILUFT")).orElseThrow().text());
        assertTrue(dsb.schiesszeit(dsb.runde("FELD")).isEmpty());
        var wa = Regelwerk.WA.definition();
        assertTrue(wa.schiesszeit(wa.runden().get(0)).isEmpty());
        assertTrue(wa.einspruchsgebuehr().isEmpty());
        assertEquals("Alle Vereine des Bezirks", Ausschreibung.angesprochenVorschlag(true, Ebene.BEZIRK));
        assertEquals("Alle interessierten Vereine", Ausschreibung.angesprochenVorschlag(false, null));
    }
}
