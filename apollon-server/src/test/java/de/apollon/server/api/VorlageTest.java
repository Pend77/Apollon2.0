package de.apollon.server.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Turnier wie letztes Jahr, Vorlagen und Teilnehmer des Vorjahres (07 Aufgabe G1). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:vorlage;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/vorlage"})
@AutoConfigureMockMvc
class VorlageTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ObjectMapper json;

    private static final String VORJAHR = """
            {"name":"Kreismeisterschaft Halle 2026","typ":"HALLE","datum":"2026-01-17","ort":"Hamm",
             "durchgaenge":2,"distanzen":2,
             "termine":[{"datum":"2026-01-17","uhrzeit":"09:00"},{"datum":"2026-01-18","uhrzeit":"14:00"}],
             "meisterschaft":true,"ebene":"KREIS","mannschaften":true,
             "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","durchgang":1},
                        {"bogenart":"RECURVE","altersklasse":"JUNIOREN","geschlecht":"MAENNLICH","durchgang":2}],
             "meisterschaftsdaten":{"startgeld":10,"qualiRinge":500,"einladung":"Herzlich willkommen"}}
            """;

    private static final String CSV = """
            Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
            Anton;A;BSC;R;m;01.01.1980
            Carl;C;SV;R;m;01.01.2008
            """;

    /**
     * Das neue Turnier übernimmt alle Einstellungen mit neuem Datum und Namen, auch die je Klasse geänderte Limitzahl
     * und die Aushangfrist. Die Teilnehmer des Vorjahres stehen in W2 als Vorschlag.
     */
    @Test
    void turnierWieLetztesJahr() throws Exception {
        TestTurnier alt = TestTurnier.mit(mvc, VORJAHR, CSV);
        long altId = id(alt);
        jdbc.update("UPDATE klasse SET quali_ringe = 480, limit_scheiben = 3 WHERE turnier_id = ? AND nummer = 2", altId);
        jdbc.update("UPDATE turnier SET aushangfrist = 45 WHERE id = ?", altId);

        mvc.perform(get("/api/vorlagen"))
                .andExpect(jsonPath("$.turniere[*].quelle", hasItem("turnier:" + altId)));
        String vb = text(get("/api/vorlagen/vorbelegung").param("quelle", "turnier:" + altId).param("datum", "2027-01-16"));
        assertEquals("Kreismeisterschaft Halle 2027", JsonPath.read(vb, "$.name"));
        assertEquals(List.of("2027-01-16", "2027-01-17"), JsonPath.read(vb, "$.termine[*].datum"));
        assertEquals(List.of(1, 2), JsonPath.read(vb, "$.klassen[*].durchgang"));
        assertEquals("Herzlich willkommen", JsonPath.read(vb, "$.einladung"));
        assertEquals(((Number) altId).intValue(), ((Number) JsonPath.read(vb, "$.vorjahr")).intValue());
        // Ohne Datum: gleicher Wochentag ein Jahr später oder später
        String ohne = text(get("/api/vorlagen/vorbelegung").param("quelle", "turnier:" + altId));
        assertEquals(java.time.DayOfWeek.SATURDAY, java.time.LocalDate.parse(JsonPath.read(ohne, "$.datum")).getDayOfWeek());

        String neu = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content(anfrage(vb)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Kreismeisterschaft Halle 2027"))
                .andExpect(jsonPath("$.durchgangsplan[1].startzeit").value("2027-01-17T14:00:00"))
                .andExpect(jsonPath("$.klassen[0].qualiRinge").value(500))
                .andExpect(jsonPath("$.klassen[1].qualiRinge").value(480))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long neuId = ((Number) JsonPath.read(neu, "$.id")).longValue();
        assertEquals(45, jdbc.queryForObject("SELECT aushangfrist FROM turnier WHERE id = ?", Integer.class, neuId));
        assertEquals(3, jdbc.queryForObject("SELECT limit_scheiben FROM klasse WHERE turnier_id = ? AND nummer = 2", Integer.class, neuId));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM teilnehmer WHERE turnier_id = ?", Integer.class, neuId));

        // W2: Teilnehmer des Vorjahres
        String basis = "/api/turnier/" + neuId + "/vorjahr";
        mvc.perform(get(basis))
                .andExpect(jsonPath("$.vorjahr").value("Kreismeisterschaft Halle 2026, 17.01.2026"))
                .andExpect(jsonPath("$.schuetzen.length()").value(2))
                .andExpect(jsonPath("$.schuetzen[?(@.name == 'A, Anton')].gemeldet", contains(false)));
        Number anton = JsonPath.<List<Number>>read(text(get(basis)), "$.schuetzen[?(@.name == 'A, Anton')].schuetzeId").get(0);
        mvc.perform(post(basis + "/melden").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"schuetzen\":[{\"schuetzeId\":" + anton + ",\"bogen\":\"RECURVE\"},"
                                + "{\"schuetzeId\":999999,\"bogen\":\"RECURVE\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].klasse").value("Recurve Herren"))
                .andExpect(jsonPath("$[0].fehler").value((Object) null))
                .andExpect(jsonPath("$[1].fehler").value("Diesen Schützen gibt es im Stamm nicht."));
        mvc.perform(get(basis))
                .andExpect(jsonPath("$.schuetzen[?(@.name == 'A, Anton')].gemeldet", contains(true)));
        // Ohne Vorjahr ist die Liste leer
        mvc.perform(get("/api/turnier/" + altId + "/vorjahr"))
                .andExpect(jsonPath("$.vorjahr").value((Object) null));
    }

    /** Vorlage speichern, als Datei an einen anderen Verein geben und dort einlesen. */
    @Test
    void vorlageSpeichernUndAlsDateiWeitergeben() throws Exception {
        long altId = id(TestTurnier.mit(mvc, VORJAHR.replace("Halle 2026", "Halle Vorlage"), CSV));
        String speichern = "{\"turnier\":" + altId + ",\"name\":\"Kreismeisterschaft Halle\"}";
        String q = mvc.perform(post("/api/vorlagen").contentType(MediaType.APPLICATION_JSON).content(speichern))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beschreibung").value("DSB (Sportordnung), Halle, Meisterschaft, 2 Klassen"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        mvc.perform(post("/api/vorlagen").contentType(MediaType.APPLICATION_JSON).content(speichern))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.ersetzen").value(true))
                .andExpect(jsonPath("$.detail").value("Eine Vorlage „Kreismeisterschaft Halle“ gibt es schon. Soll sie ersetzt werden?"));
        q = mvc.perform(post("/api/vorlagen").contentType(MediaType.APPLICATION_JSON)
                        .content(speichern.replace("}", ",\"ersetzen\":true}")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String quelle = JsonPath.read(q, "$.quelle");
        long id = Long.parseLong(quelle.substring("vorlage:".length()));

        byte[] datei = mvc.perform(get("/api/vorlagen/" + id + "/datei")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        String inhalt = new String(datei, StandardCharsets.UTF_8);
        assertEquals("apollon-turniervorlage", JsonPath.read(inhalt, "$.art"));
        assertEquals(List.of(0, 1), JsonPath.read(inhalt, "$.startgruppen[*].tag"));

        mvc.perform(delete("/api/vorlagen/" + id)).andExpect(status().isOk());
        mvc.perform(multipart("/api/vorlagen/import").file(new MockMultipartFile("datei", "v.json", "application/json", datei)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Kreismeisterschaft Halle"));
        String neueQuelle = JsonPath.read(text(get("/api/vorlagen")), "$.vorlagen[0].quelle");
        // Aus einer Vorlage ohne Turnier gibt es kein Vorjahr
        mvc.perform(get("/api/vorlagen/vorbelegung").param("quelle", neueQuelle).param("datum", "2027-01-16"))
                .andExpect(jsonPath("$.vorjahr").value((Object) null))
                .andExpect(jsonPath("$.klassen.length()").value(2));
        mvc.perform(multipart("/api/vorlagen/import").file(new MockMultipartFile("datei", "x.json", "application/json",
                        "{\"hallo\":1}".getBytes(StandardCharsets.UTF_8))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("keine Vorlage von Apollon")));
    }

    /** Die Anfrage, die W1 aus der Vorbelegung baut, ohne Änderung durch das Büro. */
    /** 11 L1: Scheiben, Plätze und Meldungen je Klasse gehen in die Vorlage, alte Vorlagen ohne sie bleiben lesbar. */
    @Test
    void scheibenUndPlaetzeInDerVorlage() throws Exception {
        String mitPlaetzen = VORJAHR.replace("Halle 2026", "Halle Plätze")
                .replace("\"mannschaften\":true,", "\"mannschaften\":true,\"scheiben\":20,\"schuetzenJeScheibe\":4,\"plaetzeJeKlasse\":true,\"mindestzahlKlasse\":3,")
                .replace("\"durchgang\":1}", "\"durchgang\":1,\"plaetze\":100}")
                .replace("\"durchgang\":2}", "\"durchgang\":2,\"plaetze\":40}");
        long altId = id(TestTurnier.mit(mvc, mitPlaetzen, CSV));
        mvc.perform(get("/api/turnier/" + altId))
                .andExpect(jsonPath("$.plaetzeGesamt").value(160))
                .andExpect(jsonPath("$.klassen[0].plaetze").value(100))
                .andExpect(jsonPath("$.mindestzahlKlasse").value(3));
        String vb = text(get("/api/vorlagen/vorbelegung").param("quelle", "turnier:" + altId).param("datum", "2027-01-16"));
        assertEquals(Integer.valueOf(20), JsonPath.<Integer>read(vb, "$.plaetze.scheiben"));
        assertEquals(Boolean.TRUE, JsonPath.<Boolean>read(vb, "$.plaetze.plaetzeJeKlasse"));
        assertEquals(List.of(100, 40), JsonPath.read(vb, "$.klassen[*].plaetze"));
        assertEquals(List.of(1, 1), JsonPath.read(vb, "$.klassen[*].meldungen"));

        // Alte Vorlage ohne die Felder
        String inhalt = json.writeValueAsString(json.readTree(text(get("/api/vorlagen/vorbelegung")
                .param("quelle", "turnier:" + altId))).get("vorlage"));
        com.fasterxml.jackson.databind.node.ObjectNode alt = (com.fasterxml.jackson.databind.node.ObjectNode) json.readTree(inhalt);
        alt.remove("plaetze");
        alt.withArray("klassen").forEach(k -> { ((com.fasterxml.jackson.databind.node.ObjectNode) k).remove("plaetze");
            ((com.fasterxml.jackson.databind.node.ObjectNode) k).remove("meldungen"); });
        alt.put("name", "Alte Vorlage ohne Plätze");
        String quelle = JsonPath.read(mvc.perform(multipart("/api/vorlagen/import")
                        .file(new MockMultipartFile("datei", "alt.json", "application/json",
                                json.writeValueAsBytes(alt))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.quelle");
        String altVb = text(get("/api/vorlagen/vorbelegung").param("quelle", quelle));
        assertEquals(null, JsonPath.<Object>read(altVb, "$.plaetze"));
        assertEquals(java.util.Arrays.asList(null, null), JsonPath.read(altVb, "$.klassen[*].plaetze"));
    }

    private String anfrage(String vorbelegung) throws Exception {
        @SuppressWarnings("unchecked")
        Map<String, Object> v = json.readValue(vorbelegung, Map.class);
        Map<String, Object> a = new LinkedHashMap<>();
        for (String k : List.of("name", "typ", "regelwerk", "runde", "datum", "ort", "veranstalter", "durchgaenge",
                "distanzen", "termine", "meisterschaft", "finale", "rekorde", "mannschaften", "ebene", "international",
                "klassen", "mannschaftsregel", "vereinsmannschaften", "rekordebenen", "vorlage", "vorjahr")) {
            a.put(k, v.get(k));
        }
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : List.of("startgeld", "qualiRinge", "qualiAnzahl", "einladung", "bankverbindung", "startkarte")) {
            m.put(k, v.get(k));
        }
        a.put("meisterschaftsdaten", m);
        return json.writeValueAsString(a);
    }

    private String text(org.springframework.test.web.servlet.RequestBuilder r) throws Exception {
        return mvc.perform(r).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static long id(TestTurnier t) {
        return Long.parseLong(t.basis.substring(t.basis.lastIndexOf('/') + 1));
    }
}
