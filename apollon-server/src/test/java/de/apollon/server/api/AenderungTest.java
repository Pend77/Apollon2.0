package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Änderungshistorie mit Begründungspflicht, Prüfkette und Sicherung beim Löschen (07 A2, 04 Nr. 33 bis 36). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:aenderung;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/a2"})
@AutoConfigureMockMvc
class AenderungTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    TestTurnier t;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Protokolltest","typ":"HALLE","datum":"2027-01-16","distanzen":1,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;Adler;BSC;R;m;01.01.1980
                Bert;Berg;BSC;R;m;01.01.1980
                Carl;Clausen;BSC;R;m;01.01.1980
                """);
    }

    private String protokoll() throws Exception {
        return t.json(t.basis + "/aenderungen");
    }

    /** Vor dem ersten Ergebnis wird nichts protokolliert, danach jede Korrektur mit vorher und nachher. */
    @Test
    void korrekturVorDemAushangBrauchtKeinenGrund() throws Exception {
        t.ergebnis("Anton", 1, 280, 20, 8);
        t.ergebnis("Anton", 1, 279, 19, 8);
        mvc.perform(get(t.basis + "/aenderungen"))
                .andExpect(jsonPath("$.eintraege.length()").value(1))
                .andExpect(jsonPath("$.eintraege[0].art").value("ERGEBNIS"))
                .andExpect(jsonPath("$.eintraege[0].betrifft").value("Adler, Anton"))
                .andExpect(jsonPath("$.eintraege[0].feld").value("1. Durchgang"))
                .andExpect(jsonPath("$.eintraege[0].alt").value("280 Ringe (20/8)"))
                .andExpect(jsonPath("$.eintraege[0].neu").value("279 Ringe (19/8)"))
                .andExpect(jsonPath("$.eintraege[0].geraet").value("Laptop"))
                .andExpect(jsonPath("$.pruefung.unveraendert").value(true));
    }

    /** Nach dem Aushang braucht eine Korrektur eine Begründung. Neue Ergebnisse und Startplätze nicht (04 Nr. 34). */
    @Test
    void korrekturNachAushangOhneGrundWirdAbgelehnt() throws Exception {
        t.ergebnis("Anton", 1, 280, 20, 8);
        mvc.perform(post(t.basis + "/aushang?durchgang=1")).andExpect(status().isNoContent());

        t.ergebnisMit("Anton", 1, 279, 19, 8, null, false)
                .andExpect(status().isPreconditionRequired())
                .andExpect(jsonPath("$.begruendung").value("BEGRUENDUNG"))
                .andExpect(jsonPath("$.frage").value("Warum wird das geändert?"))
                .andExpect(jsonPath("$.detail", containsString("hängt schon aus")));
        t.ergebnisMit("Anton", 1, 279, 19, 8, "   ", false).andExpect(status().isPreconditionRequired());

        t.ergebnisMit("Anton", 1, 279, 19, 8, "Zettel falsch addiert", false).andExpect(status().isOk());
        t.ergebnis("Bert", 1, 270, 10, 14);
        mvc.perform(post(t.basis + "/scheibenplan/setzen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"teilnehmerId\":" + t.ids.get("Carl") + ",\"scheibe\":2,\"position\":\"A\"}"))
                .andExpect(status().isOk());

        String p = protokoll();
        List<String> gruende = JsonPath.read(p, "$.eintraege[?(@.art == 'ERGEBNIS' && @.neu == '279 Ringe (19/8)')].grund");
        assertEquals(List.of("Zettel falsch addiert"), gruende);
        assertEquals(1, JsonPath.<List<?>>read(p, "$.eintraege[?(@.art == 'STARTPLATZ')]").size(), p);
        assertEquals(1, JsonPath.<List<?>>read(p, "$.aushaenge").size(), p);
    }

    /** Eine Änderung direkt in der Datenbank bricht die Prüfkette. */
    @Test
    void manipulierterEintragWirdErkannt() throws Exception {
        t.ergebnis("Anton", 1, 280, 20, 8);
        t.ergebnis("Anton", 1, 279, 19, 8);
        t.ergebnis("Anton", 1, 278, 18, 8);
        mvc.perform(get(t.basis + "/aenderungen")).andExpect(jsonPath("$.pruefung.unveraendert").value(true));

        long turnierId = Long.parseLong(t.basis.substring(t.basis.lastIndexOf('/') + 1));
        Long erster = jdbc.queryForObject("SELECT MIN(id) FROM aenderung WHERE turnier_id = ?", Long.class, turnierId);
        jdbc.update("UPDATE aenderung SET neu = '290 Ringe (20/10)' WHERE id = ?", erster);

        mvc.perform(get(t.basis + "/aenderungen"))
                .andExpect(jsonPath("$.pruefung.unveraendert").value(false))
                .andExpect(jsonPath("$.pruefung.ersterBruch").value(erster))
                .andExpect(jsonPath("$.pruefung.text", containsString("außerhalb von Apollon verändert")));
    }

    /** 13 B10: Auch der letzte Eintrag lässt sich nicht unbemerkt löschen, auch nicht, wenn danach neue dazukommen. */
    @Test
    void geloeschterLetzterEintragWirdErkannt() throws Exception {
        t.ergebnis("Anton", 1, 280, 20, 8);
        t.ergebnis("Anton", 1, 279, 19, 8);
        t.ergebnis("Anton", 1, 278, 18, 8);
        long turnierId = Long.parseLong(t.basis.substring(t.basis.lastIndexOf('/') + 1));
        jdbc.update("DELETE FROM aenderung WHERE id = (SELECT MAX(id) FROM aenderung WHERE turnier_id = ?)", turnierId);
        mvc.perform(get(t.basis + "/aenderungen"))
                .andExpect(jsonPath("$.pruefung.unveraendert").value(false))
                .andExpect(jsonPath("$.pruefung.text", containsString("Ein Eintrag fehlt.")));
        t.ergebnis("Anton", 1, 277, 18, 8);
        mvc.perform(get(t.basis + "/aenderungen"))
                .andExpect(jsonPath("$.pruefung.unveraendert").value(false))
                .andExpect(jsonPath("$.pruefung.text", containsString("Ein Eintrag fehlt.")));
    }

    /** Nach dem Abschluss braucht jede Änderung Grund und Bestätigung, die Ergebnisliste trägt einen Vermerk. */
    @Test
    void nachAbschlussGrundUndBestaetigung() throws Exception {
        t.ergebnis("Anton", 1, 280, 20, 8);
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/ergebnisse")).andExpect(jsonPath("$.geaendertNachAbschluss").isEmpty());

        t.ergebnisMit("Anton", 1, 279, 19, 8, "Nachkontrolle", false)
                .andExpect(status().isPreconditionRequired())
                .andExpect(jsonPath("$.begruendung").value("BESTAETIGUNG"));
        t.ergebnisMit("Anton", 1, 279, 19, 8, "Nachkontrolle", true).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/ergebnisse")).andExpect(jsonPath("$.geaendertNachAbschluss").isNotEmpty());

        // Wieder öffnen ist ebenfalls eine Änderung nach dem Abschluss
        mvc.perform(post(t.basis + "/abschliessen?abgeschlossen=false"))
                .andExpect(status().isPreconditionRequired());
        mvc.perform(post(t.basis + "/abschliessen?abgeschlossen=false")
                        .header("X-Apollon-Grund", "Nachmeldung").header("X-Apollon-Bestaetigt", "true"))
                .andExpect(status().isOk());
        mvc.perform(get(t.basis + "/aenderungen"))
                .andExpect(jsonPath("$.eintraege[*].art", hasItem("ABSCHLUSS")))
                .andExpect(jsonPath("$.eintraege[*].neu", hasItem("wieder geöffnet")))
                .andExpect(jsonPath("$.eintraege[*].grund", hasItem("Nachkontrolle")))
                .andExpect(jsonPath("$.pruefung.unveraendert").value(true));
    }

    /** Beim Löschen bleibt das Protokoll als PDF im Datenordner (04 Nr. 36). */
    @Test
    void protokollUeberlebtDasLoeschenAlsPdf() throws Exception {
        t.ergebnis("Anton", 1, 280, 20, 8);
        t.ergebnis("Anton", 1, 279, 19, 8);
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        long turnierId = Long.parseLong(t.basis.substring(t.basis.lastIndexOf('/') + 1));

        mvc.perform(get(t.basis + "/protokollordner"))
                .andExpect(jsonPath("$.ordner", containsString("protokolle")));
        String antwort = mvc.perform(delete(t.basis)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Path datei = Path.of(JsonPath.<String>read(antwort, "$.protokoll"));
        assertTrue(Files.exists(datei), datei.toString());
        assertTrue(datei.getFileName().toString().endsWith("Protokolltest Änderungen.pdf"), datei.toString());

        PdfReader reader = new PdfReader(Files.readAllBytes(datei));
        String text = new PdfTextExtractor(reader).getTextFromPage(1);
        reader.close();
        assertTrue(text.contains("Änderungsprotokoll"), text);
        assertTrue(text.contains("Adler, Anton"), text);
        assertTrue(text.contains("279 Ringe (19/8)"), text);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM aenderung WHERE turnier_id = ?", Integer.class, turnierId));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM aenderung_stand WHERE turnier_id = ?", Integer.class, turnierId));
    }

    /** Das Protokoll als PDF lässt sich nach Art filtern. */
    @Test
    void protokollAlsPdfMitFilter() throws Exception {
        t.ergebnis("Anton", 1, 280, 20, 8);
        t.ergebnis("Anton", 1, 279, 19, 8);
        mvc.perform(post(t.basis + "/scheibenplan/setzen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"teilnehmerId\":" + t.ids.get("Carl") + ",\"scheibe\":2,\"position\":\"A\"}"));
        byte[] pdf = mvc.perform(get(t.basis + "/pdf/AENDERUNGEN?art=STARTPLATZ"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        PdfReader reader = new PdfReader(pdf);
        String text = new PdfTextExtractor(reader).getTextFromPage(1);
        reader.close();
        assertTrue(text.contains("Clausen, Carl"), text);
        assertTrue(!text.contains("279 Ringe"), text);
        mvc.perform(get(t.basis + "/aenderungen")).andExpect(jsonPath("$.eintraege[*].art", not(hasItem("TEILNEHMER"))));
    }
}
