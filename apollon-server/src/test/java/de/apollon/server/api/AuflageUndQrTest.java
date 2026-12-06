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
                // 07 K1: links 2 × 40er für A und C, rechts 2 × Spot für B und D, eine Scheibe statt zwei
                .andExpect(jsonPath("$.durchgaenge[0].scheiben.length()").value(1))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[0].bilder.length()").value(2))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[0].bilder[0].haelfte").value("LINKS"))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[0].bilder[0].kurz").value("40er"))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[0].bilder[1].positionen", containsInAnyOrder("B", "D")))
                .andExpect(jsonPath("$.durchgaenge[0].material.length()").value(2))
                .andExpect(jsonPath("$.durchgaenge[0].material[0].auflagen").value(2))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> auflagen = JsonPath.read(plan, "$.durchgaenge[0].scheiben[*].auflage");
        org.junit.jupiter.api.Assertions.assertEquals(List.of("40er und Spot"), auflagen);

        // Umentscheiden: Wer die Auflage wechselt, verliert seinen Platz
        mvc.perform(put(basis + "/teilnehmer/" + d).contentType(MediaType.APPLICATION_JSON).content("{\"auflage\":\"CM40\"}"))
                .andExpect(jsonPath("$.auflage").value("40er"))
                .andExpect(jsonPath("$.startplatz").isEmpty());

        mvc.perform(get(basis + "/druck"))
                .andExpect(jsonPath("$.teilnehmer[0].auflage").value("40er"))
                .andExpect(jsonPath("$.teilnehmer[0].entfernung").value(18))
                .andExpect(jsonPath("$.dokumente[*].schluessel", hasItem("AUFLAGENPLAN")))
                .andExpect(jsonPath("$.dokumente[*].schluessel", hasItem("QRCODES")));
    }

    /** 07 K2: Umsetzen von Hand prüft die Hälften (04 Nr. 56, links A und C, rechts B und D). */
    @Test
    void umsetzenPrueftDieHaelften() throws Exception {
        long p1 = melden("P", "RECURVE", null);
        melden("Q", "RECURVE", null);
        long s = melden("S", "RECURVE", "DREIFACH_VERTIKAL");
        String plan = mvc.perform(post(basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proScheibe\":4,\"verteilung\":\"MELDEREIHENFOLGE\"}"))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben.length()").value(1))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[0].hinweis").isEmpty())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> plaetze = JsonPath.read(plan, "$.durchgaenge[0].scheiben[0].plaetze[*].position");
        org.junit.jupiter.api.Assertions.assertEquals(List.of("A", "B", "C"), plaetze);

        // Spot auf C, der 40er von C käme dafür auf B: links 40er und Spot gemischt
        mvc.perform(post(basis + "/scheibenplan/setzen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + s + ",\"scheibe\":1,\"position\":\"C\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Auf der linken Hälfte von Scheibe 1 schießt A auf die 40er, "
                        + "C auf den Spot. A und C brauchen dieselbe Auflage."));

        // Auf D der rechten Hälfte neben dem Spot ist Platz
        mvc.perform(post(basis + "/scheibenplan/setzen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + s + ",\"scheibe\":1,\"position\":\"D\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durchgaenge[0].warnungen.length()").value(0));

        // Ein 40er auf eine freie Scheibe: Hinweis auf die freie rechte Hälfte, kein Fehler
        mvc.perform(post(basis + "/scheibenplan/setzen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + p1 + ",\"scheibe\":2,\"position\":\"A\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[1].hinweis").value("Die rechte Hälfte ist frei."));
    }

    /** 07 K3: Auflagenplan mit Bedarf, Schema und als PDF für eine Startgruppe mit gemischter Belegung. */
    @Test
    void auflagenplanMitBedarfUndPdf() throws Exception {
        for (String n : List.of("P", "Q", "R", "T")) melden(n, "RECURVE", null);
        melden("S", "RECURVE", "DREIFACH_VERTIKAL");
        melden("U", "RECURVE", "DREIFACH_VERTIKAL");
        mvc.perform(post(basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proScheibe\":4,\"verteilung\":\"MELDEREIHENFOLGE\"}"))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben.length()").value(2));

        mvc.perform(get(basis + "/auflagenplan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bedarf.length()").value(2))
                .andExpect(jsonPath("$.bedarf[0].kurz").value("40er"))
                .andExpect(jsonPath("$.bedarf[0].jeStartgruppe[0]").value(4))
                .andExpect(jsonPath("$.bedarf[0].hoechstens").value(4))
                .andExpect(jsonPath("$.bedarf[1].kurz").value("Spot"))
                .andExpect(jsonPath("$.bedarf[1].hoechstens").value(2))
                // ohne Partner gleichmäßig: A links, B rechts (WA Book 3 11.1.2)
                .andExpect(jsonPath("$.startgruppen[0].scheiben[1].auflagen[1]").value("rechts: 1 × Spot (B)"))
                .andExpect(jsonPath("$.startgruppen[0].scheiben[1].figuren.length()").value(2))
                .andExpect(jsonPath("$.startgruppen[0].scheiben[0].entfernung").value(18));

        byte[] pdf = mvc.perform(get(basis + "/pdf/AUFLAGENPLAN"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        var reader = new org.openpdf.text.pdf.PdfReader(pdf);
        String text = new org.openpdf.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1);
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("Auflagenplan für die Helfer"), text);
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("Wie viele Auflagen werden gebraucht?"), text);
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("Scheibe 2, 18 m"), text);
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("rechts: 1 × Spot (B)"), text);
        // Halle mit Vorschlag LINKS (09 K6, 04 Nr. 60)
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("Schießleitung bei Scheibe 1, größte Entfernung"), text);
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
