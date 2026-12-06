package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Wizard 3 über die REST-API. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:wizard3;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class ScheibenplanControllerTest {

    @Autowired
    MockMvc mvc;

    String basis;

    @BeforeEach
    void turnierMitTeilnehmern() throws Exception {
        String antwort = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Plantest","typ":"HALLE","datum":"2027-01-16",
                                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                                            {"bogenart":"RECURVE","altersklasse":"SCHUELER_B","geschlecht":"GEMISCHT"}]}
                                """))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        basis = "/api/turnier/" + JsonPath.read(antwort, "$.id");
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n");
        for (int i = 1; i <= 6; i++) csv.append("H").append(i).append(";Herr;Verein ").append(i % 2).append(";R;m;01.01.1980\n");
        for (int i = 1; i <= 3; i++) csv.append("S").append(i).append(";Schueler;Verein 1;R;w;01.01.2016\n");
        mvc.perform(post(basis + "/teilnehmer/import?nurPruefen=false").contentType(MediaType.TEXT_PLAIN).content(csv.toString()))
                .andExpect(status().isOk());
    }

    /** SpO 6.4.1.2.1: Schüler B (80 cm) teilen sich keine Scheibe mit Herren (40 cm). */
    @Test
    void verteiltNachEinheitenUndVergibtStartnummern() throws Exception {
        String plan = mvc.perform(post(basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proScheibe\":4,\"verteilung\":\"AUSLOSEN\",\"zufallsSamen\":7}"))
                .andExpect(status().isOk())
                // 6 Herren auf 2 Scheiben zu je 3, 3 Schüler auf eine eigene Scheibe
                .andExpect(jsonPath("$.durchgaenge[0].scheiben.length()").value(3))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[0].plaetze.length()").value(3))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[2].auflage").value("80-cm-Auflage"))
                .andExpect(jsonPath("$.durchgaenge[0].ohnePlatz.length()").value(0))
                .andExpect(jsonPath("$.durchgaenge[0].warnungen.length()").value(0))
                .andExpect(jsonPath("$.durchgaenge[0].material[0].auflage").value("40-cm-Auflage"))
                .andExpect(jsonPath("$.durchgaenge[0].material[0].schuetzen").value(6))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        List<String> klassenScheibe3 = JsonPath.read(plan, "$.durchgaenge[0].scheiben[2].plaetze[*].klasse");
        org.junit.jupiter.api.Assertions.assertTrue(klassenScheibe3.stream().allMatch(k -> k.startsWith("Recurve Schüler")));

        mvc.perform(get(basis + "/teilnehmer"))
                .andExpect(jsonPath("$.ohneStartplatz").value(0))
                .andExpect(jsonPath("$.teilnehmer[0].startnummer").value(1))
                .andExpect(jsonPath("$.teilnehmer[0].startplatz").value("1A"));
        mvc.perform(get(basis + "/ablauf")).andExpect(jsonPath("$.stationen[2].ampel").value("GRUEN"));
    }

    @Test
    void setzenVonHandTauschtUndWeistGemischteScheibeAb() throws Exception {
        mvc.perform(post(basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"MELDEREIHENFOLGE\"}"));
        String plan = mvc.perform(get(basis + "/scheibenplan")).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        int herr = JsonPath.read(plan, "$.durchgaenge[0].scheiben[0].plaetze[0].teilnehmerId");
        int schueler = JsonPath.read(plan, "$.durchgaenge[0].scheiben[2].plaetze[0].teilnehmerId");

        // 07 K2: Die 80er der Schüler braucht die ganze Scheibe, daneben passen keine 40er
        mvc.perform(post(basis + "/scheibenplan/setzen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + schueler + ",\"scheibe\":1,\"position\":\"A\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("für alle Schützen")));

        // Tausch zweier Herren auf verschiedenen Scheiben geht
        int herr2 = JsonPath.read(plan, "$.durchgaenge[0].scheiben[1].plaetze[0].teilnehmerId");
        mvc.perform(post(basis + "/scheibenplan/setzen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + herr + ",\"scheibe\":2,\"position\":\"A\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[0].plaetze[0].teilnehmerId").value(herr2))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[1].plaetze[0].teilnehmerId").value(herr))
                .andExpect(jsonPath("$.durchgaenge[0].warnungen.length()").value(0));

        mvc.perform(post(basis + "/scheibenplan/setzen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + schueler + ",\"scheibe\":1,\"position\":\"E\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Erlaubt ist A bis D")));

        mvc.perform(post(basis + "/scheibenplan/setzen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + schueler + "}"))
                .andExpect(jsonPath("$.durchgaenge[0].ohnePlatz.length()").value(1));
        mvc.perform(get(basis + "/ablauf")).andExpect(jsonPath("$.stationen[2].ampel").value("GELB"));
    }
}
