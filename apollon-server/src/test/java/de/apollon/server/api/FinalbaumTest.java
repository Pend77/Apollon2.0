package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Öffentlicher Finalbaum (07_Neue_Anforderungen D4): aus dem WLAN lesbar, zeigt die Sätze vom Tablet. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:finalbaum;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/finalbaum"})
@AutoConfigureMockMvc
class FinalbaumTest {

    /** Ein Handy im WLAN. */
    private static final RequestPostProcessor HANDY = r -> {
        r.setRemoteAddr("192.0.2.44");
        return r;
    };

    @Autowired
    MockMvc mvc;

    TestTurnier t;
    long hf1;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Baumtest","typ":"HALLE","datum":"2027-01-23","distanzen":1,"finale":true,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":4}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Eins;R;R;m;01.01.1980
                Zwei;R;R;m;01.01.1980
                Drei;R;R;m;01.01.1980
                Vier;R;R;m;01.01.1980
                """);
        t.ergebnis("Eins", 1, 290, 20, 10);
        t.ergebnis("Zwei", 1, 285, 15, 15);
        t.ergebnis("Drei", 1, 280, 10, 20);
        t.ergebnis("Vier", 1, 275, 5, 25);
        t.amtlich();
        String u = mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        hf1 = ((Number) JsonPath.<List<Object>>read(u, "$[0].runden[?(@.runde == 1)].matches[0].id").get(0)).longValue();
    }

    private String baum() throws Exception {
        return mvc.perform(get(t.basis + "/finalbaum").with(HANDY)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private void tablet(String saetze) throws Exception {
        senden("/eingabe/finale/", saetze);
    }

    private void senden(String pfad, String saetze) throws Exception {
        int version = (Integer) JsonPath.<List<Object>>read(t.json(t.basis + "/finale"),
                "$[0].runden[*].matches[?(@.id == " + hf1 + ")].version").get(0);
        mvc.perform(put(t.basis + pfad + hf1 + (pfad.startsWith("/finale") ? "/zettel" : "")).with(pfad.startsWith("/finale") ? r -> r : HANDY).contentType(MediaType.APPLICATION_JSON)
                .content(saetze.replace("}", ",\"version\":" + version + "}"))).andExpect(status().isOk());
    }

    @Test
    void satzVomTabletErscheintImFinalbaum() throws Exception {
        String leer = baum();
        assertEquals("Baumtest", JsonPath.read(leer, "$.turnier"));
        assertEquals("Satz", JsonPath.read(leer, "$.baeume[0].wort"));
        assertEquals("Halbfinale", JsonPath.read(leer, "$.baeume[0].runden[0].name"));
        assertEquals("Eins R", JsonPath.read(leer, "$.baeume[0].runden[0].matches[0].a.name"));
        assertEquals(List.of(), JsonPath.read(leer, "$.baeume[0].runden[0].matches[0].saetzeA"));

        tablet("{\"saetzeA\":[[\"10\",\"10\",\"10\"]],\"saetzeB\":[[\"9\",\"9\",\"9\"]]}");
        String b = baum();
        assertEquals(List.of(30), JsonPath.read(b, "$.baeume[0].runden[0].matches[0].saetzeA"));
        assertEquals(List.of(27), JsonPath.read(b, "$.baeume[0].runden[0].matches[0].saetzeB"));
        assertEquals(2, (Integer) JsonPath.read(b, "$.baeume[0].runden[0].matches[0].punkteA"));
        assertEquals(true, JsonPath.read(b, "$.baeume[0].runden[0].matches[0].laeuft"));
        // Nichts aus dem Büro: keine Unterschriften, keine Versionen
        assertFalse(b.contains("unterschrift") || b.contains("version"));
    }

    @Test
    void siegerRuecktVorlaeufigNach() throws Exception {
        String sieg = "{\"saetzeA\":[[\"10\",\"10\",\"10\"],[\"10\",\"10\",\"10\"],[\"10\",\"10\",\"10\"]],"
                + "\"saetzeB\":[[\"9\",\"9\",\"9\"],[\"9\",\"9\",\"9\"],[\"9\",\"9\",\"9\"]]}";
        tablet(sieg);
        String b = baum();
        assertEquals("A", JsonPath.read(b, "$.baeume[0].runden[0].matches[0].sieger"));
        assertEquals(true, JsonPath.read(b, "$.baeume[0].runden[0].matches[0].vorlaeufig"));
        assertEquals(false, JsonPath.read(b, "$.baeume[0].runden[0].matches[0].laeuft"));
        assertEquals("Eins R", JsonPath.<List<Object>>read(b, "$.baeume[0].runden[?(@.runde == 2)].matches[0].a.name").get(0));

        // Zettel im Büro, dann unterschrieben
        senden("/finale/match/", sieg);
        t.matchAmtlich(hf1);
        assertEquals(false, JsonPath.read(baum(), "$.baeume[0].runden[0].matches[0].vorlaeufig"));
    }

    @Test
    void ohneFinaleLeer() throws Exception {
        TestTurnier ohne = TestTurnier.mit(mvc, """
                {"name":"Ohne","typ":"HALLE","datum":"2027-01-23","distanzen":1,"finale":false,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Eins;R;R;m;01.01.1980
                """);
        mvc.perform(get(ohne.basis + "/finalbaum").with(HANDY)).andExpect(status().isOk())
                .andExpect(jsonPath("$.baeume").isEmpty());
    }
}
