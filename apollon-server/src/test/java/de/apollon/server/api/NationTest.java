package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe C5: Landesflaggen bei internationalen Turnieren. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:nation;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/nation"})
@AutoConfigureMockMvc
class NationTest {

    @Autowired
    MockMvc mvc;

    private TestTurnier turnier(String name, boolean international) throws Exception {
        return TestTurnier.mit(mvc, """
                {"name":"%s","typ":"HALLE","datum":"2026-12-12","international":%s,
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"HERREN","geschlecht":"MAENNLICH"}]}
                """.formatted(name, international), """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum;Nation
                Anton;Adler;Recurve;m;01.01.1990;aut
                Bruno;Berg;Recurve;m;01.01.1990;CH
                """);
    }

    /** Monitor liefert die Nation nur bei internationalem Turnier. */
    @Test
    void monitorLiefertNationNurInternational() throws Exception {
        TestTurnier international = turnier("International", true);
        String m = international.json(international.basis + "/monitor");
        assertEquals(List.of("AUT", "SUI"), JsonPath.read(m, "$.vorlauf[*].nation"));
        assertEquals(List.of("at", "ch"), JsonPath.read(m, "$.vorlauf[*].flagge"));
        international.ergebnis("Anton", 1, 250, 10, 5);
        assertEquals("AUT", JsonPath.read(international.json(international.basis + "/monitor"), "$.klassen[0].zeilen[0].nation"));
        mvc.perform(get(international.basis + "/druck")).andExpect(jsonPath("$.turnier.international").value(true))
                .andExpect(jsonPath("$.teilnehmer[0].nation").exists());

        TestTurnier national = turnier("National", false);
        String n = national.json(national.basis + "/monitor");
        List<Object> nationen = JsonPath.read(n, "$.vorlauf[*].nation");
        nationen.forEach(x -> assertNull(x));
        // das Land bleibt am Schützen gespeichert, auch wenn es hier nicht gezeigt wird
        assertEquals(List.of("AUT", "SUI"), JsonPath.read(national.json(national.basis + "/teilnehmer"), "$.teilnehmer[*].nation"));
    }

    /** W2 nimmt das Kürzel nach IOC oder ISO, ein unbekanntes Kürzel wird mit einer Frage abgewiesen. */
    @Test
    void landInW2Aendern() throws Exception {
        TestTurnier t = turnier("Aendern", true);
        long id = t.ids.get("Anton");
        mvc.perform(put(t.basis + "/teilnehmer/" + id).contentType(MediaType.APPLICATION_JSON).content("{\"nation\":\"de\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nation").value("GER")).andExpect(jsonPath("$.flagge").value("de"));
        mvc.perform(put(t.basis + "/teilnehmer/" + id).contentType(MediaType.APPLICATION_JSON).content("{\"nation\":\"XYZ\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("Welches Land")));
        String alle = mvc.perform(get("/api/nationen")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals("Ägypten", JsonPath.read(alle, "$[0].name"));
    }

    /** Ergebnisliste als PDF: Spalte Land mit Kürzel, die Flagge als Vektor (rote Streifen Österreichs). */
    @Test
    void ergebnislisteAlsPdfMitFlagge() throws Exception {
        TestTurnier t = turnier("Pdf", true);
        t.ergebnis("Anton", 1, 250, 10, 5);
        t.ergebnis("Bruno", 1, 240, 8, 5);
        byte[] pdf = mvc.perform(get(t.basis + "/pdf/ERGEBNISLISTE")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        org.openpdf.text.pdf.PdfReader reader = new org.openpdf.text.pdf.PdfReader(pdf);
        String text = new org.openpdf.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1);
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("Land") && text.contains("AUT") && text.contains("SUI"), text);
        String inhalt = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
        // Rot Österreichs C8102E als Füllfarbe
        org.junit.jupiter.api.Assertions.assertTrue(inhalt.contains("0.78431 0.06275 0.18039 rg"), "Flagge fehlt");
    }
}
