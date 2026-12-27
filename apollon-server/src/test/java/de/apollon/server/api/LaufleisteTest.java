package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe C4: Laufleiste mit Finals. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:laufleiste;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/laufleiste"})
@AutoConfigureMockMvc
class LaufleisteTest {

    @Autowired
    MockMvc mvc;

    private List<String> laufleiste(TestTurnier t) throws Exception {
        return JsonPath.read(t.json(t.basis + "/monitor"), "$.laufleiste");
    }

    private String uebersicht(TestTurnier t) throws Exception {
        return mvc.perform(get(t.basis + "/finale")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private void passen(TestTurnier t, long match, String a, String b) throws Exception {
        int version = JsonPath.<List<Integer>>read(uebersicht(t), "$[*].runden[*].matches[?(@.id == " + match + ")].version").get(0);
        mvc.perform(put(t.basis + "/finale/match/" + match).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passenA\":[" + a + "],\"passenB\":[" + b + "],\"stechenSieger\":null,\"version\":" + version + "}"))
                .andExpect(status().isOk());
        t.matchAmtlich(match);
    }

    /** Nach dem letzten Match bleibt der Monitor beim Finale. Die Qualifikation nennt sonst einen anderen auf Platz 1 (Probelauf M22). */
    @Test
    void monitorBleibtNachDemFinaleBeimFinalbaum() throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum\n");
        for (int i = 1; i <= 4; i++) csv.append("S").append(i).append(";R;R;m;01.01.1980\n");
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Fertig","typ":"HALLE","datum":"2027-01-16","distanzen":1,"finale":true,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":4}]}
                """, csv.toString());
        for (int i = 1; i <= 4; i++) t.ergebnis("S" + i, 1, 291 - i, 21 - i, 9 + i);
        t.amtlich();
        mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isOk());
        assertEquals("ERGEBNISSE", JsonPath.read(t.json(t.basis + "/monitor"), "$.ansicht"));
        for (int runde = 0; runde < 2; runde++) {
            List<Integer> offen = JsonPath.read(uebersicht(t), "$[0].runden[*].matches[?(@.a != null && @.b != null && @.sieger == null)].id");
            for (Integer m : offen) passen(t, m, "27,27,27", "30,30,30");
        }
        assertEquals(List.of(), JsonPath.<List<Integer>>read(uebersicht(t), "$[0].runden[*].matches[?(@.sieger == null)].id"));
        assertEquals("FINALE", JsonPath.read(t.json(t.basis + "/monitor"), "$.ansicht"));
    }

    /** Klasse mit 16 Schützen und gestartetem Finale meldet Achtelfinale, danach das Viertelfinale mit Uhrzeit. */
    @Test
    void sechzehnSchuetzenMeldenAchtelfinale() throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum\n");
        for (int i = 1; i <= 16; i++) csv.append("S").append(i).append(";R;R;m;01.01.1980\n");
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Laufleiste","typ":"HALLE","datum":"2027-01-16","distanzen":1,"finale":true,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":16}]}
                """, csv.toString());
        for (int i = 1; i <= 16; i++) t.ergebnis("S" + i, 1, 291 - i, 21 - i, 9 + i);
        t.amtlich();
        assertEquals(List.of(), laufleiste(t));

        String u = mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Integer> runde1 = JsonPath.read(u, "$[0].runden[?(@.runde == 1)].matches[*].id");
        assertEquals(8, runde1.size());
        // erstellt, aber noch keine Passe: noch nichts in der Leiste
        assertEquals(List.of(), laufleiste(t));

        passen(t, runde1.get(0), "28", "27");
        List<String> l = laufleiste(t);
        assertEquals(1, l.size());
        assertEquals("FINALE", JsonPath.read(t.json(t.basis + "/monitor"), "$.ansicht"));
        assertTrue(l.get(0).endsWith(": Achtelfinale auf Scheibe 1 bis 8"), l.get(0));

        for (Integer m : runde1) passen(t, m, "30,30,30", "27,27,27");
        l = laufleiste(t);
        assertTrue(l.get(0).matches(".*: Viertelfinale ab [0-9]{2}:[0-9]{2}"), l.get(0));

        // Meldung des Büros kommt dazu
        mvc.perform(put(t.basis + "/monitor/einstellung").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ansicht\":\"AUTOMATISCH\",\"meldung\":\"Pause bis 14:30\",\"tempo\":0,\"naechsteStartgruppe\":true}"))
                .andExpect(status().isOk());
        assertEquals("Pause bis 14:30", laufleiste(t).get(1));
    }
}
