package de.apollon.server.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 14 Aufgabe M10: Alle Drucksachen als PDF und als Paket. Der Text wird aus dem PDF zurückgelesen. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:drucksachen;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class DrucksachenPdfTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    TestTurnier t;

    @BeforeEach
    void turnier() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Landesmeisterschaft","typ":"HALLE","datum":"2027-01-16","ort":"Hamm","distanzen":2,"meisterschaft":true,"ebene":"LAND",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}],
                 "meisterschaftsdaten":{"startgeld":12.5,"startgeldMannschaft":20,"einladung":"Wir freuen uns auf euch.",
                   "bankverbindung":"IBAN DE00 1234","startkarte":"Bitte mitbringen"}}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;Ärmel;BSC Köln;R;m;01.01.1980
                Bert;Becker;BSC Köln;R;m;01.01.1980
                Carl;Conrad;BSC Köln;R;m;01.01.1980
                Dirk;Dorn;SV Süd;R;m;01.01.1980
                """);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(t.basis + "/mannschaften")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"name\":\"BSC Köln I\",\"teilnehmer\":["
                        + t.ids.get("Anton") + "," + t.ids.get("Bert") + "," + t.ids.get("Carl") + "]}")).andExpect(status().isCreated());
        jdbc.update("UPDATE verein SET vereinsnummer = NULL, landesverband = NULL");
        jdbc.update("UPDATE verein SET vereinsnummer = '3124', landesverband = 'RH' WHERE name = 'BSC Köln'");
    }

    @Test
    void listenNennenAlleTeilnehmer() throws Exception {
        for (String dok : List.of("STARTLISTE", "ALPHABETISCH", "VEREINSLISTE", "VERBANDSLISTE", "STARTKARTEN", "EINLADUNG",
                "STARTGELD", "ABRECHNUNG", "SCHIESSZETTEL")) {
            String text = String.join("\n", seiten(dok, ""));
            for (String name : List.of("Ärmel", "Becker", "Conrad", "Dorn")) assertTrue(text.contains(name), dok + ": " + text);
        }
        assertTrue(seiten("MANNSCHAFTEN", "").get(0).contains("BSC Köln I"));
        assertTrue(seiten("STARTLISTE", "").get(0).contains("Samstag, 16.01.2027"));
        List<String> alphabetisch = seiten("ALPHABETISCH", "");
        assertTrue(alphabetisch.get(0).indexOf("Ärmel") < alphabetisch.get(0).indexOf("Becker"), "Ä steht bei A");
    }

    /** Je Verein und je Landesverband ein eigenes Blatt, ohne Landesverband am Ende. */
    @Test
    void eigeneBlaetterJeVereinUndVerband() throws Exception {
        List<String> vereine = seiten("VEREINSLISTE", "");
        assertEquals(2, vereine.size());
        assertTrue(vereine.get(0).contains("BSC Köln") && !vereine.get(0).contains("Dorn"));
        List<String> verbaende = seiten("VERBANDSLISTE", "");
        assertEquals(2, verbaende.size());
        assertTrue(verbaende.get(0).contains("(RH)") && verbaende.get(0).contains("3124"), verbaende.get(0));
        assertTrue(verbaende.get(1).contains("Ohne Landesverband") && verbaende.get(1).contains("Dorn"), verbaende.get(1));
        String einladung = seiten("EINLADUNG", "").get(0);
        assertTrue(einladung.contains("Wir freuen uns auf euch.") && einladung.contains("IBAN DE00 1234"), einladung);
        assertTrue(einladung.contains("Je Mannschaft 20,00 €"), einladung);
    }

    /** Drei Schützen zu 12,50 und eine Mannschaft zu 20 Euro. */
    @Test
    void startgeldMitMannschaften() throws Exception {
        for (String dok : List.of("STARTGELD", "ABRECHNUNG")) {
            List<String> s = seiten(dok, "");
            assertTrue(s.get(0).contains("57,50 €"), s.get(0));
            assertTrue(s.get(1).contains("12,50 €") && !s.get(1).contains("20,00 €"), s.get(1));
        }
    }

    /** Zwei Durchgänge auf einer Scheibe, auf Papier je zwei Exemplare für die Schreiber AB und CD. */
    @Test
    void schiesszettelJeScheibeUndDurchgang() throws Exception {
        List<String> einmal = seiten("SCHIESSZETTEL", "?papier=false");
        List<String> papier = seiten("SCHIESSZETTEL", "?papier=true");
        assertEquals(einmal.size() * 2, papier.size());
        long scheiben = jdbc.queryForObject("SELECT COUNT(DISTINCT scheibe) FROM teilnehmer WHERE klasse_id IN "
                + "(SELECT id FROM klasse WHERE turnier_id = ?)", Long.class, Long.valueOf(t.basis.substring(t.basis.lastIndexOf('/') + 1)));
        assertEquals(scheiben * 2, einmal.size(), "ein Blatt je Scheibe und Durchgang, nichts rutscht auf ein zweites");
        assertTrue(papier.get(0).contains("Schreiber AB") && papier.get(1).contains("Schreiber CD"), papier.get(0));
        assertTrue(einmal.get(0).contains("Unterschrift Schütze") && einmal.get(0).contains("Unterschrift Schreiber"), einmal.get(0));
    }

    @Test
    void qrCodesFuehrenZurScheibe() throws Exception {
        String text = String.join("\n", seiten("QRCODES", "?adresse=http://192.168.178.20:8080"));
        assertTrue(text.contains("/eingabe/" + t.basis.substring(t.basis.lastIndexOf('/') + 1) + "/1/1"), text);
    }

    /** Der Sieger wird zuletzt vorgelesen. */
    @Test
    void siegerehrungMitSiegerZuletzt() throws Exception {
        t.ergebnis("Anton", 1, 281, 20, 8);
        t.ergebnis("Anton", 2, 281, 20, 8);
        t.ergebnis("Bert", 1, 270, 12, 14);
        t.ergebnis("Bert", 2, 270, 12, 14);
        t.ergebnis("Dirk", 1, 250, 9, 9);
        t.ergebnis("Dirk", 2, 250, 9, 9);
        String text = seiten("SIEGEREHRUNG", "?bis=2").get(0);
        assertTrue(text.contains("Bert Becker") && text.indexOf("Bert Becker") < text.indexOf("Anton Ärmel"), text);
        assertFalse(text.contains("Dirk Dorn"), text);
    }

    /** Dateinamen wie im alten Apollon, ohne Vereinsnummer mit dem Namen des Vereins. */
    @Test
    void paketMitDateienJeVerein() throws Exception {
        byte[] zip = mvc.perform(get(t.basis + "/druckpaket")).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString(".zip")))
                .andReturn().getResponse().getContentAsByteArray();
        Map<String, byte[]> dateien = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip), StandardCharsets.UTF_8)) {
            for (var e = in.getNextEntry(); e != null; e = in.getNextEntry()) dateien.put(e.getName(), in.readAllBytes());
        }
        assertTrue(dateien.keySet().containsAll(List.of("Startliste_gesamt.pdf", "Schiesszettel.pdf", "Auflagenplan.pdf", "QR-Codes.pdf",
                "Startkarten/RH_3124_startkarte.pdf", "Startkarten/SV Süd_startkarte.pdf", "Vereinseinladung/RH_3124_vereinseinladung.pdf",
                "Verbandsliste/RH_verbandsliste.pdf", "Verbandsliste/ohne Landesverband_verbandsliste.pdf",
                "Landstartgeld/RH_Landstartgeld.pdf")), dateien.keySet().toString());
        String karte = String.join("", lies(dateien.get("Startkarten/RH_3124_startkarte.pdf")));
        assertTrue(karte.contains("Anton Ärmel") && !karte.contains("Dorn"), karte);
    }

    @Test
    void ampelNenntDieNamen() throws Exception {
        mvc.perform(get(t.basis + "/druck"))
                .andExpect(jsonPath("$.luecken[?(@.text=='Vereine ohne Landesverband')].namen[*]", contains("SV Süd")))
                .andExpect(jsonPath("$.luecken[*].text", hasItems("Keine Passnummer eingetragen", "Vereine ohne Vereinsnummer")));
    }

    /** Startgeld je Mannschaft geht mit „wie letztes Jahr“ mit. */
    @Test
    void startgeldJeMannschaftInDerVorbelegung() throws Exception {
        String id = t.basis.substring(t.basis.lastIndexOf('/') + 1);
        mvc.perform(get("/api/vorlagen/vorbelegung").param("quelle", "turnier:" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.startgeldMannschaft").value(20));
    }

    /** Ohne Meisterschaft gibt es keine Unterlagen für Verbände. */
    @Test
    void ohneMeisterschaftKeineVerbandslisteImPaket() throws Exception {
        TestTurnier v = TestTurnier.mit(mvc, """
                {"name":"Vereinsturnier","typ":"HALLE","datum":"2027-01-16","distanzen":1,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Emil;Ernst;BSC Köln;R;m;01.01.1980
                """);
        mvc.perform(get(v.basis + "/druck")).andExpect(jsonPath("$.dokumente[?(@.schluessel=='VERBANDSLISTE')]").isEmpty())
                .andExpect(jsonPath("$.luecken").isEmpty());
    }

    private List<String> seiten(String dokument, String parameter) throws Exception {
        return lies(mvc.perform(get(t.basis + "/pdf/" + dokument + parameter)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
    }

    private static List<String> lies(byte[] pdf) throws Exception {
        PdfReader r = new PdfReader(pdf);
        PdfTextExtractor x = new PdfTextExtractor(r);
        List<String> out = new java.util.ArrayList<>();
        for (int i = 1; i <= r.getNumberOfPages(); i++) out.add(x.getTextFromPage(i));
        return out;
    }
}
