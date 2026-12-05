package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Finals Pfeil für Pfeil auf dem Tablet und vom Zettel im Büro (07_Neue_Anforderungen D3). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:finalpfeile;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/finalpfeile"})
@AutoConfigureMockMvc
class FinalpfeileTest {

    /** Tablet: A gewinnt Satz 5 mit 29:28 und damit 6:4. */
    private static final String TABLET = """
            {"saetzeA":[["10","10","10"],["9","9","9"],["10","10","10"],["9","9","9"],["10","10","9"]],
             "saetzeB":[["9","9","9"],["10","10","10"],["9","9","9"],["10","10","10"],["10","10","8"]],"version":%d}""";
    /** Zettel: Im letzten Pfeil von A steht 7 statt 9, B gewinnt 6:4. */
    private static final String ZETTEL = TABLET.replace("[\"10\",\"10\",\"9\"]]", "[\"10\",\"10\",\"7\"]]");

    @Autowired
    MockMvc mvc;

    TestTurnier t;
    long hf1;
    long hf2;
    long gold;
    long bronze;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Pfeiltest","typ":"HALLE","datum":"2027-01-16","distanzen":1,"finale":true,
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
        hf1 = id(u, 1, 1);
        hf2 = id(u, 1, 2);
        gold = id(u, 2, 1);
        bronze = id(u, 0, 1);
    }

    private static long id(String json, int runde, int nummer) {
        return ((Number) JsonPath.<List<Object>>read(json,
                "$[0].runden[?(@.runde == " + runde + ")].matches[" + (nummer - 1) + "].id").get(0)).longValue();
    }

    private String finale() throws Exception {
        return t.json(t.basis + "/finale");
    }

    private Object match(long id, String feld) throws Exception {
        return JsonPath.<List<Object>>read(finale(), "$[0].runden[*].matches[?(@.id == " + id + ")]." + feld).get(0);
    }

    private int version(long id) throws Exception {
        return (Integer) match(id, "version");
    }

    private ResultActions tablet(long id, String json) throws Exception {
        return mvc.perform(put(t.basis + "/eingabe/finale/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(String.format(json, version(id))).with(r -> {
                    r.setRemoteAddr("192.0.2.31");
                    return r;
                }));
    }

    private ResultActions zettel(long id, String json, String... grund) throws Exception {
        var anfrage = put(t.basis + "/finale/match/" + id + "/zettel").contentType(MediaType.APPLICATION_JSON)
                .content(String.format(json, version(id)));
        if (grund.length > 0) anfrage.header("X-Apollon-Grund", grund[0]);
        return mvc.perform(anfrage);
    }

    /** Halbfinale 2 über „Nur Summen“: Drei gewinnt 6:0 und alle unterschreiben. */
    private void halbfinaleZwei() throws Exception {
        mvc.perform(put(t.basis + "/finale/match/" + hf2).contentType(MediaType.APPLICATION_JSON)
                .content("{\"passenA\":[30,30,30],\"passenB\":[27,27,27],\"version\":" + version(hf2) + "}")).andExpect(status().isOk());
        t.matchAmtlich(hf2);
    }

    @Test
    void zettelEntscheidetAndersAlsDasTablet() throws Exception {
        // Tablet: Satz für Satz, nach dem Satz steht der Stand
        tablet(hf1, "{\"saetzeA\":[[\"10\",\"10\",\"10\"],[\"9\"]],\"saetzeB\":[[\"9\",\"9\",\"9\"],[]],\"version\":%d}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.standJeSatz[0]").value("2 : 0"))
                .andExpect(jsonPath("$.weitererSatz").value(true))
                .andExpect(jsonPath("$.zettel").value("LAEUFT"));
        tablet(hf1, TABLET).andExpect(status().isOk())
                .andExpect(jsonPath("$.punkteA").value(6))
                .andExpect(jsonPath("$.punkteB").value(4))
                .andExpect(jsonPath("$.sieger").value("A"))
                .andExpect(jsonPath("$.weitererSatz").value(false))
                .andExpect(jsonPath("$.zettelText").value("vorläufig"));
        // Vorläufig rückt der Sieger nach, der Finalzettel nennt ihn aber noch nicht
        assertEquals("Eins R", match(gold, "a.name"));
        assertEquals(false, match(gold, "aFest"));
        assertEquals("VORLAEUFIG", match(hf1, "zettel"));
        // Nächste Runde erst nach amtlichem Match
        assertTrue(((String) match(gold, "freigabe")).contains("Halbfinale, Match 1"));

        // Zettel im Büro: blind, dann Vergleich. Es gilt der Zettel.
        mvc.perform(get(t.basis + "/finale/match/" + hf1 + "/zettel"))
                .andExpect(jsonPath("$.erfasst").value(false))
                .andExpect(jsonPath("$.tabletA.length()").value(0));
        zettel(hf1, ZETTEL).andExpect(status().isOk())
                .andExpect(jsonPath("$.erfasst").value(true))
                .andExpect(jsonPath("$.eingabe.sieger").value("B"))
                .andExpect(jsonPath("$.abweichungen[0]").value("Satz 5, Seite A, Pfeil 3: Zettel 7, Tablet 9"))
                .andExpect(jsonPath("$.hinweis", containsString("anderen Sieger als das Tablet")));
        assertEquals("Vier R", match(gold, "a.name"));
        assertEquals("ZETTEL_ERFASST", match(hf1, "zettel"));
        assertEquals("B", match(hf1, "sieger"));
        // Das Tablet gibt nichts mehr ein
        tablet(hf1, TABLET).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("im Büro erfasst")));

        // Unterschriften: amtlich. Das Finale wartet noch auf Halbfinale 2
        mvc.perform(put(t.basis + "/finale/match/" + hf1 + "/unterschriften").contentType(MediaType.APPLICATION_JSON)
                .content("{\"a\":true,\"b\":true,\"schreiber\":false}")).andExpect(jsonPath("$.eingabe.zettel").value("ZETTEL_ERFASST"));
        t.matchAmtlich(hf1);
        assertEquals("AMTLICH", match(hf1, "zettel"));
        assertEquals(true, match(gold, "aFest"));
        String g = (String) match(gold, "freigabe");
        assertTrue(g.contains("Halbfinale, Match 2") && !g.contains("Match 1"), g);
        tablet(gold, "{\"saetzeA\":[[\"10\",\"10\",\"10\"]],\"saetzeB\":[[\"9\",\"9\",\"9\"]],\"version\":%d}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("beide Gegner")));
        halbfinaleZwei();
        mvc.perform(get(t.basis + "/eingabe/finale/" + gold)).andExpect(jsonPath("$.gesperrt").doesNotExist());
        assertEquals(true, JsonPath.<List<Boolean>>read(finale(), "$[0].runden[?(@.runde == 2)].zettelBereit").get(0));
    }

    @Test
    void endplaetzeNurAusAmtlichenMatches() throws Exception {
        zettel(hf1, ZETTEL).andExpect(status().isOk());
        t.matchAmtlich(hf1);
        halbfinaleZwei();
        // Finale und Bronze vom Zettel, noch ohne Unterschriften
        zettel(gold, "{\"saetzeA\":[[\"10\",\"10\",\"10\"],[\"10\",\"10\",\"10\"],[\"10\",\"10\",\"10\"]],"
                + "\"saetzeB\":[[\"9\",\"9\",\"9\"],[\"9\",\"9\",\"9\"],[\"9\",\"9\",\"9\"]],\"version\":%d}").andExpect(status().isOk());
        zettel(bronze, "{\"saetzeA\":[[\"9\",\"9\",\"9\"],[\"9\",\"9\",\"9\"],[\"9\",\"9\",\"9\"]],"
                + "\"saetzeB\":[[\"10\",\"10\",\"10\"],[\"10\",\"10\",\"10\"],[\"10\",\"10\",\"10\"]],\"version\":%d}").andExpect(status().isOk());
        String f = finale();
        assertEquals(false, JsonPath.<Boolean>read(f, "$[0].fertig"));
        assertEquals(List.of(), JsonPath.read(f, "$[0].platzierung[?(@.platz <= 2)].name"));
        mvc.perform(get(t.basis + "/ergebnisse")).andExpect(jsonPath("$.amtlich").value(false));

        t.matchAmtlich(gold);
        t.matchAmtlich(bronze);
        f = finale();
        assertEquals(true, JsonPath.<Boolean>read(f, "$[0].fertig"));
        assertEquals(List.of("Vier R", "Drei R", "Zwei R", "Eins R"), JsonPath.read(f, "$[0].platzierung[*].name"));
        mvc.perform(get(t.basis + "/ergebnisse")).andExpect(jsonPath("$.amtlich").value(true));
    }

    /** Der neu erfasste Zettel ändert den Sieger, das Finale hat schon begonnen: Das Büro entscheidet mit Begründung. */
    @Test
    void strittigerSiegerNurMitBegruendung() throws Exception {
        zettel(hf1, ZETTEL).andExpect(status().isOk());
        t.matchAmtlich(hf1);
        halbfinaleZwei();
        tablet(gold, "{\"saetzeA\":[[\"10\",\"10\",\"10\"]],\"saetzeB\":[[\"9\",\"9\",\"9\"]],\"version\":%d}").andExpect(status().isOk());

        // Unterschriebener Zettel: neu erfassen nur mit Begründung
        mvc.perform(post(t.basis + "/finale/match/" + hf1 + "/zettel/neu")).andExpect(status().isPreconditionRequired());
        mvc.perform(post(t.basis + "/finale/match/" + hf1 + "/zettel/neu").header("X-Apollon-Grund", "Abgetippt falsch"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.erfasst").value(false));
        zettel(hf1, TABLET).andExpect(status().isOk());
        assertEquals(true, match(hf1, "siegerStrittig"));
        assertEquals("B", match(hf1, "sieger"));
        assertTrue(((String) match(hf1, "zettelHinweis")).contains("Bitte entscheiden"));

        String sieger = "{\"sieger\":\"A\"}";
        mvc.perform(post(t.basis + "/finale/match/" + hf1 + "/sieger").contentType(MediaType.APPLICATION_JSON).content(sieger))
                .andExpect(status().isPreconditionRequired());
        mvc.perform(post(t.basis + "/finale/match/" + hf1 + "/sieger").contentType(MediaType.APPLICATION_JSON).content(sieger)
                .header("X-Apollon-Grund", "Kampfrichter")).andExpect(status().isOk());
        assertEquals("A", match(hf1, "sieger"));
        assertEquals(false, match(hf1, "siegerStrittig"));
        // Das Finale beginnt neu mit Eins
        assertEquals("Eins R", match(gold, "a.name"));
        assertEquals(List.of(), match(gold, "passenA"));
        mvc.perform(get(t.basis + "/eingabe/finale/" + gold)).andExpect(jsonPath("$.saetzeA.length()").value(0));
        mvc.perform(get(t.basis + "/aenderungen")).andExpect(jsonPath("$.eintraege[*].grund", hasItem("Kampfrichter")));
    }

    @Test
    void tabletDarfEingebenAberKeinenZettelErfassen() throws Exception {
        mvc.perform(get(t.basis + "/eingabe/finale/" + hf1).with(r -> {
                    r.setRemoteAddr("192.0.2.31");
                    return r;
                })).andExpect(status().isOk())
                .andExpect(jsonPath("$.wort").value("Satz"))
                .andExpect(jsonPath("$.pfeileJeSatz").value(3))
                .andExpect(jsonPath("$.werteA", hasItem("10")));
        mvc.perform(get(t.basis + "/finale/match/" + hf1 + "/zettel").with(r -> {
            r.setRemoteAddr("192.0.2.31");
            return r;
        })).andExpect(status().isForbidden());
        // Falscher Wert und Satz nach dem Ende werden abgewiesen
        tablet(hf1, "{\"saetzeA\":[[\"10\",\"10\",\"12\"]],\"saetzeB\":[[\"9\",\"9\",\"9\"]],\"version\":%d}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("Eine 12 gibt es hier nicht")));
        // Veraltete Version eines zweiten Tablets
        mvc.perform(put(t.basis + "/eingabe/finale/" + hf1).contentType(MediaType.APPLICATION_JSON)
                .content("{\"saetzeA\":[],\"saetzeB\":[],\"version\":99}")).andExpect(status().isConflict());
        assertNull(match(hf1, "sieger"));
    }
}
