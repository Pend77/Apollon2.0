package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe B2: Turnier mit Regelwerk und Runde, Klassen über die Schlüssel des Regelwerks. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:regelwerkanlage;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class RegelwerkAnlageTest {

    @Autowired
    MockMvc mvc;

    private static final String URL = "/api/wizard/turnier";

    @Test
    void legtTurnierMitRegelwerkRundeUndSchluesselnAn() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Freiluft","typ":"FREILUFT","regelwerk":"DSB","runde":"FREILUFT","datum":"2026-06-12",
                         "klassen":[{"bogenklasse":"COMPOUND","altersgruppe":"MASTER","geschlecht":"WEIBLICH"},
                                    {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.regelwerk").value("DSB"))
                .andExpect(jsonPath("$.runde").value("FREILUFT"))
                .andExpect(jsonPath("$.distanzen").value(2))
                .andExpect(jsonPath("$.klassen[0].bogenklasse").value("COMPOUND"))
                .andExpect(jsonPath("$.klassen[0].altersgruppe").value("MASTER"))
                .andExpect(jsonPath("$.klassen[1].bogenklasse").value("RECURVE"));
    }

    @Test
    void unbekannteRundeGibtDeutscheMeldung() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"X","typ":"HALLE","runde":"QUATSCH","datum":"2026-12-12"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("QUATSCH")));
    }

    /** Seit B6 kennt Apollon alle vier Regelwerke, auch IFAA (DFBV). Ersetzt den Test, der IFAA ablehnte. */
    @Test
    void ifaaTurnierLaesstSichAnlegen() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"X","typ":"HALLE","regelwerk":"IFAA","datum":"2026-12-12",
                         "klassen":[{"bogenklasse":"BB_R","altersgruppe":"ERWACHSENE","geschlecht":"MAENNLICH"}]}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.regelwerk").value("IFAA"))
                .andExpect(jsonPath("$.runde").value("HALLE"))
                .andExpect(jsonPath("$.klassen[0].spoZiffer").value("41"));
    }

    @Test
    void unbekannteKlasseNenntDieSchluessel() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"X","typ":"HALLE","datum":"2026-12-12",
                         "klassen":[{"bogenklasse":"ARMBRUST","altersgruppe":"HERREN","geschlecht":"MAENNLICH"}]}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("ARMBRUST")));
    }
}
