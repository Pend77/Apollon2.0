package de.apollon.server.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
     * Carl ist Junior, schlägt mit ebenfalls 285 den Rekord der Herren und bekommt die Markierung der Herren (SpO 0.14).
     */
    @Test
    void landesrekordInListePdfUndMonitor() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, TURNIER.formatted(
                "\"rekordebenen\":[{\"ebene\":\"LAND\",\"gebiet\":\"Westfalen\",\"gleichstand\":false}],"), CSV);
        t.ergebnis("Anton", 1, 285, 20, 5);
        t.ergebnis("Bert", 1, 280, 16, 8);
        t.ergebnis("Carl", 1, 285, 20, 5);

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

    /** 14 M22 Fund P4: Drei liegen über dem alten Rekord, das Kürzel trägt nur der Beste. Einzel und Mannschaft. */
    @Test
    void nurDasBesteErgebnisTraegtDasKuerzel() throws Exception {
        mvc.perform(post("/api/rekorde").contentType(MediaType.APPLICATION_JSON).content("""
                {"regelwerk":"DSB","runde":"HALLE","distanzen":1,"bogenklasse":"RECURVE","altersgruppe":"HERREN",
                 "geschlecht":"MAENNLICH","mannschaft":true,"ebene":"LAND","gebiet":"Westfalen","ringe":800,"inhaber":"Alt",
                 "datum":"2020-01-18"}
                """)).andExpect(status().isOk());
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n");
        for (String verein : new String[]{"BSC", "SV", "TV"}) {
            for (int i = 1; i <= 3; i++) csv.append(verein).append(i).append(";X;").append(verein).append(";R;m;01.01.1980\n");
        }
        TestTurnier t = TestTurnier.mit(mvc, TURNIER.formatted(
                "\"rekordebenen\":[{\"ebene\":\"LAND\",\"gebiet\":\"Westfalen\",\"gleichstand\":false}],"), csv.toString());
        for (String verein : new String[]{"BSC", "SV", "TV"}) {
            mvc.perform(post(t.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + verein
                    + "\",\"teilnehmer\":[" + t.ids.get(verein + "1") + "," + t.ids.get(verein + "2") + "," + t.ids.get(verein + "3") + "]}"))
                    .andExpect(status().is2xxSuccessful());
        }
        // Über 280 liegen drei: 288, 285 und 283. Mannschaften 828, 823 und 819, alle über 800
        int[][] ringe = {{288, 270, 270}, {285, 269, 269}, {283, 268, 268}};
        String[] vereine = {"BSC", "SV", "TV"};
        for (int v = 0; v < 3; v++) for (int i = 0; i < 3; i++) {
            int r = ringe[v][i];
            int zehner = Math.max(0, r - 270);
            t.ergebnis(vereine[v] + (i + 1), 1, r, zehner, r >= 270 ? 30 - zehner : r - 240);
        }

        for (String pfad : new String[]{"/ergebnisse", "/ergebnisse?durchgang=1"}) {
            mvc.perform(get(t.basis + pfad))
                    .andExpect(jsonPath("$.klassen[*].zeilen[?(@.rekord != null)].vorname", contains("BSC1")))
                    .andExpect(jsonPath("$.mannschaften[*].zeilen[?(@.rekord != null)].name", contains("BSC")));
        }
        mvc.perform(get(t.basis + "/monitor"))
                .andExpect(jsonPath("$.klassen[*].zeilen[?(@.rekord != null)].name", contains("BSC1 X")));
        // Station 8 nennt weiter alle und sagt, wer übertroffen wurde
        mvc.perform(get(t.basis + "/neue-rekorde")).andExpect(jsonPath("$.rekorde.length()").value(6));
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

    /**
     * 07 F3: W8 zeigt die neuen Rekorde mit altem und neuem Wert. Vorgeschlagen ist nur der beste, übernommen wird erst
     * nach dem Abschluss. Die Übernahme steht im Änderungsprotokoll und macht keinen Vermerk auf der Ergebnisliste.
     */
    @Test
    void neueRekordeUebernehmen() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, TURNIER.formatted(
                "\"rekordebenen\":[{\"ebene\":\"LAND\",\"gebiet\":\"Westfalen\",\"gleichstand\":false}],"), CSV);
        t.ergebnis("Anton", 1, 285, 20, 5);
        t.ergebnis("Bert", 1, 282, 17, 9);
        t.ergebnis("Carl", 1, 281, 17, 7);

        String basis = t.basis + "/neue-rekorde";
        mvc.perform(get(basis))
                .andExpect(jsonPath("$.abgeschlossen").value(false))
                .andExpect(jsonPath("$.rekorde.length()").value(3))
                .andExpect(jsonPath("$.rekorde[?(@.inhaber == 'Anton A')].vorgeschlagen", contains(true)))
                .andExpect(jsonPath("$.rekorde[?(@.inhaber == 'Anton A')].bisherRinge", contains(280)))
                .andExpect(jsonPath("$.rekorde[?(@.inhaber == 'Bert B')].hinweis",
                        contains("Im selben Turnier übertroffen von Anton A (285).")))
                .andExpect(jsonPath("$.rekorde[?(@.inhaber == 'Carl C')].klasse", contains("Recurve Herren")));
        String kennung = com.jayway.jsonpath.JsonPath.<java.util.List<String>>read(
                t.json(basis), "$.rekorde[?(@.inhaber == 'Anton A')].kennung").get(0);
        String auswahl = "{\"kennungen\":[\"" + kennung.replace("\\", "\\\\").replace("\"", "\\\"") + "\"]}";

        mvc.perform(post(basis + "/uebernehmen").contentType(MediaType.APPLICATION_JSON).content(auswahl))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("erst nach dem Abschluss")));
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        mvc.perform(post(basis + "/uebernehmen").contentType(MediaType.APPLICATION_JSON).content(auswahl))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rekorde[?(@.inhaber == 'Anton A')].uebernommen", contains(true)))
                .andExpect(jsonPath("$.rekorde[?(@.inhaber == 'Bert B')].uebernommen", contains(false)));
        // Zweimal übernehmen legt keinen zweiten Rekord an
        mvc.perform(post(basis + "/uebernehmen").contentType(MediaType.APPLICATION_JSON).content(auswahl))
                .andExpect(status().isOk());

        mvc.perform(get("/api/rekorde").param("abgeloeste", "true"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.inhaber == 'Anton A')].abgeloestDurch", contains((Object) null)))
                .andExpect(jsonPath("$[?(@.inhaber == 'Alt')].abgeloestText", contains(containsString("Anton A (285)"))));
        // Das Turnier prüft weiter gegen den Rekord, der an seinem Tag galt
        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.klassen[0].zeilen[?(@.vorname == 'Anton')].rekord", contains("LR")))
                .andExpect(jsonPath("$.geaendertNachAbschluss").value((Object) null));
        mvc.perform(get(t.basis + "/aenderungen"))
                .andExpect(jsonPath("$.eintraege[?(@.art == 'REKORD')].betrifft", contains("Anton A")))
                .andExpect(jsonPath("$.pruefung.unveraendert").value(true));

        String text = pdfText(mvc.perform(get(t.basis + "/pdf/REKORDE")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("Rekordliste alt und neu"), text);
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("im Stamm"), text);
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("übertroffen"), text);
    }

    /** 13 B6: Wird das Ergebnis nach der Übernahme korrigiert, meldet W8 den Rekord und das Büro nimmt ihn zurück. */
    @Test
    void uebernommenerRekordNachKorrektur() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, TURNIER.formatted(
                "\"rekordebenen\":[{\"ebene\":\"LAND\",\"gebiet\":\"Westfalen\",\"gleichstand\":false}],"), CSV);
        t.ergebnis("Anton", 1, 285, 20, 5);
        t.ergebnis("Bert", 1, 270, 5, 20);
        t.ergebnis("Carl", 1, 270, 5, 20);
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        String basis = t.basis + "/neue-rekorde";
        String kennung = com.jayway.jsonpath.JsonPath.read(t.json(basis), "$.rekorde[0].kennung");
        mvc.perform(post(basis + "/uebernehmen").contentType(MediaType.APPLICATION_JSON).content("{\"kennungen\":[\"" + kennung + "\"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ueberholt", empty()));
        int id = com.jayway.jsonpath.JsonPath.<java.util.List<Integer>>read(t.json("/api/rekorde"), "$[?(@.inhaber == 'Anton A')].id").get(0);
        // Passt der Rekord noch, bleibt er
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(basis + "/" + id))
                .andExpect(status().isBadRequest());

        t.ergebnisMit("Anton", 1, 279, 19, 8, "Zettel falsch gelesen", true).andExpect(status().isOk());
        mvc.perform(get(basis)).andExpect(jsonPath("$.rekorde", empty()))
                .andExpect(jsonPath("$.ueberholt[*].inhaber", contains("Anton A")))
                .andExpect(jsonPath("$.ueberholt[0].grund").value(containsString("nicht mehr in den Ergebnissen")));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(basis + "/" + id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ueberholt", empty()));
        // Der alte Rekord gilt wieder, beides steht im Protokoll
        mvc.perform(get("/api/rekorde")).andExpect(jsonPath("$[*].inhaber", contains("Alt")));
        mvc.perform(get(t.basis + "/aenderungen"))
                .andExpect(jsonPath("$.eintraege[?(@.art == 'REKORD')].betrifft", contains("Anton A", "Anton A")))
                .andExpect(jsonPath("$.pruefung.unveraendert").value(true));
    }

    /** 13 B7, SpO 0.14.2: Vereinsmannschaften, die Apollon bildet, stellen Mannschaftsrekorde in ihrer Klasse auf. */
    @Test
    void gebildeteVereinsmannschaft() throws Exception {
        mvc.perform(post("/api/rekorde").contentType(MediaType.APPLICATION_JSON).content("""
                {"regelwerk":"DSB","runde":"HALLE","distanzen":1,"bogenklasse":"RECURVE","altersgruppe":"HERREN",
                 "geschlecht":"MAENNLICH","mannschaft":true,"ebene":"LAND","gebiet":"Westfalen","ringe":800,"inhaber":"Alt",
                 "datum":"2020-01-18"}
                """)).andExpect(status().isOk());
        TestTurnier t = TestTurnier.mit(mvc, TURNIER.formatted("\"mannschaften\":true,\"vereinsmannschaften\":true,"
                + "\"rekordebenen\":[{\"ebene\":\"LAND\",\"gebiet\":\"Westfalen\",\"gleichstand\":false}],"), """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;R;m;01.01.1980
                Bert;B;BSC;R;m;01.01.1980
                Carl;C;BSC;R;m;01.01.1980
                """);
        for (String n : new String[]{"Anton", "Bert", "Carl"}) t.ergebnis(n, 1, 275, 5, 25);
        mvc.perform(post(t.basis + "/gleichstaende/vereinsmannschaften")).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.mannschaften[*].zeilen[*].rekord", contains("LR")));
    }

    /** 13 B7: Im Feld von World Archery mischt die Mannschaft die Bogenarten, ihr Rekord gilt für „Alle Bogenarten“. */
    @Test
    void mannschaftAusVerschiedenenBogenarten() throws Exception {
        String rekord = """
                {"regelwerk":"WA","runde":"FELD","distanzen":null,"bogenklasse":"ALLE","altersgruppe":"ALLGEMEIN",
                 "geschlecht":"MAENNLICH","mannschaft":%s,"ebene":"LAND","gebiet":"Westfalen","ringe":600,"inhaber":"Alt",
                 "datum":"2020-01-18"}
                """;
        mvc.perform(post("/api/rekorde").contentType(MediaType.APPLICATION_JSON).content(rekord.formatted("false")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("nur für Mannschaften")));
        mvc.perform(post("/api/rekorde").contentType(MediaType.APPLICATION_JSON).content(rekord.formatted("true")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.klasseName").value("Alle Bogenarten Herren"));
        mvc.perform(get("/api/rekorde/auswahl"))
                .andExpect(jsonPath("$..bogenklassen[?(@.schluessel == 'ALLE')].name", contains("Alle Bogenarten")));
    }

    private static String pdfText(byte[] pdf) throws Exception {
        var reader = new org.openpdf.text.pdf.PdfReader(pdf);
        var extraktor = new org.openpdf.text.pdf.parser.PdfTextExtractor(reader);
        StringBuilder text = new StringBuilder();
        for (int s = 1; s <= reader.getNumberOfPages(); s++) text.append(extraktor.getTextFromPage(s));
        return text.toString();
    }
}
