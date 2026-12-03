package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Meisterschaft über drei Tage: Freitag Senioren Recurve, Samstag Compound, Sonntag Herren Recurve.
 * Schützen dürfen mit mehreren Bögen starten, Nachmeldungen kommen auf freie Plätze.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:meisterschaft;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class MeisterschaftAblaufTest {

    @Autowired
    MockMvc mvc;

    String basis;

    @BeforeEach
    void anlegen() throws Exception {
        String t = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"LM Halle","typ":"HALLE","datum":"2027-01-15","durchgaenge":3,"meisterschaft":true,"ebene":"LAND",
                         "termine":[{"datum":"2027-01-15","uhrzeit":"18:00"},{"datum":"2027-01-16","uhrzeit":"09:00"},{"datum":"2027-01-17"}],
                         "klassen":[{"bogenart":"RECURVE","altersklasse":"SENIOREN","geschlecht":"MAENNLICH","durchgang":1},
                                    {"bogenart":"COMPOUND","altersklasse":"HERREN","geschlecht":"MAENNLICH","durchgang":2},
                                    {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","durchgang":3}]}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.durchgangsplan[1].datum").value("2027-01-16"))
                .andExpect(jsonPath("$.durchgangsplan[1].startzeit").value("2027-01-16T09:00:00"))
                .andExpect(jsonPath("$.durchgangsplan[2].startzeit").isEmpty())
                .andExpect(jsonPath("$.klassen[1].durchgang").value(2))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        basis = "/api/turnier/" + JsonPath.read(t, "$.id");
    }

    private ResultActions melden(String json) throws Exception {
        return mvc.perform(post(basis + "/teilnehmer").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void durchgangVorDemErstenTagGehtNicht() throws Exception {
        mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"X","typ":"HALLE","datum":"2027-01-15","durchgaenge":2,"termine":[null,{"datum":"2027-01-14"}]}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Die 2. Startgruppe liegt vor dem ersten Turniertag."));
    }

    @Test
    void schuetzeStartetMitZweiBoegenImRichtigenDurchgang() throws Exception {
        String hans = "{\"vorname\":\"Hans\",\"nachname\":\"Huber\",\"verein\":\"BSC\",\"geschlecht\":\"MAENNLICH\",\"geburtsdatum\":\"1990-02-02\",\"passnummer\":\"P1\"";
        melden(hans + ",\"bogen\":\"RECURVE\"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.klasse").value("Recurve Herren"))
                .andExpect(jsonPath("$.durchgang").value(3));
        // derselbe Schütze mit Compound: keine Dublette, eigener Durchgang
        melden(hans + ",\"bogen\":\"COMPOUND\"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.klasse").value("Compound Herren"))
                .andExpect(jsonPath("$.durchgang").value(2));
        // derselbe Schütze noch einmal Recurve: das ist eine Dublette
        melden(hans + ",\"bogen\":\"RECURVE\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("in der Klasse Recurve Herren schon gemeldet")));
        // im Stamm bleibt es ein Schütze
        mvc.perform(get("/api/stamm/schuetzen?suche=huber")).andExpect(jsonPath("$.length()").value(1));

        String liste = mvc.perform(get(basis + "/teilnehmer")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        int compoundId = JsonPath.<List<Integer>>read(liste, "$.teilnehmer[?(@.klasse == 'Compound Herren')].id").get(0);
        // von Hand in einen anderen Durchgang: Hinweis, weil die Klasse fest am Samstag schießt
        mvc.perform(put(basis + "/teilnehmer/" + compoundId).contentType(MediaType.APPLICATION_JSON).content("{\"durchgang\":1}"))
                .andExpect(jsonPath("$.hinweise", hasItem("Die Klasse Compound Herren schießt in der 2. Startgruppe.")));
    }

    @Test
    void nachmeldungenNachDerAutomatik() throws Exception {
        for (String v : List.of("A", "B", "C")) {
            melden("{\"vorname\":\"" + v + "\",\"nachname\":\"H\",\"bogen\":\"RECURVE\",\"geschlecht\":\"MAENNLICH\",\"geburtsdatum\":\"1990-01-01\"}")
                    .andExpect(status().isCreated());
        }
        mvc.perform(post(basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"MELDEREIHENFOLGE\"}"));
        String vorher = mvc.perform(get(basis + "/teilnehmer")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        melden("{\"vorname\":\"Nachzuegler\",\"nachname\":\"H\",\"bogen\":\"RECURVE\",\"geschlecht\":\"MAENNLICH\",\"geburtsdatum\":\"1990-01-01\"}");
        mvc.perform(post(basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proScheibe\":4,\"verteilung\":\"NUR_NEUE\"}"))
                .andExpect(jsonPath("$.durchgaenge[2].ohnePlatz.length()").value(0))
                .andExpect(jsonPath("$.durchgaenge[2].scheiben.length()").value(1));
        String nachher = mvc.perform(get(basis + "/teilnehmer")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        for (String v : List.of("A", "B", "C")) {
            org.junit.jupiter.api.Assertions.assertEquals(
                    JsonPath.<List<String>>read(vorher, "$.teilnehmer[?(@.vorname == '" + v + "')].startplatz"),
                    JsonPath.<List<String>>read(nachher, "$.teilnehmer[?(@.vorname == '" + v + "')].startplatz"));
        }
        org.junit.jupiter.api.Assertions.assertEquals(List.of("1D"),
                JsonPath.read(nachher, "$.teilnehmer[?(@.vorname == 'Nachzuegler')].startplatz"));
    }
}
