package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Mixed-Teams nur noch auf Antrag, auch aus zwei Vereinen (04 Nr. 89 bis 91). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:mixedteam;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/mixedteam"})
@AutoConfigureMockMvc
class MixedTeamTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    private static final String NORD = "SV Nord";
    /** So lang, dass Name und Verein des Teams die früheren Spaltenbreiten sprengen. */
    private static final String SUED = "Königlich privilegierte Schützengesellschaft Süd von 1862 und Bogensportfreunde Oberes Tal im Turn- und Sportverein Musterhausen an der Beispielach";
    private static final String BEIDE = NORD + " / " + SUED;

    @BeforeEach
    void leer() {
        for (String t : List.of("aenderung", "aushang", "ergebnis_protokoll", "ergebnis", "finalmatch", "mannschaft_mitglied", "mannschaft",
                "teilnehmer", "turnier_rekordwertung", "klasse", "durchgang", "turnier", "stamm_aenderung", "rekord", "hoehermeldung", "schuetze", "verein")) {
            jdbc.update("DELETE FROM " + t);
        }
    }

    private static final String FREI = """
            {"name":"Mixed","typ":"FREILUFT","datum":"2027-06-05","distanzen":2,"finale":true,"mannschaften":true,%s
             "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":0},
                        {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH","finalgroesse":0},
                        {"bogenart":"RECURVE","altersklasse":"MASTER","geschlecht":"MAENNLICH","finalgroesse":0}]}
            """;

    private TestTurnier turnier(String zusatz) throws Exception {
        String csv = """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anna;A;%1$s;R;w;01.01.1995
                Berta;B;SV C;R;w;01.01.1995
                Cora;C;SV C;R;w;01.01.1995
                Dora;D;;R;w;01.01.1995
                Alf;A;%2$s;R;m;01.01.1995
                Ben;B;SV C;R;m;01.01.1995
                Carl;C;%1$s;R;m;01.01.1995
                Dirk;D;;R;m;01.01.1995
                Max;M;%1$s;R;m;01.01.1970
                """.formatted(NORD, SUED);
        return TestTurnier.mit(mvc, FREI.formatted(zusatz), csv);
    }

    private ResultActions team(TestTurnier t, String name, String... wer) throws Exception {
        String ids = Arrays.stream(wer).map(w -> String.valueOf(t.ids.get(w))).collect(Collectors.joining(","));
        return mvc.perform(post(t.basis + "/mannschaften/mixed").contentType(MediaType.APPLICATION_JSON)
                .content("{\"teilnehmer\":[" + ids + "]" + (name == null ? "" : ",\"name\":\"" + name + "\"") + "}"));
    }

    private void vierTeams(TestTurnier t) throws Exception {
        team(t, null, "Anna", "Alf").andExpect(status().isCreated());
        team(t, null, "Berta", "Ben").andExpect(status().isCreated());
        team(t, null, "Cora", "Carl").andExpect(status().isCreated());
        team(t, "Wild", "Dora", "Dirk").andExpect(status().isCreated());
    }

    private void ergebnisse(TestTurnier t) throws Exception {
        int ringe = 300;
        for (String paar : List.of("Anna,Alf", "Berta,Ben", "Cora,Carl", "Dora,Dirk", "Max")) {
            for (String w : paar.split(",")) for (int d = 1; d <= 2; d++) t.ergebnis(w, d, ringe, 10, 4);
            ringe -= 10;
        }
        t.amtlich();
    }

    private String text(String pfad) throws Exception {
        byte[] pdf = mvc.perform(get(pfad)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        Files.createDirectories(Path.of("target/mixed-pdf"));
        Files.write(Path.of("target/mixed-pdf", pfad.replaceAll(".*/pdf/", "").replaceAll("\\W+", "_") + ".pdf"), pdf);
        PdfReader r = new PdfReader(pdf);
        StringBuilder s = new StringBuilder();
        for (int i = 1; i <= r.getNumberOfPages(); i++) s.append(new PdfTextExtractor(r).getTextFromPage(i)).append('\n');
        return s.toString().replaceAll("\\s+", " ");
    }

    private void abschliessen(TestTurnier t) throws Exception {
        mvc.perform(post(t.basis + "/abschliessen").contentType(MediaType.APPLICATION_JSON).content("{\"abgeschlossen\":true}"))
                .andExpect(status().is2xxSuccessful());
    }

    private long verein(String name) {
        return jdbc.queryForObject("SELECT id FROM verein WHERE name = ?", Long.class, name);
    }

    @Test
    void auchAusVerschiedenenUndOhneVerein() throws Exception {
        TestTurnier t = turnier("");
        // Die Frau steht vorn, egal in welcher Reihenfolge gewählt wurde
        team(t, null, "Alf", "Anna").andExpect(status().isCreated()).andExpect(jsonPath("$.name").value(BEIDE + " Recurve Mixed"))
                .andExpect(jsonPath("$.verein").value(BEIDE)).andExpect(jsonPath("$.automatisch").value(false))
                .andExpect(jsonPath("$.hinweis").doesNotExist());
        team(t, null, "Dora", "Dirk").andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Recurve Mixed"));
        team(t, null, "Berta", "Ben").andExpect(status().isCreated()).andExpect(jsonPath("$.verein").value("SV C"));
        team(t, null, "Cora", "Alf").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Alf A schießt schon im Mixed-Team")));
        team(t, null, "Cora", "Max").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("dieselbe Bogenart und Altersklasse")));
        team(t, null, "Alf", "Ben").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("aus einer Frau und einem Mann")));
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.mixed.teams.length()").value(3))
                .andExpect(jsonPath("$.klassen[0].mixedgruppe").value("RECURVE|HERREN"))
                .andExpect(jsonPath("$.klassen[1].mixedgruppe").value("RECURVE|HERREN"));
    }

    /** SpO 0.7.2.2: Bei einer Meisterschaft nach DSB weist Apollon darauf hin, das Team entsteht trotzdem. */
    @Test
    void hinweisBeiMeisterschaft() throws Exception {
        TestTurnier t = turnier("\"meisterschaft\":true,\"ebene\":\"LAND\",");
        team(t, null, "Anna", "Alf").andExpect(status().isCreated()).andExpect(jsonPath("$.hinweis", containsString("SpO 0.7.2.2")));
        team(t, null, "Berta", "Ben").andExpect(status().isCreated()).andExpect(jsonPath("$.hinweis").doesNotExist());
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.mixed.teams[?(@.verein == '" + BEIDE + "')].hinweis", org.hamcrest.Matchers.hasSize(1)));
    }

    /** Ohne Antrag kein Mixed-Finale: Es bleibt nichts offen, und es gibt keinen Weg, Teams automatisch zu bilden. */
    @Test
    void ohneAntragBleibtNichtsOffen() throws Exception {
        TestTurnier t = turnier("");
        ergebnisse(t);
        mvc.perform(post(t.basis + "/gleichstaende/mixed")).andExpect(status().is4xxClientError());
        mvc.perform(get(t.basis + "/gleichstaende")).andExpect(jsonPath("$.klassen[?(@.wettbewerb == 'MIXED')]", org.hamcrest.Matchers.empty()));
        String ablauf = t.json(t.basis + "/ablauf");
        assertEquals(List.of("GRUEN", "GRUEN"), JsonPath.read(ablauf, "$.stationen[?(@.nummer == 6 || @.nummer == 7)].ampel"), ablauf);
        mvc.perform(get(t.basis + "/finale")).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(t.basis + "/ergebnisse")).andExpect(jsonPath("$.offeneFinals", org.hamcrest.Matchers.empty()))
                .andExpect(jsonPath("$.mannschaften", org.hamcrest.Matchers.empty()));
    }


    /** Teams aus älteren Versionen bleiben, niemand kommt still in ein zweites, und sie lassen sich auflösen. */
    @Test
    void frueherAutomatischGebildeteBleiben() throws Exception {
        TestTurnier t = turnier("");
        team(t, null, "Berta", "Ben").andExpect(status().isCreated());
        jdbc.update("UPDATE mannschaft SET automatisch = TRUE");
        team(t, null, "Anna", "Ben").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Ben B schießt schon im Mixed-Team SV C Recurve Mixed")));
        // Es wird nicht mehr neu gebildet, also darf ein Klassenwechsel es nicht sprengen
        mvc.perform(put(t.basis + "/teilnehmer/" + t.ids.get("Max") + "/hoehermeldung").contentType(MediaType.APPLICATION_JSON)
                .content("{\"altersklasse\":\"HERREN\"}")).andExpect(status().is2xxSuccessful());
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.mixed.teams.length()").value(1))
                .andExpect(jsonPath("$.mixed.teams[0].automatisch").value(true));
        long id = ((Number) JsonPath.read(t.json(t.basis + "/teilnehmer"), "$.mixed.teams[0].id")).longValue();
        mvc.perform(delete(t.basis + "/mannschaften/" + id)).andExpect(status().isNoContent());
        team(t, null, "Anna", "Ben").andExpect(status().isCreated());
    }

    private String verein(TestTurnier t, String team) throws Exception {
        return JsonPath.<List<String>>read(t.json(t.basis + "/ergebnisse"), "$.mannschaften[*].zeilen[?(@.name == '" + team + "')].verein").get(0);
    }

    /** Vom Antrag bis zur Urkunde: Überall, wo ein Verein steht, stehen beide. */
    @Test
    void beideVereineInAllenAusgaben() throws Exception {
        TestTurnier t = turnier("");
        // Ein eigener Name nennt die Vereine nicht, dann stehen sie dabei
        team(t, "Die Zwei", "Anna", "Alf").andExpect(status().isCreated()).andExpect(jsonPath("$.verein").value(BEIDE));
        team(t, null, "Berta", "Ben").andExpect(status().isCreated());
        team(t, null, "Cora", "Carl").andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("SV C / SV Nord Recurve Mixed"));
        team(t, "Wild", "Dora", "Dirk").andExpect(status().isCreated());
        ergebnisse(t);

        mvc.perform(post(t.basis + "/finale/1/erstellen?wettbewerb=MIXED")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].runden[0].matches[0].a.name").value("Die Zwei"))
                .andExpect(jsonPath("$[0].runden[0].matches[0].a.verein").value(BEIDE));
        mvc.perform(get(t.basis + "/finalbaum")).andExpect(jsonPath("$.baeume[0].runden[0].matches[0].a.vereinszusatz").value(BEIDE))
                // Steht der Verein schon im Namen, nennt ihn der Baum nicht noch einmal
                .andExpect(jsonPath("$.baeume[0].runden[0].matches[1].a.vereinszusatz").doesNotExist());
        // Ein Blatt je Match, auch mit langen Namen
        String zettel = text(t.basis + "/pdf/FINALZETTEL?klasse=1&wettbewerb=MIXED&runde=1");
        assertTrue(zettel.contains("Setzplatz 1, SV Nord / Königlich") && zettel.contains("Seite 1 von 2") && zettel.contains("Seite 2 von 2"), zettel);
        assertTrue(text(t.basis + "/pdf/ERGEBNISLISTE").contains(BEIDE));
        assertTrue(text(t.basis + "/pdf/SIEGEREHRUNG").contains(BEIDE));
        String urkunden = text(t.basis + "/pdf/URKUNDEN?bis=1");
        assertTrue(urkunden.contains("Die Zwei") && urkunden.contains(BEIDE), urkunden);
        assertTrue(text(t.basis + "/pdf/URKUNDEN?bis=1&jeMitglied=true").contains(BEIDE));
        mvc.perform(get(t.basis + "/ergebnisse")).andExpect(jsonPath("$.mannschaften[0].zeilen[0].vereinszusatz").value(BEIDE));
        jdbc.update("UPDATE verein SET vereinsnummer = '4711' WHERE name = ?", NORD);
        String csv = new String(mvc.perform(get(t.basis + "/export/apollon-mannschaft?art=CSV")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray(), java.nio.charset.Charset.forName("windows-1252"));
        assertTrue(csv.contains("4711 / -"), csv);
    }

    /** Zwei Teams mit den längsten Namen, die möglich sind: Der Finalzettel bleibt ein Blatt je Match. */
    @Test
    void laengsteNamenPassenAufEinBlatt() throws Exception {
        TestTurnier t = turnier("");
        vierTeams(t);
        ergebnisse(t);
        String wort = "Schützenverein ".repeat(10).trim();
        jdbc.update("UPDATE verein SET name = ? WHERE name = ?", wort.substring(0, 148) + " N", NORD);
        jdbc.update("UPDATE verein SET name = ? WHERE name = ?", wort.substring(0, 148) + " S", SUED);
        jdbc.update("UPDATE mannschaft SET name = ? WHERE name LIKE '%Mixed'", wort + "N / " + wort + "S Recurve Mixed");
        mvc.perform(post(t.basis + "/finale/1/erstellen?wettbewerb=MIXED")).andExpect(status().isOk());
        String z = text(t.basis + "/pdf/FINALZETTEL?klasse=1&wettbewerb=MIXED&runde=1&papier=true");
        assertTrue(z.contains("Seite 4 von 4"), z);
    }

    @Test
    void nachDemAbschlussBleibenDieVereineVonDamals() throws Exception {
        TestTurnier t = turnier("");
        vierTeams(t);
        String name = BEIDE + " Recurve Mixed";
        ergebnisse(t);

        // Offenes Turnier: Der neue Name gilt sofort. Die Liste hängt schon aus, also mit Begründung
        mvc.perform(put("/api/stammpflege/vereine/" + verein(NORD)).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"SV Norden\"}")
                        .header("X-Apollon-Grund", "Umbenannt"))
                .andExpect(status().is2xxSuccessful());
        assertEquals("SV Norden / " + SUED, verein(t, name));
        abschliessen(t);

        mvc.perform(put("/api/stammpflege/vereine/" + verein("SV Norden")).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"SV Anders\"}"))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(get("/api/stammpflege/vereine/zusammenfuehren?bleibt=" + verein("SV Anders") + "&weg=" + verein(SUED)))
                .andExpect(jsonPath("$.mannschaften").value(1));
        mvc.perform(post("/api/stammpflege/vereine/zusammenfuehren").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bleibt\":" + verein("SV Anders") + ",\"weg\":" + verein(SUED) + "}")).andExpect(status().is2xxSuccessful());
        assertEquals("SV Norden / " + SUED, verein(t, name));
        jdbc.update("UPDATE schuetze SET verein_id = NULL");
        mvc.perform(delete("/api/stammpflege/vereine/" + verein("SV Anders"))).andExpect(status().is2xxSuccessful());
        assertEquals("SV Norden / " + SUED, verein(t, name));
    }

    /** Zusammengeführt vor dem Abschluss: Aus zwei Vereinen wird einer. */
    @Test
    void zusammengefuehrteVereineStehenEinmal() throws Exception {
        TestTurnier t = turnier("");
        team(t, "Die Zwei", "Anna", "Alf").andExpect(status().isCreated());
        t.ergebnis("Anna", 1, 280, 10, 4);
        mvc.perform(post("/api/stammpflege/vereine/zusammenfuehren").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bleibt\":" + verein(NORD) + ",\"weg\":" + verein(SUED) + "}")).andExpect(status().is2xxSuccessful());
        assertEquals(NORD, verein(t, "Die Zwei"));
    }

    /** Wird der Verein nach dem Abschluss in W2 berichtigt, gilt das wie beim Schützen auch für sein Team. */
    @Test
    void berichtigterVereinNachDemAbschluss() throws Exception {
        TestTurnier t = turnier("");
        team(t, "Die Zwei", "Anna", "Alf").andExpect(status().isCreated());
        ergebnisse(t);
        abschliessen(t);
        mvc.perform(put(t.basis + "/teilnehmer/" + t.ids.get("Alf")).contentType(MediaType.APPLICATION_JSON).content("{\"verein\":\"SV Neu\"}")
                .header("X-Apollon-Grund", "Falscher%20Verein").header("X-Apollon-Bestaetigt", "true")).andExpect(status().isOk());
        assertEquals("SV Nord / SV Neu", verein(t, "Die Zwei"));
    }

    /** SpO 0.14.2: Ein Mannschaftsrekord gehört einem Verein. Teams aus zwei Vereinen bekommen keinen. */
    @Test
    void keinRekordFuerZweiVereine() throws Exception {
        mvc.perform(post("/api/rekorde").contentType(MediaType.APPLICATION_JSON).content("""
                {"regelwerk":"DSB","runde":"FREILUFT","distanzen":2,"bogenklasse":"RECURVE","altersgruppe":"HERREN",
                 "geschlecht":"GEMISCHT","mannschaft":true,"ebene":"LAND","gebiet":"Westfalen","ringe":900,"inhaber":"Alt",
                 "datum":"2020-01-18"}
                """)).andExpect(status().isOk());
        TestTurnier t = turnier("\"rekorde\":true,\"rekordebenen\":[{\"ebene\":\"LAND\",\"gebiet\":\"Westfalen\",\"gleichstand\":false}],");
        vierTeams(t);
        ergebnisse(t);
        // Alle vier liegen über 900 Ringen, das beste aus zwei Vereinen. Den Rekord hat das Team des SV C
        String erwartet = "SV C Recurve Mixed";
        String e = t.json(t.basis + "/ergebnisse");
        assertEquals(List.of(erwartet), JsonPath.read(e, "$.mannschaften[*].zeilen[?(@.rekord != null)].name"));
        abschliessen(t);
        // Auch wenn die Vereine später einer werden, gab es damals keinen
        mvc.perform(post("/api/stammpflege/vereine/zusammenfuehren").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bleibt\":" + verein(NORD) + ",\"weg\":" + verein(SUED) + "}")).andExpect(status().is2xxSuccessful());
        assertEquals(List.of(erwartet), JsonPath.read(t.json(t.basis + "/ergebnisse"), "$.mannschaften[*].zeilen[?(@.rekord != null)].name"));
    }

    /** Auch früher automatisch gebildete Teams gehen in die zweite Runde mit, denn niemand bildet sie dort neu. */
    @Test
    void zweiteRundeNimmtAlleTeamsMit() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Feld","typ":"FELD","regelwerk":"WA","runde":"FELD","datum":"2027-05-08","distanzen":1,"finale":true,"mannschaften":true,
                 "mannschaftsregel":"SPO","klassen":[{"bogenklasse":"RECURVE","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH","finalgroesse":0},
                            {"bogenklasse":"RECURVE","altersgruppe":"ALLGEMEIN","geschlecht":"WEIBLICH","finalgroesse":0}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anna;A;SV Nord;R;w;01.01.1995
                Alf;A;SV Ost;R;m;01.01.1995
                """);
        team(t, null, "Anna", "Alf").andExpect(status().isCreated());
        jdbc.update("UPDATE mannschaft SET automatisch = TRUE");
        t.ergebnis("Anna", 1, 100, 1, 1);
        t.ergebnis("Alf", 1, 100, 1, 1);
        String z = mvc.perform(post(t.basis + "/zweite-runde").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Tag 2\",\"datum\":\"2027-05-09\"}"))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = ((Number) JsonPath.read(z, "$.id")).longValue();
        mvc.perform(get("/api/turnier/" + id + "/teilnehmer")).andExpect(jsonPath("$.mixed.teams[0].verein").value("SV Nord / SV Ost"));
        assertFalse(z.isBlank());
    }
}
