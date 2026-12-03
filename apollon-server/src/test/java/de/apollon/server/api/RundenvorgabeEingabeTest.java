package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rundenvorgabe je Schütze: Pfeilwerte je Auflage und Pfeilzahl je Typ nach SpO (06_Umsetzung_Review Aufgabe 3). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:rundenvorgabe;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class RundenvorgabeEingabeTest {

    @Autowired
    MockMvc mvc;

    private static String pfeile(String wert, int anzahl) {
        return "[\"" + String.join("\",\"", Collections.nCopies(anzahl, wert)) + "\"]";
    }

    /** Compound schießt in der Halle Spot (Ringe 10 bis 6, SpO 6.4.1.2.2). Eine 3 wird abgewiesen. */
    @Test
    void dreiAufDemSpotWirdAbgewiesen() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Spot","typ":"HALLE","datum":"2027-01-16",
                 "klassen":[{"bogenart":"COMPOUND","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Carl;C;C;m;01.01.1980
                """);
        mvc.perform(get(t.basis + "/eingabe/1/1"))
                .andExpect(jsonPath("$.schuetzen[0].auflage").value("Spot"))
                .andExpect(jsonPath("$.schuetzen[0].pfeilwerte.length()").value(6));
        mvc.perform(put(t.basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + t.ids.get("Carl")
                                + ",\"pfeile\":[\"10\",\"3\"],\"version\":null}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Spot")));
    }

    /** SpO 6.6.2: Feld 12 Scheiben zu 3 Pfeilen je Distanz. Nach 36 Pfeilen ist die Distanz vollständig. */
    @Test
    void feldDistanzNach36PfeilenVollstaendig() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Feld","typ":"FELD","datum":"2027-06-16",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Fritz;F;R;m;01.01.1980
                """);
        long id = t.ids.get("Fritz");
        mvc.perform(get(t.basis + "/eingabe/1/1")).andExpect(jsonPath("$.schuetzen[0].pfeileProDistanz").value(36));
        for (int d = 1; d <= 2; d++) {
            mvc.perform(put(t.basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"distanz\":" + d + ",\"eintraege\":[{\"teilnehmerId\":" + id
                                    + ",\"pfeile\":" + pfeile("6", 36) + ",\"version\":null}]}"))
                    .andExpect(status().isOk());
        }
        mvc.perform(get(t.basis + "/eingabe"))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[0].status").value("FERTIG"));
    }
}
