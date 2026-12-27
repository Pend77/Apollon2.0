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

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 14 M20: zweite Runde an einem weiteren Tag, gewertet wird die Summe beider (04 Nr. 48 bis 53 und 81). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:zweiterunde;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/zweiterunde"})
@AutoConfigureMockMvc
class ZweiteRundeTest {

    @Autowired
    MockMvc mvc;

    private TestTurnier zweite(TestTurnier t) throws Exception {
        String a = mvc.perform(post(t.basis + "/zweite-runde").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tag 2\",\"datum\":\"2027-05-09\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return TestTurnier.vorhanden(mvc, ((Number) JsonPath.read(a, "$.id")).longValue());
    }

    private static List<String> reihenfolge(String e) {
        return JsonPath.read(e, "$.klassen[0].zeilen[*].vorname");
    }

    @Test
    void feldAnZweiTagen() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Feld","typ":"FELD","datum":"2027-05-08","distanzen":1,"durchgaenge":1,"mannschaften":true,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;R;m;01.01.1995
                Bert;B;BSC;R;m;01.01.1995
                Carl;C;BSC;R;m;01.01.1995
                Dirk;D;SV;R;m;01.01.1995
                Emil;E;SV;R;m;01.01.1995
                Franz;F;SV;R;m;01.01.1995
                """);
        mvc.perform(get(t.basis + "/zweite-runde")).andExpect(jsonPath("$.moeglich").value(true))
                .andExpect(jsonPath("$.datum").value("2027-05-09"));
        mvc.perform(post(t.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"BSC I\",\"teilnehmer\":["
                + t.ids.get("Anton") + "," + t.ids.get("Bert") + "," + t.ids.get("Carl") + "]}")).andExpect(status().isCreated());
        t.ergebnis("Anton", 1, 100, 1, 1);
        t.ergebnis("Bert", 1, 110, 1, 1);
        t.ergebnis("Carl", 1, 120, 1, 1);
        t.ergebnis("Dirk", 1, 130, 1, 1);
        t.ergebnis("Emil", 1, 140, 1, 1);
        // Franz fehlt am ersten Tag

        TestTurnier z = zweite(t);
        assertEquals(5, z.ids.size(), "Franz ohne Ergebnis ist nicht dabei");
        mvc.perform(get(t.basis + "/zweite-runde")).andExpect(jsonPath("$.moeglich").value(false)).andExpect(jsonPath("$.zweite.name").value("Tag 2"));
        mvc.perform(get(z.basis + "/zweite-runde")).andExpect(jsonPath("$.moeglich").value(false)).andExpect(jsonPath("$.erste.name").value("Feld"));
        mvc.perform(post(t.basis + "/zweite-runde").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\",\"datum\":\"2027-05-09\"}"))
                .andExpect(status().isBadRequest());

        // Die Besten schießen zusammen, die Startnummern bleiben
        List<Integer> nummern = JsonPath.read(z.json(z.basis + "/teilnehmer"), "$.teilnehmer[?(@.vorname == 'Emil')].startnummer");
        mvc.perform(post(z.basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"ERSTE_RUNDE\"}")).andExpect(status().isOk());
        String nachher = z.json(z.basis + "/teilnehmer");
        assertEquals(nummern, JsonPath.<List<Integer>>read(nachher, "$.teilnehmer[?(@.vorname == 'Emil')].startnummer"));
        assertEquals(List.of(5), nummern);
        assertEquals(List.of("1A"), JsonPath.read(nachher, "$.teilnehmer[?(@.vorname == 'Emil')].startplatz"));
        assertEquals(List.of("2A"), JsonPath.read(nachher, "$.teilnehmer[?(@.vorname == 'Anton')].startplatz"));
        mvc.perform(post(t.basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"ERSTE_RUNDE\"}")).andExpect(status().isBadRequest());

        z.ergebnis("Anton", 1, 150, 10, 5);
        z.ergebnis("Bert", 1, 100, 1, 1);
        z.ergebnis("Carl", 1, 100, 1, 1);
        z.ergebnis("Dirk", 1, 100, 1, 1);
        // Emil hat am zweiten Tag noch kein Ergebnis und damit kein Gesamtergebnis
        String e = z.json(z.basis + "/ergebnisse");
        assertEquals("Feld", JsonPath.read(e, "$.ersteRunde"));
        assertEquals("Anton", reihenfolge(e).get(0));
        assertEquals(250, (int) JsonPath.read(e, "$.klassen[0].zeilen[0].ringe"));
        assertEquals(List.of(100, 150), JsonPath.read(e, "$.klassen[0].zeilen[0].distanzen"));
        assertEquals(List.of(false), JsonPath.read(e, "$.klassen[0].zeilen[?(@.vorname == 'Emil')].vollstaendig"));
        assertEquals("BSC I", JsonPath.read(e, "$.mannschaften[0].zeilen[0].name"));
        assertEquals(680, (int) JsonPath.read(e, "$.mannschaften[0].zeilen[0].ringe"));
        // Die Liste der ersten Runde bleibt, wie sie war
        assertEquals("Emil", reihenfolge(t.json(t.basis + "/ergebnisse")).get(0));

        String gesamt = pdf(z.basis + "/pdf/ERGEBNISLISTE");
        assertTrue(gesamt.contains("Gesamtergebnis aus beiden Runden") && gesamt.contains("250"), gesamt);
        String nur = pdf(z.basis + "/pdf/ERGEBNISLISTE?nurRunde=true");
        assertTrue(nur.contains("Nur diese Runde") && nur.contains("150"), nur);
        assertFalse(nur.contains("250"), nur);

        // Eine Korrektur der ersten Runde ändert auch das abgeschlossene Endergebnis: mit Begründung und Vermerk
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        mvc.perform(post(t.basis + "/abschliessen?abgeschlossen=false").header("X-Apollon-Grund", "Fehler").header("X-Apollon-Bestaetigt", "true"))
                .andExpect(status().isOk());
        mvc.perform(post(z.basis + "/abschliessen")).andExpect(status().isOk());
        t.ergebnisMit("Carl", 1, 121, 1, 1, null, false).andExpect(status().is(428));
        t.ergebnisMit("Carl", 1, 121, 1, 1, "Zettel falsch gelesen", true).andExpect(status().isOk());
        String danach = z.json(z.basis + "/ergebnisse");
        assertTrue(JsonPath.read(danach, "$.geaendertNachAbschluss") != null, danach);
        assertEquals(List.of(221), JsonPath.read(danach, "$.klassen[0].zeilen[?(@.vorname == 'Carl')].ringe"));

        // Zuerst die zweite, dann die erste löschen
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        String nein = mvc.perform(delete(t.basis)).andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(nein.contains("zuerst die zweite Runde"), nein);
        mvc.perform(delete(z.basis)).andExpect(status().isOk());
        mvc.perform(delete(t.basis)).andExpect(status().isOk());
    }

    /** WKO 10.7.4: Bei gleicher Summe entscheidet die Jagdrunde, dann die 15er der Waldrunde. */
    @Test
    void waldUndJagdBeimDbsv() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Wald","typ":"DREI_D","regelwerk":"DBSV","runde":"DREI_D_WALD","datum":"2027-05-08",
                 "klassen":[{"bogenklasse":"RC","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Anton;A;Rc;m;01.01.1990
                Bert;B;Rc;m;01.01.1990
                Carl;C;Rc;m;01.01.1990
                """);
        t.ergebnis("Anton", 1, 200, 0, 5);
        t.ergebnis("Bert", 1, 190, 0, 1);
        t.ergebnis("Carl", 1, 200, 0, 6);
        TestTurnier z = zweite(t);
        mvc.perform(post(z.basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"ERSTE_RUNDE\"}")).andExpect(status().isOk());
        z.ergebnis("Anton", 1, 200, 0, 0);
        z.ergebnis("Bert", 1, 210, 0, 0);
        z.ergebnis("Carl", 1, 200, 0, 0);
        String e = z.json(z.basis + "/ergebnisse");
        assertEquals(List.of("Bert", "Carl", "Anton"), reihenfolge(e));
        assertEquals(List.of(400, 400, 400), JsonPath.read(e, "$.klassen[0].zeilen[*].ringe"));
    }

    /** Das Finale gehört hinter beide Runden. Es zieht in die zweite um, ist es schon erstellt, gibt es keine mehr. */
    @Test
    void finaleKommtNachBeidenRunden() throws Exception {
        String csv = "Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum\n" + java.util.stream.IntStream.rangeClosed(1, 16)
                .mapToObj(i -> "S" + i + ";N" + i + ";Recurve;m;01.01.1995\n").collect(java.util.stream.Collectors.joining());
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"WA Feld","typ":"FELD","regelwerk":"WA","runde":"FELD","datum":"2027-05-08","distanzen":1,"finale":true,
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH","finalgroesse":16}]}
                """, csv);
        mvc.perform(get(t.basis + "/zweite-runde")).andExpect(jsonPath("$.mitFinale").value(true));
        for (int i = 1; i <= 16; i++) t.ergebnis("S" + i, 1, 100 + i, 0, 0);
        TestTurnier z = zweite(t);
        assertEquals(false, JsonPath.read(t.json(t.basis + "/zweite-runde"), "$.mitFinale"));
        // Gesetzt wird nach der Summe beider Runden
        mvc.perform(post(z.basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"ERSTE_RUNDE\"}")).andExpect(status().isOk());
        for (int i = 1; i <= 16; i++) z.ergebnis("S" + i, 1, 130 - 2 * i, 0, 0);
        z.amtlich();
        // Auch die erste Runde muss amtlich sein, sie zählt ja mit
        String sperre = mvc.perform(post(z.basis + "/finale/1/erstellen")).andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(sperre.contains("In der ersten Runde"), sperre);
        t.amtlich();
        mvc.perform(post(z.basis + "/aushang")).andExpect(status().isNoContent());
        String matches = mvc.perform(post(z.basis + "/finale/1/erstellen"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(matches.contains("S1"), matches);
        assertEquals("S1", reihenfolge(z.json(z.basis + "/ergebnisse")).get(0));
        assertEquals(true, JsonPath.read(z.json(z.basis + "/zweite-runde"), "$.mitFinale"));
    }

    @Test
    void halleHatKeineZweiteRunde() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Halle","typ":"HALLE","datum":"2027-01-08",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Anton;A;R;m;01.01.1995
                """);
        mvc.perform(get(t.basis + "/zweite-runde")).andExpect(jsonPath("$.moeglich").value(false));
    }

    private String pdf(String pfad) throws Exception {
        byte[] b = mvc.perform(get(pfad)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        PdfReader r = new PdfReader(b);
        StringBuilder s = new StringBuilder();
        for (int i = 1; i <= r.getNumberOfPages(); i++) s.append(new PdfTextExtractor(r).getTextFromPage(i));
        return s.toString();
    }
}
