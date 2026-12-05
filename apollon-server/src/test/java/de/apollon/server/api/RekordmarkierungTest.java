package de.apollon.server.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rekorde automatisch markieren (07 Aufgabe F2): Ergebnisliste, PDF und Monitor. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:rekordmarkierung;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/rekordmarkierung"})
@AutoConfigureMockMvc
class RekordmarkierungTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    private static final String TURNIER = """
            {"name":"Kreis","typ":"HALLE","datum":"2027-01-16","distanzen":1,"rekorde":true,%s
             "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                        {"bogenart":"RECURVE","altersklasse":"JUNIOREN","geschlecht":"MAENNLICH"}]}
            """;

    private static final String CSV = """
            Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
            Anton;A;BSC;R;m;01.01.1980
            Bert;B;BSC;R;m;01.01.1980
            Carl;C;SV;R;m;01.01.2008
            """;

    @BeforeEach
    void stamm() throws Exception {
        jdbc.update("UPDATE rekord SET abgeloest_durch = NULL");
        jdbc.update("DELETE FROM rekord");
        // Landesrekord Westfalen, Recurve Herren, Halle mit einem Durchgang: 280 Ringe
        mvc.perform(post("/api/rekorde").contentType(MediaType.APPLICATION_JSON).content("""
                {"regelwerk":"DSB","runde":"HALLE","distanzen":1,"bogenklasse":"RECURVE","altersgruppe":"HERREN",
                 "geschlecht":"MAENNLICH","ebene":"LAND","gebiet":"Westfalen","ringe":280,"inhaber":"Alt",
                 "datum":"2020-01-18"}
                """)).andExpect(status().isOk());
    }

    /**
     * Anton schießt 285 und hat einen Landesrekord. Bert stellt ihn mit 280 nur ein, das zählt ohne Einstellung nicht.
     * Carl ist Junior, schlägt mit 281 den Rekord der Herren und bekommt die Markierung der Herren (SpO 0.14).
     */
    @Test
    void landesrekordInListePdfUndMonitor() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, TURNIER.formatted(
                "\"rekordebenen\":[{\"ebene\":\"LAND\",\"gebiet\":\"Westfalen\",\"gleichstand\":false}],"), CSV);
        t.ergebnis("Anton", 1, 285, 20, 5);
        t.ergebnis("Bert", 1, 280, 16, 8);
        t.ergebnis("Carl", 1, 281, 17, 7);

        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.klassen[0].zeilen[?(@.vorname == 'Anton')].rekord", contains("LR")))
                .andExpect(jsonPath("$.klassen[0].zeilen[?(@.vorname == 'Bert')].rekord", contains((Object) null)))
                .andExpect(jsonPath("$.klassen[1].zeilen[?(@.vorname == 'Carl')].rekord", contains("LR (Herren)")));
        mvc.perform(get(t.basis + "/monitor"))
                .andExpect(jsonPath("$.klassen[*].zeilen[?(@.rekord != null)].rekord", containsInAnyOrder("LR", "LR (Herren)")));

        String text = pdfText(mvc.perform(get(t.basis + "/pdf/ERGEBNISLISTE")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("Neue Rekorde: LR = Landesrekord"), text);
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("LR (Herren)"), text);
    }

    /** Ist für die Ebene Gleichstand eingestellt, zählt auch Bert (04_Offene_Fragen Nr. 28). */
    @Test
    void gleichstandEingestellt() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, TURNIER.formatted(
                "\"rekordebenen\":[{\"ebene\":\"LAND\",\"gebiet\":\"westfalen\",\"gleichstand\":true}],"), CSV);
        t.ergebnis("Bert", 1, 280, 16, 8);
        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.klassen[0].zeilen[?(@.vorname == 'Bert')].rekord", contains("LR")));
    }

    /** Ohne gewählte Ebene fragt W1 nach. Ein anderes Gebiet markiert nichts. */
    @Test
    void ebeneWaehlen() throws Exception {
        mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content(TURNIER.formatted("")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Welche Rekorde zählen hier?"));
        mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content(TURNIER.formatted(
                        "\"rekordebenen\":[{\"ebene\":\"KREIS\"}],")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("Für welches Gebiet zählt der Kreisrekord?")));
        TestTurnier t = TestTurnier.mit(mvc, TURNIER.formatted(
                "\"rekordebenen\":[{\"ebene\":\"LAND\",\"gebiet\":\"Hessen\"}],"), CSV);
        mvc.perform(get(t.basis + "/rekordwertung"))
                .andExpect(jsonPath("$.beschreibung").value("LR Hessen"));
        t.ergebnis("Anton", 1, 285, 20, 5);
        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.klassen[*].zeilen[?(@.rekord != null)]", empty()));
    }

    private static String pdfText(byte[] pdf) throws Exception {
        var reader = new org.openpdf.text.pdf.PdfReader(pdf);
        var extraktor = new org.openpdf.text.pdf.parser.PdfTextExtractor(reader);
        StringBuilder text = new StringBuilder();
        for (int s = 1; s <= reader.getNumberOfPages(); s++) text.append(extraktor.getTextFromPage(s));
        return text.toString();
    }
}
