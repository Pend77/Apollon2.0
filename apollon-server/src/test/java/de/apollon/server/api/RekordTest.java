package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rekorde im Stamm pflegen und einlesen (07 Aufgabe F1). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:rekorde;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/rekorde"})
@AutoConfigureMockMvc
class RekordTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void leeren() {
        jdbc.update("UPDATE rekord SET abgeloest_durch = NULL");
        jdbc.update("DELETE FROM rekord");
    }

    private static String rekord(String ebene, String gebiet, int ringe, String inhaber, String datum) {
        return """
                {"regelwerk":"DSB","runde":"HALLE","distanzen":2,"bogenklasse":"RECURVE","altersgruppe":"HERREN",
                 "geschlecht":"MAENNLICH","mannschaft":false,"ebene":"%s","gebiet":%s,"ringe":%d,"inhaber":"%s",
                 "inhaberVerein":"BSC","ort":"Hamm","datum":"%s"}
                """.formatted(ebene, gebiet == null ? "null" : "\"" + gebiet + "\"", ringe, inhaber, datum);
    }

    private ResultActions anlegen(String json) throws Exception {
        return mvc.perform(post("/api/rekorde").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long id(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id")).longValue();
    }

    /**
     * Ein neuer Landesrekord löst den alten ab. Der alte bleibt sichtbar, wenn man danach fragt. Ein anderes Gebiet ist
     * eine eigene Kette. Wird der neue gelöscht, gilt der alte wieder.
     */
    @Test
    void neuerRekordLoestAltenAb() throws Exception {
        long alt = id(anlegen(rekord("LAND", "Westfalen", 570, "Alt A", "2019-01-20")).andExpect(status().isOk()));
        long neu = id(anlegen(rekord("LAND", "Westfalen", 581, "Neu N", "2024-01-21")).andExpect(status().isOk())
                .andExpect(jsonPath("$.klasseName").value(containsString("Recurve")))
                .andExpect(jsonPath("$.kuerzel").value("LR")));
        anlegen(rekord("LAND", "Hessen", 560, "Hans H", "2018-01-01")).andExpect(status().isOk());

        mvc.perform(get("/api/rekorde").param("gebiet", "westfalen"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].inhaber").value("Neu N"));
        mvc.perform(get("/api/rekorde").param("gebiet", "Westfalen").param("abgeloeste", "true"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].inhaber").value("Alt A"))
                .andExpect(jsonPath("$[1].abgeloestDurch").value(neu))
                .andExpect(jsonPath("$[1].abgeloestText").value("abgelöst am 21.01.2024 von Neu N (581)"));
        mvc.perform(get("/api/rekorde").param("ebene", "LAND")).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/rekorde/auswahl"))
                .andExpect(jsonPath("$.gebiete", hasSize(2)))
                .andExpect(jsonPath("$.regelwerke[0].runden[0].schluessel").value("HALLE"));

        mvc.perform(delete("/api/rekorde/" + neu)).andExpect(status().isOk());
        mvc.perform(get("/api/rekorde").param("gebiet", "Westfalen"))
                .andExpect(jsonPath("$[0].id").value(alt))
                .andExpect(jsonPath("$[0].abgeloestDurch").doesNotExist());
        mvc.perform(delete("/api/rekorde/" + neu)).andExpect(status().isNotFound());
    }

    /** Fehlende Angaben werden als Frage gemeldet, unbekannte Schlüssel ohne Java-Meldung. */
    @Test
    void pruefung() throws Exception {
        anlegen(rekord("LAND", null, 570, "A", "2019-01-20")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("Für welches Gebiet gilt der Landesrekord?")));
        anlegen(rekord("ERDE", null, 570, "A", "2019-01-20")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Die Ebene „ERDE“ ist unbekannt."));
        anlegen(rekord("DEUTSCH", "egal", 570, "", "2019-01-20")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Wer hält den Rekord?"));
        // Beim deutschen Rekord fällt das Gebiet weg
        anlegen(rekord("DEUTSCH", "egal", 590, "D", "2019-01-20")).andExpect(status().isOk())
                .andExpect(jsonPath("$.gebiet").doesNotExist());
    }

    /**
     * CSV mit Vorschau: Ebene aus der Vorgabe, eine Zeile mit Fehler. Übernommen wird nur, was das Büro bestätigt.
     * Liest man dieselbe Datei noch einmal, steht alles schon im Stamm.
     */
    @Test
    void csvEinlesen() throws Exception {
        String csv = """
                Klasse;Ringe;Name;Verein;Datum
                Recurve Herren;581;Max Muster;BSC;20.01.2024
                Compound Damen Mannschaft;1702;BSC I;BSC;21.01.2024
                Armbrust Herren;500;Otto;SV;2019
                """;
        String antwort = vorschau("rekorde.csv", csv.getBytes(StandardCharsets.UTF_8), "KREIS", "Kreis Hamm")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lesbar").value(2))
                .andExpect(jsonPath("$.fehler").value(1))
                .andExpect(jsonPath("$.spalten.KLASSE").value(0))
                .andExpect(jsonPath("$.zeilen[0].anzeige.ebeneName").value("Kreisrekord"))
                .andExpect(jsonPath("$.zeilen[1].eintrag.mannschaft").value(true))
                .andExpect(jsonPath("$.zeilen[2].fehler").value(containsString("Armbrust")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Map<String, Object>> eintraege = JsonPath.read(antwort, "$.zeilen[?(@.eintrag != null)].eintrag");
        mvc.perform(post("/api/rekorde/uebernehmen").contentType(MediaType.APPLICATION_JSON)
                        .content(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of("eintraege", eintraege))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.neu").value(2));
        mvc.perform(get("/api/rekorde").param("ebene", "KREIS")).andExpect(jsonPath("$", hasSize(2)));

        vorschau("rekorde.csv", csv.getBytes(StandardCharsets.UTF_8), "KREIS", "Kreis Hamm")
                .andExpect(jsonPath("$.vorhanden").value(2))
                .andExpect(jsonPath("$.zeilen[0].vorhanden").value(true));
        // Ein höherer Rekord in derselben Klasse zeigt den bisherigen zum Vergleich
        vorschau("neu.csv", "Klasse;Ringe;Name\nRecurve Herren;585;Neu\n".getBytes(StandardCharsets.UTF_8), "KREIS", "Kreis Hamm")
                .andExpect(jsonPath("$.zeilen[0].bisher.ringe").value(581));
    }

    /** Excel mit getrennten Spalten. Ohne Ebene in Datei und Vorgabe hat jede Zeile einen Fehler. */
    @Test
    void excelEinlesen() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            var blatt = wb.createSheet();
            String[][] zeilen = {{"Bogen", "Altersklasse", "Geschlecht", "Ergebnis", "Inhaber", "Ebene"},
                    {"Recurve", "Junioren", "w", "575", "Ina", "LR"}};
            for (int z = 0; z < zeilen.length; z++) {
                var row = blatt.createRow(z);
                for (int s = 0; s < zeilen[z].length; s++) row.createCell(s).setCellValue(zeilen[z][s]);
            }
            wb.write(out);
        }
        vorschau("rekorde.xlsx", out.toByteArray(), null, "Westfalen")
                .andExpect(jsonPath("$.lesbar").value(1))
                .andExpect(jsonPath("$.zeilen[0].eintrag.altersgruppe").value("JUNIOREN"))
                .andExpect(jsonPath("$.zeilen[0].eintrag.geschlecht").value("WEIBLICH"))
                .andExpect(jsonPath("$.zeilen[0].eintrag.ebene").value("LAND"));
    }

    /** Tablets im WLAN kommen nicht an die Rekorde. */
    @Test
    void nurAmLaptop() throws Exception {
        mvc.perform(get("/api/rekorde").with(r -> {
            r.setRemoteAddr("192.0.2.44");
            return r;
        })).andExpect(status().isForbidden());
    }

    private ResultActions vorschau(String name, byte[] daten, String ebene, String gebiet) throws Exception {
        var anfrage = multipart("/api/rekorde/vorschau").file(new MockMultipartFile("datei", name, null, daten))
                .param("regelwerk", "DSB").param("runde", "HALLE").param("distanzen", "2");
        if (ebene != null) anfrage.param("ebene", ebene);
        if (gebiet != null) anfrage.param("gebiet", gebiet);
        return mvc.perform(anfrage);
    }

    /** 14 M23: Änderungen außerhalb eines Turniers stehen im Protokoll der Stammdaten. */
    @Test
    void aenderungenStehenImStammprotokoll() throws Exception {
        jdbc.update("DELETE FROM stamm_aenderung");
        long id = id(anlegen(rekord("LAND", "Westfalen", 570, "Alt A", "2019-01-20")).andExpect(status().isOk()));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/rekorde/" + id)
                .contentType(MediaType.APPLICATION_JSON).content(rekord("LAND", "Westfalen", 575, "Alt A", "2019-01-20"))).andExpect(status().isOk());
        mvc.perform(delete("/api/rekorde/" + id)).andExpect(status().isOk());
        mvc.perform(get("/api/rekorde/aenderungen")).andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].feld").value("Rekord gelöscht")).andExpect(jsonPath("$[0].alt").value("575 Ringe, Alt A, 20.01.2019"))
                .andExpect(jsonPath("$[1].feld").value("Ringe")).andExpect(jsonPath("$[1].alt").value("570")).andExpect(jsonPath("$[1].neu").value("575"))
                .andExpect(jsonPath("$[2].feld").value("Rekord angelegt"))
                .andExpect(jsonPath("$[2].betrifft", containsString("Westfalen")));
        // Tablets sehen das Protokoll nicht
        mvc.perform(get("/api/rekorde/aenderungen").with(r -> { r.setRemoteAddr("192.168.178.50"); return r; })).andExpect(status().isForbidden());
    }
}
