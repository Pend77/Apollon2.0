package de.apollon.server.api;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Limitzahlen der nächsten Meisterschaft pflegen und einlesen (07 Aufgabe E2). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:limitzahlen;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/limitzahlen"})
@AutoConfigureMockMvc
class LimitzahlTest {

    @Autowired
    MockMvc mvc;

    TestTurnier t;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Bezirk","typ":"HALLE","datum":"2027-01-16","distanzen":1,"meisterschaft":true,"ebene":"BEZIRK",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                            {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;R;m;01.01.1980
                """);
    }

    private ResultActions vorschau(String name, byte[] daten) throws Exception {
        return mvc.perform(multipart(t.basis + "/limitzahlen/vorschau").file(new MockMultipartFile("datei", name, null, daten)));
    }

    /** CSV mit 3 Klassen, eine unbekannt: 2 Treffer und eine offene Zeile. Speichern ohne Klärung wird abgewiesen. */
    @Test
    void csvMitOffenerZeile() throws Exception {
        String csv = "Klasse;Limit;Plätze\nRecurve Herren;560;40\nRecurve Damen;540;\nBlankbogen Herren;480;12\n";
        vorschau("limits.csv", csv.getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offen").value(1))
                .andExpect(jsonPath("$.zeilen[0].klasse").value(1))
                .andExpect(jsonPath("$.zeilen[0].grund").value("NAME"))
                .andExpect(jsonPath("$.zeilen[1].klasse").value(2))
                .andExpect(jsonPath("$.zeilen[2].klasse").isEmpty())
                .andExpect(jsonPath("$.zeilen[2].grund").value("OFFEN"));

        String ohneKlaerung = """
                {"zeilen":[{"text":"Recurve Herren","klasse":1,"ringe":560,"plaetze":40},
                           {"text":"Recurve Damen","klasse":2,"ringe":540},
                           {"text":"Blankbogen Herren","ringe":480,"plaetze":12}]}""";
        mvc.perform(post(t.basis + "/limitzahlen/uebernehmen").contentType(MediaType.APPLICATION_JSON).content(ohneKlaerung))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Blankbogen Herren")));
        mvc.perform(get(t.basis + "/limitzahlen")).andExpect(jsonPath("$[0].ringe").isEmpty());

        mvc.perform(post(t.basis + "/limitzahlen/uebernehmen").contentType(MediaType.APPLICATION_JSON)
                        .content(ohneKlaerung.replace("\"plaetze\":12}", "\"plaetze\":12,\"ignorieren\":true}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ringe").value(560))
                .andExpect(jsonPath("$[0].plaetze").value(40))
                .andExpect(jsonPath("$[1].ringe").value(540));
    }

    /** Eine von Hand gewählte Klasse wird gemerkt und beim nächsten Einlesen wieder zugeordnet. */
    @Test
    void zuordnungWirdGemerkt() throws Exception {
        mvc.perform(post(t.basis + "/limitzahlen/uebernehmen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"zeilen\":[{\"text\":\"RC Frauen offen\",\"klasse\":2,\"ringe\":530,\"vonHand\":true}]}"))
                .andExpect(status().isOk());
        vorschau("limits.csv", "Klasse;Limit\nRc frauen OFFEN;535\n".getBytes(StandardCharsets.UTF_8))
                .andExpect(jsonPath("$.zeilen[0].klasse").value(2))
                .andExpect(jsonPath("$.zeilen[0].grund").value("GEMERKT"))
                .andExpect(jsonPath("$.zeilen[0].bisher").value(530))
                .andExpect(jsonPath("$.zeilen[0].abweichung").value(true));
    }

    /** Excel über Apache POI, Zahlen kommen als Zahlen. Direkte Pflege in der Tabelle. */
    @Test
    void excelUndDirektePflege() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            var blatt = wb.createSheet("Limits");
            var kopf = blatt.createRow(0);
            kopf.createCell(0).setCellValue("Klasse");
            kopf.createCell(1).setCellValue("Limitzahl");
            var z = blatt.createRow(1);
            z.createCell(0).setCellValue("Recurve Herren");
            z.createCell(1).setCellValue(555);
            wb.write(out);
        }
        vorschau("limits.xlsx", out.toByteArray())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zeilen[0].klasse").value(1))
                .andExpect(jsonPath("$.zeilen[0].ringe").value(555));

        mvc.perform(put(t.basis + "/limitzahlen").contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"nummer\":2,\"ringe\":520,\"plaetze\":8}]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].ringe").value(520))
                .andExpect(jsonPath("$[1].plaetze").value(8));
        vorschau("limits.pdf", new byte[]{1, 2, 3})
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("erst mit der KI")));
    }

    /** 14 M23: Eine geänderte Limitzahl steht mit altem und neuem Wert im Protokoll, unveränderte nicht. */
    @Test
    void aenderungStehtImProtokoll() throws Exception {
        String weg = t.basis + "/limitzahlen";
        mvc.perform(put(weg).contentType(MediaType.APPLICATION_JSON).content("[{\"nummer\":1,\"ringe\":520,\"plaetze\":8}]")).andExpect(status().isOk());
        t.ergebnis("Anton", 1, 259, 10, 10);
        mvc.perform(put(weg).contentType(MediaType.APPLICATION_JSON).content("[{\"nummer\":1,\"ringe\":530,\"plaetze\":8}]")).andExpect(status().isOk());
        String p = t.json(t.basis + "/aenderungen");
        java.util.List<java.util.Map<String, Object>> l = com.jayway.jsonpath.JsonPath.read(p, "$.eintraege[?(@.art == 'TURNIER')]");
        org.junit.jupiter.api.Assertions.assertEquals(1, l.size(), p);
        org.junit.jupiter.api.Assertions.assertEquals("Limit der nächsten Meisterschaft", l.get(0).get("feld"));
        org.junit.jupiter.api.Assertions.assertEquals("520", l.get(0).get("alt"));
        org.junit.jupiter.api.Assertions.assertEquals("530", l.get(0).get("neu"));
        // Nach dem Abschluss wie jede Änderung nur mit Begründung, sonst bleibt der alte Wert
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        mvc.perform(put(weg).contentType(MediaType.APPLICATION_JSON).content("[{\"nummer\":1,\"ringe\":540,\"plaetze\":8}]"))
                .andExpect(status().isPreconditionRequired());
        mvc.perform(get(weg)).andExpect(jsonPath("$[0].ringe").value(530));
        mvc.perform(put(weg).contentType(MediaType.APPLICATION_JSON).content("[{\"nummer\":1,\"ringe\":540,\"plaetze\":8}]")
                .header("X-Apollon-Grund", "Neue+Liste").header("X-Apollon-Bestaetigt", "true")).andExpect(status().isOk());
    }
}
