package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ausschreibung herunterladen (11 L3, SpO 0.7.6.1). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:ausschreibung;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/ausschreibung"})
@AutoConfigureMockMvc
class AusschreibungTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    private static final String TURNIER = """
            {"name":"Kreismeisterschaft Halle","typ":"HALLE","datum":"2027-01-16","ort":"Hamm","veranstalter":"BSC Hamm",
             "durchgaenge":1,"distanzen":2,"meisterschaft":true,"ebene":"KREIS","mannschaften":true,"finale":true,
             "scheiben":10,"schuetzenJeScheibe":4,
             "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":16},
                        {"bogenart":"COMPOUND","altersklasse":"HERREN","geschlecht":"MAENNLICH"}],
             "meisterschaftsdaten":{"startgeld":12,"bankverbindung":"IBAN DE00 1234","einladung":"Grüße aus Hamm"}}
            """;

    private static final String ANGABEN = """
            {"anschrift":"Am Sportplatz 1\\n59063 Hamm","ansprechpartner":"Büro, 02381 123","sportstaette":"Sporthalle Süd",
             "ummeldegebuehr":5,"meldeschluss":"2026-12-31","meldeweg":"per E-Mail","auszeichnung":"Urkunden für alle"}
            """;

    private long anlegen() throws Exception {
        String t = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content(TURNIER))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(t, "$.id")).longValue();
    }

    private void speichern(long id, String angaben) throws Exception {
        mvc.perform(put("/api/turnier/" + id + "/ausschreibung").contentType(MediaType.APPLICATION_JSON).content(angaben))
                .andExpect(status().isOk());
    }

    private String text(long id) throws Exception {
        return mvc.perform(get("/api/turnier/" + id + "/ausschreibung.txt")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void vollstaendigInTextUndWord() throws Exception {
        long id = anlegen();
        speichern(id, ANGABEN);
        mvc.perform(get("/api/turnier/" + id + "/ausschreibung")).andExpect(jsonPath("$.offen.length()").value(0));
        String text = text(id);
        assertTrue(text.startsWith("\uFEFF"));
        for (String s : List.of("BSC Hamm", "59063 Hamm", "Alle Vereine des Kreises", "16.01.2027", "Sporthalle Süd",
                "2 Durchgänge zu je 30 Pfeilen", "18 m", "40 Plätze", "Recurve Herren (höchstens 16)", "Startgeld: 12 Euro",
                "Einspruchsgebühr: 50 Euro", "Ummeldegebühr: 5 Euro", "31.12.2026", "per E-Mail", "IBAN DE00 1234",
                "Urkunden für alle", "Grüße aus Hamm", "Sportordnung")) {
            assertTrue(text.contains(s), "fehlt: " + s + "\n" + text);
        }
        assertFalse(text.contains("noch offen"));

        byte[] docx = mvc.perform(get("/api/turnier/" + id + "/ausschreibung.docx")).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andReturn().getResponse().getContentAsByteArray();
        try (XWPFDocument d = new XWPFDocument(new ByteArrayInputStream(docx))) {
            List<String> word = d.getParagraphs().stream().map(XWPFParagraph::getText).flatMap(s -> Stream.of(s.split("\\R"))).toList();
            // Alles aus der Word-Datei steht in derselben Reihenfolge im Text, die Striche unter Überschriften nicht
            List<String> txt = text.substring(1).lines().filter(z -> !z.isBlank() && !z.matches("[=-]+")).toList();
            assertEquals(txt, word);
        }
    }

    @Test
    void fehlendesStehtAlsNochOffenUndDieSeiteWarnt() throws Exception {
        long id = anlegen();
        mvc.perform(get("/api/turnier/" + id + "/ausschreibung"))
                .andExpect(jsonPath("$.offen", containsInAnyOrder("Anschrift des Ausrichters", "Ansprechpartner",
                        "Anschrift der Sportstätte", "Ummeldegebühr", "Meldeschluss", "Auszeichnung und Ehrung")))
                .andExpect(jsonPath("$.vorschlag.einspruchsgebuehr").value(50));
        speichern(id, ANGABEN.replace("\"2026-12-31\"", "null"));
        mvc.perform(get("/api/turnier/" + id + "/ausschreibung")).andExpect(jsonPath("$.offen", hasItem("Meldeschluss")));
        assertTrue(text(id).contains("Meldeschluss: noch offen"));
        mvc.perform(put("/api/turnier/" + id + "/ausschreibung").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ummeldegebuehr\":-1}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Die Ummeldegebühr darf nicht negativ sein."));
    }

    /** Punkt 7: Schützen stehen nie in der Ausschreibung. */
    @Test
    void keineSchuetzen() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, TURNIER, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Zacharias;Geheim;BSC;R;m;03.04.1980
                """);
        String text = text(Long.parseLong(t.basis.substring(t.basis.lastIndexOf('/') + 1)));
        assertFalse(text.contains("Zacharias") || text.contains("Geheim") || text.contains("1980"));
    }

    @Test
    void vorlageOhneMeldeschlussUndLoeschen() throws Exception {
        long id = anlegen();
        speichern(id, ANGABEN);
        String vb = mvc.perform(get("/api/vorlagen/vorbelegung").param("quelle", "turnier:" + id))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals("Sporthalle Süd", JsonPath.read(vb, "$.vorlage.ausschreibung.sportstaette"));
        assertNull(JsonPath.read(vb, "$.vorlage.ausschreibung.meldeschluss"));
        var vorlage = new com.fasterxml.jackson.databind.ObjectMapper().readTree(vb).get("vorlage").toString();
        String neu = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON)
                        .content(TURNIER.strip().replaceFirst("\\{", java.util.regex.Matcher.quoteReplacement("{\"vorlage\":" + vorlage + ","))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(text(((Number) JsonPath.read(neu, "$.id")).longValue()).contains("Sporthalle Süd"));

        jdbc.update("UPDATE turnier SET abgeschlossen = TRUE WHERE id = ?", id);
        mvc.perform(delete("/api/turnier/" + id)).andExpect(status().is2xxSuccessful());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ausschreibung WHERE turnier_id = ?", Integer.class, id));
    }

    @Test
    void tabletBekommt403() throws Exception {
        long id = anlegen();
        for (String pfad : List.of("/ausschreibung", "/ausschreibung.txt", "/ausschreibung.docx")) {
            mvc.perform(get("/api/turnier/" + id + pfad).with(r -> {
                r.setRemoteAddr("192.0.2.44");
                return r;
            })).andExpect(status().isForbidden());
        }
    }
}
