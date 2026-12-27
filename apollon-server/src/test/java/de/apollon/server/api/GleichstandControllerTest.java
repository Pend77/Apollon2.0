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
        t.amtlich();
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

        // "Wer kommt weiter?": ein Platz ist frei, Fritz gewinnt das Stechen
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"weiter\":[" + t.ids.get("Fritz") + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'STECHEN')].erledigt").value(true))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'LOS')]", hasSize(1)));

        String nachLos = mvc.perform(post(t.basis + "/gleichstaende/losen?klasse=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'LOS')].erledigt").value(true))
                .andExpect(jsonPath("$.klassen[0].auslosungen[0]", org.hamcrest.Matchers.matchesPattern("\\d{2}\\.\\d{2}\\.\\d{4}, \\d{2}:\\d{2}: .* vor .*")))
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

    /** 04_Offene_Fragen Nr. 12: Vorschlag 4 bei 6 Schützen. Wählt das Büro 8, gibt es kein Stechen mehr. */
    @Test
    void bueroAendertFinalgroesse() throws Exception {
        alleErgebnisse();
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].finalgroesse").value(4))
                .andExpect(jsonPath("$.klassen[0].groesseGeaendert").value(false));
        mvc.perform(post(t.basis + "/gleichstaende/finalgroesse").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"groesse\":8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[0].finalgroesse").value(8))
                .andExpect(jsonPath("$.klassen[0].groesseGeaendert").value(true))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'STECHEN')]", hasSize(0)));
        // zurück zum Vorschlag
        mvc.perform(post(t.basis + "/gleichstaende/finalgroesse").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"groesse\":null}"))
                .andExpect(jsonPath("$.klassen[0].finalgroesse").value(4));
    }

    /** SpO 6.4.3.1.1: Es kommen so viele weiter, wie Plätze frei sind. Hier ist es einer. */
    @Test
    void stechenBrauchtGenauSoVieleWiePlaetzeFrei() throws Exception {
        alleErgebnisse();
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'STECHEN')].plaetze").value(1));
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"weiter\":[" + t.ids.get("Fritz") + "," + t.ids.get("Dora") + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("genau 1 Schützen")));
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"weiter\":[" + t.ids.get("Anton") + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("beteiligt")));
    }

    private void stechenFritz() throws Exception {
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"weiter\":[" + t.ids.get("Fritz") + "]}"))
                .andExpect(status().isOk());
    }

    /** 06_Umsetzung_Review Aufgabe 4: Ein korrigiertes Ergebnis macht das Stechen ungültig. */
    @Test
    void korrekturNachStechenOeffnetDenFallWieder() throws Exception {
        alleErgebnisse();
        stechenFritz();
        mvc.perform(post(t.basis + "/gleichstaende/losen?klasse=1")).andExpect(status().isOk());
        t.ergebnisMit("Dora", 1, 270, 2, 26, "Zettel berichtigt", false).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].hinweis", containsString("Ein Ergebnis wurde nach Stechen oder Los geändert. Bitte neu klären.")))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'STECHEN')].erledigt").value(false))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'STECHEN')].beteiligte[*].stechen", containsInAnyOrder(0, 0, 0)))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'LOS')].erledigt").value(false));
        mvc.perform(get(t.basis + "/ablauf")).andExpect(jsonPath("$.stationen[5].ampel").value("GELB"));
        mvc.perform(post(t.basis + "/finale/1/erstellen"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Gleichstände klären")));
        // Neu stechen räumt die alte Entscheidung auf
        stechenFritz();
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].hinweis").doesNotExist())
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'STECHEN')].erledigt").value(true));
    }

    @Test
    void korrekturBeiUnbeteiligtemLaesstLosStehen() throws Exception {
        alleErgebnisse();
        stechenFritz();
        mvc.perform(post(t.basis + "/gleichstaende/losen?klasse=1")).andExpect(status().isOk());
        t.ergebnisMit("Anton", 1, 289, 19, 11, "Zettel berichtigt", false).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].hinweis").doesNotExist())
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'STECHEN')].erledigt").value(true))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'LOS')].erledigt").value(true));
    }

    @Test
    void nachFinalbeginnBleibtAllesUndEsGibtEineWarnung() throws Exception {
        alleErgebnisse();
        stechenFritz();
        mvc.perform(post(t.basis + "/gleichstaende/losen?klasse=1")).andExpect(status().isOk());
        String u = mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        Number match = JsonPath.read(u, "$[0].runden[0].matches[0].id");
        Number version = JsonPath.read(u, "$[0].runden[0].matches[0].version");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(t.basis + "/finale/match/" + match)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passenA\":[28],\"passenB\":[27],\"stechenSieger\":null,\"version\":" + version + "}"))
                .andExpect(status().isOk());
        t.ergebnisMit("Fritz", 1, 270, 0, 30, "Zettel berichtigt", false).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].hinweis", containsString("Das Finale hat schon begonnen")))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'STECHEN')].erledigt").value(true))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'LOS')].erledigt").value(true));
    }

    @Test
    void vereinsmannschaftenAusDenBesten() throws Exception {
        alleErgebnisse();
        mvc.perform(post(t.basis + "/gleichstaende/vereinsmannschaften"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vereinsmannschaftenGebildet").value(2));
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.mannschaften[*].name", containsInAnyOrder("BSC (Recurve Herren)", "SV (Recurve Herren)")));
        // erneut bilden ersetzt statt zu verdoppeln
        mvc.perform(post(t.basis + "/gleichstaende/vereinsmannschaften")).andExpect(jsonPath("$.vereinsmannschaftenGebildet").value(2));
    }
}
