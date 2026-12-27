package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Wizard 7: Viererfinale Recurve im Satzsystem (SpO 6.4.3.2.5) und Dreierfeld mit Freilos. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:wizard7;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class FinaleControllerTest {

    @Autowired
    MockMvc mvc;

    TestTurnier t;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Finaltest","typ":"HALLE","datum":"2027-01-16","distanzen":1,"finale":true,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":4},
                            {"bogenart":"COMPOUND","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":8}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Eins;R;R;m;01.01.1980
                Zwei;R;R;m;01.01.1980
                Drei;R;R;m;01.01.1980
                Vier;R;R;m;01.01.1980
                Fuenf;R;R;m;01.01.1980
                Ca;C;C;m;01.01.1980
                Cb;C;C;m;01.01.1980
                Cc;C;C;m;01.01.1980
                """);
        t.ergebnis("Eins", 1, 290, 20, 10);
        t.ergebnis("Zwei", 1, 285, 15, 15);
        t.ergebnis("Drei", 1, 280, 10, 20);
        t.ergebnis("Vier", 1, 275, 5, 25);
        t.ergebnis("Fuenf", 1, 270, 0, 30);
        t.ergebnis("Ca", 1, 290, 20, 10);
        t.ergebnis("Cb", 1, 285, 15, 15);
        t.ergebnis("Cc", 1, 280, 10, 20);
        t.amtlich();
    }

    private String uebersicht() throws Exception {
        return mvc.perform(get(t.basis + "/finale")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private long match(String json, int klasse, int runde, int nummer) {
        return ((Number) JsonPath.<java.util.List<Object>>read(json,
                "$[" + klasse + "].runden[?(@.runde == " + runde + ")].matches[" + (nummer - 1) + "].id").get(0)).longValue();
    }

    private int version(long match) throws Exception {
        return JsonPath.<java.util.List<Integer>>read(uebersicht(), "$[*].runden[*].matches[?(@.id == " + match + ")].version").get(0);
    }

    /** Summen aus W7, danach unterschreiben alle (07 D3). */
    private String passen(long match, String a, String b, String stechen) throws Exception {
        int version = version(match);
        mvc.perform(put(t.basis + "/finale/match/" + match).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passenA\":[" + a + "],\"passenB\":[" + b + "],\"stechenSieger\":" + stechen + ",\"version\":" + version + "}"))
                .andExpect(status().isOk());
        t.matchAmtlich(match);
        return uebersicht();
    }

    @Test
    void viererfinaleBisZurSiegerehrung() throws Exception {
        String u = mvc.perform(post(t.basis + "/finale/1/erstellen"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].satzsystem").value(true))
                .andExpect(jsonPath("$[0].runden[0].name").value("Halbfinale"))
                // Finaltabelle: 1 gegen 4, 3 gegen 2
                .andExpect(jsonPath("$[0].runden[0].matches[0].a.name").value("Eins R"))
                .andExpect(jsonPath("$[0].runden[0].matches[0].b.setz").value(4))
                .andExpect(jsonPath("$[0].runden[0].matches[1].a.setz").value(3))
                .andExpect(jsonPath("$[0].runden[2].name").value("Um Platz 3"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        // Halbfinale 1: Eins gewinnt 6:2 nach 4 Sätzen
        u = passen(match(u, 0, 1, 1), "28,27,29,30", "29,25,27,28", "null");
        org.junit.jupiter.api.Assertions.assertEquals("A", JsonPath.read(u, "$[0].runden[0].matches[0].sieger"));
        org.junit.jupiter.api.Assertions.assertEquals("Eins R", JsonPath.read(u, "$[0].runden[1].matches[0].a.name"));

        // Halbfinale 2: 5:5 nach 5 Sätzen, Stechen nötig
        u = passen(match(u, 0, 1, 2), "28,27,29,26,28", "27,28,29,28,27", "null");
        org.junit.jupiter.api.Assertions.assertEquals("STECHEN_NOETIG", JsonPath.read(u, "$[0].runden[0].matches[1].status"));
        u = passen(match(u, 0, 1, 2), "28,27,29,26,28", "27,28,29,28,27", "\"B\"");
        org.junit.jupiter.api.Assertions.assertEquals("Zwei R", JsonPath.read(u, "$[0].runden[1].matches[0].b.name"));
        org.junit.jupiter.api.Assertions.assertEquals("Vier R", JsonPath.read(u, "$[0].runden[2].matches[0].a.name"));

        // ein zweites Gerät mit veraltetem Stand wird abgewiesen
        long hf1 = match(u, 0, 1, 1);
        mvc.perform(put(t.basis + "/finale/match/" + hf1).contentType(MediaType.APPLICATION_JSON)
                .content("{\"passenA\":[28,27,29,30],\"passenB\":[29,25,27,28],\"version\":" + (version(hf1) - 1) + "}"))
                .andExpect(status().isConflict());

        u = passen(match(u, 0, 2, 1), "30,29,30", "28,28,29", "null");
        u = passen(match(u, 0, 0, 1), "27,27,27", "28,28,28", "null");
        org.junit.jupiter.api.Assertions.assertEquals(true, JsonPath.read(u, "$[0].fertig"));
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of("Eins R", "Zwei R", "Drei R", "Vier R"),
                JsonPath.read(u, "$[0].platzierung[*].name"));

        // Halbfinale ist jetzt fest
        mvc.perform(put(t.basis + "/finale/match/" + match(u, 0, 1, 1)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passenA\":[20,27,29,30],\"passenB\":[29,25,27,28],\"version\":" + version(hf1) + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("nicht mehr ändern")));
        // Setzliste steht fest: kein Los oder Stechen mehr
        mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isBadRequest());
    }

    /**
     * 14 M22 Fund P1: Der Abschluss muss wissen, welche Finals fehlen. Recurve wird zu Ende geschossen, bei Compound ist
     * nur der Finalbaum erstellt, dort gelten die Plätze der Qualifikation.
     */
    @Test
    void abschlussNenntOffeneFinals() throws Exception {
        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.offeneFinals", org.hamcrest.Matchers.contains("Recurve Herren", "Compound Herren")))
                .andExpect(jsonPath("$.klassen[0].finaleOffen").value(true));
        finalgroesse(2, 4);
        mvc.perform(post(t.basis + "/finale/2/erstellen")).andExpect(status().isOk());
        String u = mvc.perform(post(t.basis + "/finale/1/erstellen")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        u = passen(match(u, 0, 1, 1), "30,30,30", "20,20,20", "null");
        u = passen(match(u, 0, 1, 2), "20,20,20", "30,30,30", "null");
        u = passen(match(u, 0, 2, 1), "30,30,30", "20,20,20", "null");
        passen(match(u, 0, 0, 1), "30,30,30", "20,20,20", "null");

        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.offeneFinals", org.hamcrest.Matchers.contains("Compound Herren")))
                .andExpect(jsonPath("$.klassen[0].finaleOffen").value(false))
                .andExpect(jsonPath("$.klassen[0].mitFinale").value(true))
                .andExpect(jsonPath("$.klassen[1].finaleOffen").value(true))
                .andExpect(jsonPath("$.klassen[1].mitFinale").value(false));
    }

    /** Hat das Büro in Station 6 „kein Finale“ gewählt, fehlt beim Abschluss auch keins (14 M22 Fund P1). */
    @Test
    void abschlussOhneGewolltesFinale() throws Exception {
        finalgroesse(1, 0);
        finalgroesse(2, 0);
        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.offeneFinals.length()").value(0))
                .andExpect(jsonPath("$.klassen[1].finaleOffen").value(false));
    }

    private void finalgroesse(int klasse, int groesse) throws Exception {
        mvc.perform(post(t.basis + "/gleichstaende/finalgroesse").contentType(MediaType.APPLICATION_JSON)
                .content("{\"klasse\":" + klasse + ",\"groesse\":" + groesse + "}")).andExpect(status().isOk());
    }

    /**
     * Drei Compound-Schützen bei höchstens 8: Das Büro wird gefragt (04_Offene_Fragen Nr. 11).
     * Wählt es 4, gibt es ein Viererfeld, Setzplatz 1 hat ein Freilos.
     */
    @Test
    void kleinesFeldMitFreilos() throws Exception {
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[1].groesseFrage").value(true))
                .andExpect(jsonPath("$.klassen[1].schuetzen").value(3));
        mvc.perform(get(t.basis + "/ablauf")).andExpect(jsonPath("$.stationen[5].ampel").value("GELB"));
        mvc.perform(post(t.basis + "/finale/2/erstellen"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("nur 3 Schützen")));

        mvc.perform(post(t.basis + "/gleichstaende/finalgroesse").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":2,\"groesse\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[1].groesseFrage").value(false))
                .andExpect(jsonPath("$.klassen[1].finalgroesse").value(4));
        mvc.perform(post(t.basis + "/finale/2/erstellen"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].satzsystem").value(false))
                .andExpect(jsonPath("$[1].runden[0].matches.length()").value(2))
                .andExpect(jsonPath("$[1].runden[0].matches[0].freilos").value(true))
                .andExpect(jsonPath("$[1].runden[1].matches[0].a.name").value("Ca C"));
        mvc.perform(get(t.basis + "/ablauf")).andExpect(jsonPath("$.stationen[6].ampel").value("GELB"));
    }

    /** Das Büro entscheidet "kein Finale": die Klasse verschwindet aus Wizard 7. */
    @Test
    void bueroWaehltKeinFinale() throws Exception {
        mvc.perform(post(t.basis + "/gleichstaende/finalgroesse").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":2,\"groesse\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[1].groesseFrage").value(false))
                .andExpect(jsonPath("$.klassen[1].finalgroesse").value(0));
        mvc.perform(get(t.basis + "/finale")).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(post(t.basis + "/gleichstaende/finalgroesse").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":2,\"groesse\":12}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ohneGeklaerteGleichstaendeKeinFinale() throws Exception {
        t.ergebnisMit("Fuenf", 1, 275, 5, 25, "Zettel berichtigt", false).andExpect(status().isOk());
        mvc.perform(post(t.basis + "/finale/1/erstellen"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Erst die Gleichstände klären (Station 6)."));
    }
}
