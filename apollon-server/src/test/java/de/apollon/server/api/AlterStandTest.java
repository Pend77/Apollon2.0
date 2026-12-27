package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Dateien aus der Zeit vor Spring Boot 4 und Jackson 3 gelten weiter. Alles unter {@code alterstand} hat das Paket vom
 * 27.12.2026 (Commit 42fff3a, Spring Boot 3.3.5, Jackson 2.17, H2 2.2.224) mit erfundenen Namen geschrieben. Die Dateien
 * bleiben, wie sie sind: Ändert sich eine Antwort mit Absicht, wird nur die betroffene Datei in {@code antworten} neu
 * abgelegt, nie die Sicherung.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AlterStandTest {

    private static final Path ALT = Path.of("src/test/resources/alterstand");
    private static final Path DATEN = Path.of("target/testdaten/alterstand-" + System.nanoTime()).toAbsolutePath();

    @DynamicPropertySource
    static void alteDatenbank(DynamicPropertyRegistry r) throws IOException {
        try (var ein = Files.newInputStream(ALT.resolve("sicherung.zip"))) {
            de.apollon.server.sicherung.Sicherungsdatei.auspacken(ein, DATEN);
        }
        r.add("apollon.datenverzeichnis", () -> DATEN.toString().replace('\\', '/'));
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    EntityManager em;

    private static String datei(String name) throws IOException {
        return Files.readString(ALT.resolve(name));
    }

    private String lies(String pfad) throws Exception {
        return mvc.perform(get(URI.create(pfad))).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    /** Zeichen für Zeichen: Reihenfolge der Felder, Form von Datum und Uhrzeit, Zahlen und {@code null}. */
    @Test
    void antwortenSindZeichenFuerZeichenGleich() throws Exception {
        List<String> verzeichnis = Files.readAllLines(ALT.resolve("antworten/verzeichnis.txt"));
        assertThat(verzeichnis).hasSize(14);
        for (String zeile : verzeichnis) {
            String[] z = zeile.split("\t");
            assertThat(lies(z[0])).as(z[0]).isEqualTo(datei("antworten/" + z[1]));
        }
    }

    /** Auch Fehler sehen aus wie bisher. */
    @Test
    void fehlerantwortWieBisher() throws Exception {
        assertThat(mvc.perform(get("/api/turnier/999999")).andExpect(status().isNotFound()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8)).isEqualTo("{\"type\":\"about:blank\",\"title\":\"Not Found\",\"status\":404,"
                + "\"detail\":\"Dieses Turnier gibt es nicht.\",\"instance\":\"/api/turnier/999999\"}");
    }

    /** Die Prüfsummen im Änderungsprotokoll gelten weiter, und ein Eingriff fällt weiter auf. */
    @Test
    @Transactional
    void pruefsummenImProtokollGelten() throws Exception {
        for (int turnier : new int[]{1, 2}) {
            mvc.perform(get("/api/turnier/" + turnier + "/aenderungen"))
                    .andExpect(jsonPath("$.pruefung.unveraendert").value(true))
                    .andExpect(jsonPath("$.pruefung.eintraege").value(turnier == 1 ? 10 : 11));
        }
        jdbc.update("UPDATE aenderung SET neu = 'anders' WHERE id = 3");
        em.clear();
        mvc.perform(get("/api/turnier/1/aenderungen")).andExpect(jsonPath("$.pruefung.unveraendert").value(false))
                .andExpect(jsonPath("$.pruefung.ersterBruch").value(3));
    }

    /** Vorlage herunterladen gibt dieselbe Datei wie früher, und die alte Datei lässt sich einlesen. */
    @Test
    @Transactional
    void turniervorlage() throws Exception {
        assertThat(lies("/api/vorlagen/1/datei").replace("\r\n", "\n"))
                .isEqualTo(datei("turniervorlage.json").replace("\r\n", "\n"));
        String quelle = einlesen("turniervorlage.json", "Aus der Datei");
        String vb = lies("/api/vorlagen/vorbelegung?quelle=" + quelle + "&datum=2028-01-15");
        assertThat(JsonPath.<List<String>>read(vb, "$.klassen[*].altersgruppe")).containsExactly("HERREN", "HERREN");
        assertThat(JsonPath.<String>read(vb, "$.einladung")).isEqualTo("Herzlich willkommen, \"Grüße\" an alle");
        assertThat(JsonPath.<Object>read(vb, "$.startgeld").toString()).startsWith("10.5");
    }

    /** Vorlagen aus noch älteren Versionen kennen spätere Schalter und Zahlen nicht. Dann gilt nein oder leer. */
    @Test
    @Transactional
    void turniervorlageOhneSpaetereFelder() throws Exception {
        String vb = lies("/api/vorlagen/vorbelegung?quelle=" + einlesen("turniervorlage-ohne-spaetere-felder.json", "Sehr alt")
                + "&datum=2028-01-15");
        assertThat(JsonPath.<List<String>>read(vb, "$.klassen[*].bogenklasse")).containsExactly("RECURVE", "RECURVE");
        assertThat(JsonPath.<List<String>>read(vb, "$.termine[*].datum")).containsExactly("2028-01-15");
    }

    private String einlesen(String name, String neu) throws Exception {
        String a = mvc.perform(multipart("/api/vorlagen/import").file(new MockMultipartFile("datei", name, "application/json",
                        Files.readAllBytes(ALT.resolve(name)))).param("name", neu))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(a, "$.quelle");
    }

    /** Eine kaputte Datei ergibt weiter eine verständliche Meldung und keinen Fehler 500. */
    @Test
    void kaputteVorlageMitVerstaendlicherMeldung() throws Exception {
        for (String inhalt : new String[]{"", "kein JSON", "{\"art\":", "[1,2]", "{\"art\":\"apollon-turniervorlage\",\"format\":\"x\"}"}) {
            mvc.perform(multipart("/api/vorlagen/import").file(new MockMultipartFile("datei", "x.json", null, inhalt.getBytes())))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("Die Datei ist keine Vorlage von Apollon. Ist es die richtige Datei?"));
        }
        mvc.perform(post("/api/vorlagen").contentType(MediaType.APPLICATION_JSON).content("{\"turnier\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Die Eingaben konnten nicht gelesen werden. Bitte die Werte prüfen."));
    }

    /** Eigene Vorlagen für Export und Urkunde aus der alten Datenbank arbeiten weiter. */
    @Test
    void exportUndUrkundeAusDerAltenDatenbank() throws Exception {
        String csv = new String(mvc.perform(get("/api/turnier/1/export/eigene-1")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray(), "windows-1252");
        assertThat(csv).contains("Ärmel;1980-01-01;Apollon");
        String eigene = JsonPath.<List<String>>read(lies("/api/urkunden"), "$.vorlagen[?(@.name == 'Unsere')].schluessel").get(0);
        mvc.perform(get("/api/turnier/1/pdf/URKUNDEN?vorlage=" + eigene)).andExpect(status().isOk());
    }

    /** Die Meldedatei einer unteren Meisterschaft liest die höhere weiter ein. */
    @Test
    @Transactional
    void meldedatei() throws Exception {
        String t = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Bezirksmeisterschaft","typ":"HALLE","datum":"2026-02-14","distanzen":2,"meisterschaft":true,"ebene":"BEZIRK",
                         "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                                    {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH"}]}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String v = mvc.perform(multipart("/api/turnier/" + JsonPath.read(t, "$.id") + "/meldungen/pruefen")
                        .file(new MockMultipartFile("datei", "meldung.csv", "text/csv", Files.readAllBytes(ALT.resolve("meldung.csv")))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(v).contains("Kreismeisterschaft Halle 2026 Prüfstand").contains("Ärmel").contains("Şahin");
        assertThat(JsonPath.<List<Object>>read(v, "$.zeilen")).hasSize(4);
    }
}
