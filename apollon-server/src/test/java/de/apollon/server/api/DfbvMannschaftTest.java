package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 14 M19: Mixed Mannschaft zu fünft (DFBV 7.1.2) und Limit für den Meistertitel (8.1.2) über die echte API. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:dfbvmannschaft;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/dfbvmannschaft"})
@AutoConfigureMockMvc
class DfbvMannschaftTest {

    @Autowired
    MockMvc mvc;

    private TestTurnier dm() throws Exception {
        return TestTurnier.mit(mvc, """
                {"name":"DM Halle","typ":"HALLE","regelwerk":"IFAA","runde":"HALLE","datum":"2026-12-12",
                 "meisterschaft":true,"ebene":"DEUTSCH","mannschaften":true,
                 "klassen":[{"bogenklasse":"FU","altersgruppe":"ERWACHSENE","geschlecht":"MAENNLICH"},
                            {"bogenklasse":"BB_R","altersgruppe":"ERWACHSENE","geschlecht":"MAENNLICH"},
                            {"bogenklasse":"LB","altersgruppe":"ERWACHSENE","geschlecht":"WEIBLICH"},
                            {"bogenklasse":"LB","altersgruppe":"SCHUELER","geschlecht":"WEIBLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum;Passnummer
                Anton;A;BSC;Freestyle Unlimited;m;01.01.1980;1
                Bert;B;BSC;Freestyle Unlimited;m;01.01.1980;2
                Carl;C;SV;Barebow Recurve;m;01.01.1980;3
                Dirk;D;SV;Barebow Recurve;m;01.01.1980;4
                Eva;E;TV;Longbow;w;01.01.1980;5
                Finja;F;TV;Longbow;w;01.01.2016;6
                """);
    }

    private ResultActions fuenfer(TestTurnier t, String name, String... wer) throws Exception {
        String ids = Stream.of(wer).map(x -> String.valueOf(t.ids.get(x))).collect(Collectors.joining(","));
        return mvc.perform(post(t.basis + "/mannschaften/fuenfer").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"teilnehmer\":[" + ids + "]}"));
    }

    /** Halle, 2 Durchgänge zu 30 Pfeilen, alle mit demselben Wert. */
    private void schiesse(TestTurnier t, String vorname, String wert) throws Exception {
        long id = t.ids.get(vorname);
        String zeilen = t.json(t.basis + "/teilnehmer");
        String platz = JsonPath.<List<String>>read(zeilen, "$.teilnehmer[?(@.id==" + id + ")].startplatz").get(0);
        int scheibe = Integer.parseInt(platz.replaceAll("\\D", ""));
        for (int d = 1; d <= 2; d++) {
            mvc.perform(put(t.basis + "/eingabe/1/" + scheibe).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"distanz\":" + d + ",\"eintraege\":[{\"teilnehmerId\":" + id + ",\"pfeile\":["
                            + String.join(",", Collections.nCopies(30, "\"" + wert + "\"")) + "],\"version\":null}]}"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void mixedMannschaftWirdGewichtet() throws Exception {
        TestTurnier t = dm();
        assertTrue(JsonPath.<Boolean>read(t.json(t.basis + "/teilnehmer"), "$.fuenfer.moeglich"));
        // Station 2 bietet die Stilarten des DFBV an, nicht die Bögen des DSB
        assertEquals(List.of("LB", "FU", "BB_R"), JsonPath.read(t.json(t.basis + "/teilnehmer"), "$.boegen[*].wert"));
        // Zu wenige, dann mit einer Schülerin
        fuenfer(t, "Bunt", "Anton", "Bert", "Carl").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("braucht 5 Schützen")));
        fuenfer(t, "Bunt", "Anton", "Bert", "Carl", "Eva", "Finja").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("Schüler und Junioren")));
        // Drei Vereine sind erlaubt (7.1.2.1)
        fuenfer(t, "Bunt", "Anton", "Bert", "Carl", "Dirk", "Eva").andExpect(status().isCreated());
        fuenfer(t, "Zwei", "Anton", "Bert", "Carl", "Dirk", "Eva").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("schießt schon in der Mixed Mannschaft Bunt")));

        for (String x : List.of("Anton", "Bert")) schiesse(t, x, "5");
        for (String x : List.of("Carl", "Dirk")) schiesse(t, x, "4");
        String vorher = t.json(t.basis + "/ergebnisse");
        assertTrue(JsonPath.<Boolean>read(vorher, "$.mannschaften[0].zeilen[0].geplatzt"));
        schiesse(t, "Eva", "3");

        // FU 300, BB-R 240 (300 : 240 = 1,25), LB 180 (300 : 180 = 1,67). 300 + 300 + 300 + 300 + 300,60
        String e = t.json(t.basis + "/ergebnisse");
        assertEquals("Mixed", JsonPath.read(e, "$.mannschaften[0].titel"));
        assertEquals("1500,60", JsonPath.read(e, "$.mannschaften[0].zeilen[0].punkte"));
        assertEquals(1, (int) JsonPath.read(e, "$.mannschaften[0].zeilen[0].platz"));
        assertEquals("× 1,67 = 300,60", JsonPath.read(e, "$.mannschaften[0].zeilen[0].mitglieder[4].rechnung"));
        // 8.2.2: Ehrung erst ab zwei Mannschaften
        assertEquals("Geehrt wird erst ab 2 Mannschaften.", JsonPath.read(e, "$.mannschaften[0].ohneEhrung"));

        byte[] pdf = mvc.perform(get(t.basis + "/pdf/ERGEBNISLISTE")).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertTrue(new PdfTextExtractor(new PdfReader(pdf)).getTextFromPage(1).contains("1500,60"));
    }

    @Test
    void einzelstarterBrauchtDasLimit() throws Exception {
        TestTurnier t = dm();
        schiesse(t, "Eva", "3");
        schiesse(t, "Finja", "1");
        schiesse(t, "Anton", "5");
        schiesse(t, "Bert", "4");
        String e = t.json(t.basis + "/ergebnisse");
        // Nur Eva: Schülerinnen brauchen keines, bei den anderen starten zwei
        assertEquals(List.of("Eva E"), JsonPath.read(e, "$.titellimits[*].name"));
        assertNull(JsonPath.read(e, "$.titellimits[0].titel"));
        int klasse = JsonPath.read(e, "$.titellimits[0].nummer");
        limit(t, klasse, "200").andExpect(status().isOk()).andExpect(jsonPath("$.titellimits[0].titel").value(false));
        List<String> texte = JsonPath.read(t.json(t.basis + "/ergebnisse"), "$.klassen[?(@.nummer==" + klasse + ")].ohneTitel");
        assertEquals("Kein Meistertitel, das Limit von 200 Ringen ist nicht erreicht.", texte.get(0));
        limit(t, klasse, "180").andExpect(jsonPath("$.titellimits[0].titel").value(true));
        limit(t, klasse, "-1").andExpect(status().isBadRequest());
        assertTrue(t.json(t.basis + "/aenderungen").contains("Limit für den Meistertitel"));
    }

    @Test
    void ohneDeutscheMeisterschaftGiltKeinLimit() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Verein","typ":"HALLE","regelwerk":"IFAA","runde":"HALLE","datum":"2026-12-12",
                 "klassen":[{"bogenklasse":"LB","altersgruppe":"ERWACHSENE","geschlecht":"WEIBLICH"}]}
                """, "Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum;Passnummer\nEva;E;Longbow;w;01.01.1980;5\n");
        limit(t, 1, "200").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("In diesem Turnier gibt es kein Limit für den Meistertitel."));
    }

    private ResultActions limit(TestTurnier t, int klasse, String limit) throws Exception {
        return mvc.perform(put(t.basis + "/titellimit").contentType(MediaType.APPLICATION_JSON)
                .content("{\"klasse\":" + klasse + ",\"limit\":" + limit + "}"));
    }
}
