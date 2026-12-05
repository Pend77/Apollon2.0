package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe C1: Ansichten des Monitors, Vorlauf, Startzeit und Einstellungen aus Station 5. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:monitoransicht;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/monitoransicht"})
@AutoConfigureMockMvc
class MonitorAnsichtTest {

    @Autowired
    MockMvc mvc;

    private TestTurnier turnier() throws Exception {
        return TestTurnier.mit(mvc, """
                {"name":"Monitor","typ":"HALLE","datum":"2026-12-12",
                 "termine":[{"datum":"2026-12-12","uhrzeit":"10:00"}],
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Zacharias;Zander;Recurve;m;01.01.1990
                Anton;Adler;Recurve;m;01.01.1990
                """);
    }

    /** Ohne Ergebnis der Vorlauf mit Scheibenplan, alphabetisch, ab dem ersten Ergebnis die Ergebnisse. */
    @Test
    void vorlaufBisZumErstenErgebnis() throws Exception {
        TestTurnier t = turnier();
        String vorher = t.json(t.basis + "/monitor");
        assertEquals("VORLAUF", JsonPath.read(vorher, "$.ansicht"));
        assertEquals(List.of("Anton Adler", "Zacharias Zander"), JsonPath.read(vorher, "$.vorlauf[*].name"));
        assertEquals(1, (int) JsonPath.read(vorher, "$.vorlauf[0].scheibe"));
        assertEquals("2026-12-12T10:00:00", JsonPath.read(vorher, "$.startzeit"));
        assertNotNull(JsonPath.read(vorher, "$.serverzeit"));

        t.ergebnis("Anton", 1, 250, 10, 5);
        assertEquals("ERGEBNISSE", JsonPath.read(t.json(t.basis + "/monitor"), "$.ansicht"));
    }

    /** 07 C1.3: Das Büro legt die Ansicht fest und blendet eine Meldung ein. W3 ändert die Startzeit. */
    @Test
    void bueroLegtAnsichtUndMeldungFest() throws Exception {
        TestTurnier t = turnier();
        t.ergebnis("Anton", 1, 250, 10, 5);
        mvc.perform(put(t.basis + "/monitor/einstellung").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ansicht\":\"VORLAUF\",\"meldung\":\"Pause bis 14:30\",\"tempo\":60,\"naechsteStartgruppe\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.einstellung.ansicht").value("VORLAUF"))
                .andExpect(jsonPath("$.einstellung.tempo").value(60));
        String m = t.json(t.basis + "/monitor");
        assertEquals("VORLAUF", JsonPath.read(m, "$.ansicht"));
        assertEquals("Pause bis 14:30", JsonPath.read(m, "$.meldung"));

        mvc.perform(put(t.basis + "/scheibenplan/startgruppe/1/startzeit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"datum\":\"2026-12-12\",\"uhrzeit\":\"11:30\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durchgaenge[0].startzeit").value("2026-12-12T11:30:00"));
        assertEquals("2026-12-12T11:30:00", JsonPath.read(t.json(t.basis + "/monitor"), "$.startzeit"));

        // Zurück auf selbst wechseln: mit Ergebnis die Ergebnisse
        mvc.perform(put(t.basis + "/monitor/einstellung").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ansicht\":\"AUTOMATISCH\",\"meldung\":\"\",\"tempo\":40,\"naechsteStartgruppe\":false}"))
                .andExpect(jsonPath("$.einstellung.ansicht").value("AUTOMATISCH"));
        assertEquals("ERGEBNISSE", JsonPath.read(t.json(t.basis + "/monitor"), "$.ansicht"));
    }

    /** 04 Nr. 25: Server-Sent Events, der erste Stand kommt sofort. */
    @Test
    void stromSchicktSofortDenStand() throws Exception {
        TestTurnier t = turnier();
        MvcResult r = mvc.perform(get(t.basis + "/monitor/strom")).andExpect(request().asyncStarted()).andReturn();
        String text = r.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(text.contains("event:monitor"), text);
        assertTrue(text.contains("\"ansicht\":\"VORLAUF\""), text);
        mvc.perform(get(t.basis + "/monitor/einstellung")).andExpect(jsonPath("$.offen").value(1))
                .andExpect(content().string(containsString("Selbst wechseln")));
    }
}
