package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Halle: 40er oder Spot je Schütze (SpO 6.4.1.2), Auflagenplan und QR-Codes. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:auflage;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class AuflageUndQrTest {

    @Autowired
    MockMvc mvc;

    String basis;

    @BeforeEach
    void anlegen() throws Exception {
        String t = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Auflagen","typ":"HALLE","datum":"2027-01-16",
                         "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                                    {"bogenart":"BLANKBOGEN","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                        """)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        basis = "/api/turnier/" + JsonPath.read(t, "$.id");
    }

    private long melden(String vorname, String bogen, String auflage) throws Exception {
        String json = "{\"vorname\":\"" + vorname + "\",\"nachname\":\"X\",\"bogen\":\"" + bogen + "\",\"geschlecht\":\"MAENNLICH\""
                + (auflage == null ? "" : ",\"auflage\":\"" + auflage + "\"") + "}";
        String r = mvc.perform(post(basis + "/teilnehmer").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(r, "$.id")).longValue();
    }

    @Test
    void vierzigerUndSpotGetrenntUndImMaterial() throws Exception {
        mvc.perform(get(basis + "/klassenvorschlag?bogen=RECURVE&geschlecht=MAENNLICH"))
                .andExpect(jsonPath("$.auflagen", containsInAnyOrder("CM40", "DREIFACH_VERTIKAL")));
        melden("A", "RECURVE", null);
        melden("B", "RECURVE", null);
        melden("C", "RECURVE", "DREIFACH_VERTIKAL");
        long d = melden("D", "RECURVE", "DREIFACH_VERTIKAL");
        mvc.perform(get(basis + "/teilnehmer"))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'A')].auflage", hasItem("40er")))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'C')].auflage", hasItem("Spot")))
                .andExpect(jsonPath("$.teilnehmer[0].auflagen[*].text", containsInAnyOrder("40er", "Spot")));

        String plan = mvc.perform(post(basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proScheibe\":4,\"verteilung\":\"MELDEREIHENFOLGE\"}"))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben.length()").value(2))
                .andExpect(jsonPath("$.durchgaenge[0].material.length()").value(2))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> auflagen = JsonPath.read(plan, "$.durchgaenge[0].scheiben[*].auflage");
        org.junit.jupiter.api.Assertions.assertEquals(List.of("40er", "Spot"), auflagen);

        // Umentscheiden: der Platz wird frei, weil 40er und Spot sich keine Scheibe teilen
        mvc.perform(put(basis + "/teilnehmer/" + d).contentType(MediaType.APPLICATION_JSON).content("{\"auflage\":\"CM40\"}"))
                .andExpect(jsonPath("$.auflage").value("40er"))
                .andExpect(jsonPath("$.startplatz").isEmpty());

        mvc.perform(get(basis + "/druck"))
                .andExpect(jsonPath("$.teilnehmer[0].auflage").value("40er"))
                .andExpect(jsonPath("$.teilnehmer[0].entfernung").value(18))
                .andExpect(jsonPath("$.dokumente[*].schluessel", hasItem("AUFLAGENPLAN")))
                .andExpect(jsonPath("$.dokumente[*].schluessel", hasItem("QRCODES")));
    }

    @Test
    void blankbogenHatKeinenSpot() throws Exception {
        mvc.perform(post(basis + "/teilnehmer").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"vorname\":\"B\",\"nachname\":\"X\",\"bogen\":\"BLANKBOGEN\",\"geschlecht\":\"MAENNLICH\",\"auflage\":\"DREIFACH_VERTIKAL\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Vorgeschrieben ist 40er")));
    }

    @Test
    void qrCodeAlsSvg() throws Exception {
        mvc.perform(get("/api/qr.svg").param("text", "http://192.168.178.73:8080/eingabe/1/1/3"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"))
                .andExpect(content().string(containsString("<svg")));
    }
}
