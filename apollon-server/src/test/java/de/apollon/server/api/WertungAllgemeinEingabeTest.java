package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe B3: Zähler nach der Gleichstandsregel, Prüfung nach der Rundenvorgabe, dritter Zähler gespeichert. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:wertungallgemein;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class WertungAllgemeinEingabeTest {

    @Autowired
    MockMvc mvc;

    private TestTurnier halle() throws Exception {
        return TestTurnier.mit(mvc, """
                {"name":"Halle","typ":"HALLE","datum":"2027-01-16",
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Rudi;R;Recurve;m;01.01.1980
                """);
    }

    @Test
    void eingabeNenntDieZaehlerfelderDesRegelwerks() throws Exception {
        TestTurnier t = halle();
        mvc.perform(get(t.basis + "/eingabe"))
                .andExpect(jsonPath("$.eingabeart").value("PFEILWERTE"))
                .andExpect(jsonPath("$.zaehler3").doesNotExist())
                .andExpect(jsonPath("$.zaehlerFelder.length()").value(2))
                .andExpect(jsonPath("$.zaehlerFelder[0].name").value("10er"))
                .andExpect(jsonPath("$.zaehlerFelder[1].feld").value(2));
        mvc.perform(get(t.basis + "/eingabe/1/1"))
                .andExpect(jsonPath("$.schuetzen[0].eingabeart").value("PFEILWERTE"))
                .andExpect(jsonPath("$.schuetzen[0].zonen.length()").value(0));
    }

    @Test
    void summenWerdenNachDerRundenvorgabeGeprueft() throws Exception {
        TestTurnier t = halle();
        long id = t.ids.get("Rudi");
        mvc.perform(post(t.basis + "/eingabe/pruefen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + id + ",\"distanz\":1,\"ringe\":301,\"zaehler1\":0,\"zaehler2\":0,\"nurRinge\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gueltig").value(false))
                .andExpect(jsonPath("$.meldungen[0]", containsString("300")));
        mvc.perform(post(t.basis + "/eingabe/pruefen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + id + ",\"distanz\":1,\"ringe\":280,\"zaehler1\":20,\"zaehler2\":8,\"nurRinge\":false}"))
                .andExpect(jsonPath("$.gueltig").value(true));
    }

    @Test
    void pfeileErgebenZaehlerUndDritterZaehlerBleibtNull() throws Exception {
        TestTurnier t = halle();
        long id = t.ids.get("Rudi");
        mvc.perform(put(t.basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + id
                                + ",\"pfeile\":[\"10\",\"10\",\"9\"],\"version\":null}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].ringe").value(29))
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].zaehler1").value(2))
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].zaehler2").value(1))
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].zaehler3").value(0));
    }
}
