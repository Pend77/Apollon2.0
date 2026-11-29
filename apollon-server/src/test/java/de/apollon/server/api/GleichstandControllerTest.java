package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Wizard 6: Finale mit 4 Plätzen. Bert und Carl sind völlig gleich (Los um die Setzposition),
 * Dora, Egon und Fritz haben 270 Ringe an der Finalgrenze (Stechen, unabhängig von den Zählern).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:wizard6;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class GleichstandControllerTest {

    @Autowired
    MockMvc mvc;

    TestTurnier t;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Gleichstand","typ":"HALLE","datum":"2027-01-16","distanzen":1,"finale":true,"vereinsmannschaften":true,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":4}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;R;m;01.01.1980
                Bert;B;BSC;R;m;01.01.1980
                Carl;C;BSC;R;m;01.01.1980
                Dora;D;SV;R;m;01.01.1980
                Egon;E;SV;R;m;01.01.1980
                Fritz;F;SV;R;m;01.01.1980
                """);
    }

    private void alleErgebnisse() throws Exception {
        t.ergebnis("Anton", 1, 290, 20, 10);
        t.ergebnis("Bert", 1, 280, 10, 20);
        t.ergebnis("Carl", 1, 280, 10, 20);
        t.ergebnis("Dora", 1, 270, 0, 30);
        t.ergebnis("Egon", 1, 270, 0, 30);
        t.ergebnis("Fritz", 1, 270, 1, 28);
    }

    @Test
    void ohneVollstaendigeErgebnisseNochNichts() throws Exception {
        t.ergebnis("Anton", 1, 290, 20, 10);
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].vollstaendig").value(false))
                .andExpect(jsonPath("$.klassen[0].fehlend").value(5))
                .andExpect(jsonPath("$.klassen[0].faelle", hasSize(0)));
    }

    @Test
    void findetStechenUndLosUndKlaertSie() throws Exception {
        alleErgebnisse();
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].faelle[0].art").value("STECHEN"))
                .andExpect(jsonPath("$.klassen[0].faelle[0].ringe").value(270))
                .andExpect(jsonPath("$.klassen[0].faelle[0].beteiligte[*].name", containsInAnyOrder("Dora D", "Egon E", "Fritz F")))
                // Dora und Egon sind völlig gleich, teilen aber Platz 5 (Fritz hat mehr 10er). Ihr Los wäre für die
                // Setzliste ohne Bedeutung und wird deshalb nicht vorgelegt.
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'LOS')].beteiligte[*].name", containsInAnyOrder("Bert B", "Carl C")));
        mvc.perform(get(t.basis + "/ablauf")).andExpect(jsonPath("$.stationen[5].ampel").value("GELB"));

        // "Wer hat gewonnen?": Fritz vor Dora vor Egon
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"reihenfolge\":[" + t.ids.get("Fritz") + "," + t.ids.get("Dora") + "," + t.ids.get("Egon") + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'STECHEN')].erledigt").value(true))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'LOS')]", hasSize(1)));

        String nachLos = mvc.perform(post(t.basis + "/gleichstaende/losen?klasse=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'LOS')].erledigt").value(true))
                .andExpect(jsonPath("$.klassen[0].auslosungen[0]", containsString(" vor ")))
                .andExpect(jsonPath("$.klassen[0].wiederholbar").value(true))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        List<Integer> los = JsonPath.read(nachLos, "$.klassen[0].faelle[?(@.art == 'LOS')].beteiligte[*].los");
        org.junit.jupiter.api.Assertions.assertEquals(List.of(1, 2), los.stream().sorted().toList());

        mvc.perform(post(t.basis + "/gleichstaende/losen?klasse=1&wiederholen=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[0].auslosungen", hasSize(2)))
                .andExpect(jsonPath("$.klassen[0].wiederholbar").value(false));
        mvc.perform(post(t.basis + "/gleichstaende/losen?klasse=1&wiederholen=true"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Die Auslosung wurde schon einmal wiederholt."));

        mvc.perform(get(t.basis + "/ablauf")).andExpect(jsonPath("$.stationen[5].ampel").value("GRUEN"));
    }

    @Test
    void stechenBrauchtAlleBeteiligten() throws Exception {
        alleErgebnisse();
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"reihenfolge\":[" + t.ids.get("Fritz") + "," + t.ids.get("Dora") + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("genau einmal")));
    }

    @Test
    void vereinsmannschaftenAusDenBesten() throws Exception {
        alleErgebnisse();
        mvc.perform(post(t.basis + "/gleichstaende/vereinsmannschaften"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vereinsmannschaftenGebildet").value(2));
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.mannschaften[*].name", containsInAnyOrder("BSC (Recurve)", "SV (Recurve)")));
        // erneut bilden ersetzt statt zu verdoppeln
        mvc.perform(post(t.basis + "/gleichstaende/vereinsmannschaften")).andExpect(jsonPath("$.vereinsmannschaftenGebildet").value(2));
    }
}
