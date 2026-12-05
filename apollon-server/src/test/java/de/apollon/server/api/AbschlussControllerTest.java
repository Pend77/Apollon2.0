package de.apollon.server.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.Charset;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Wizard 4 und 8: Drucksachen, Ergebnislisten, Mannschaftswertung, Quali, CSV und Abschluss. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:wizard48;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/abschluss"})
@AutoConfigureMockMvc
class AbschlussControllerTest {

    @Autowired
    MockMvc mvc;

    TestTurnier t;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Abschlusstest","typ":"HALLE","datum":"2027-01-16","distanzen":1,"meisterschaft":true,"ebene":"LAND",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}],
                 "meisterschaftsdaten":{"startgeld":10,"qualiRinge":275,"qualiAnzahl":2}}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;R;m;01.01.1980
                Bert;B;BSC;R;m;01.01.1980
                Carl;C;BSC;R;m;01.01.1980
                Dora;D;SV;R;m;01.01.1980
                """);
        String ids = t.basis + "/mannschaften";
        mvc.perform(post(ids).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"BSC I\",\"teilnehmer\":["
                + t.ids.get("Anton") + "," + t.ids.get("Bert") + "," + t.ids.get("Carl") + "]}")).andExpect(status().isCreated());
    }

    /** Abgeschlossene Turniere lassen sich löschen. Der Schützenstamm bleibt. */
    @Test
    void loeschenNurNachAbschluss() throws Exception {
        t.ergebnis("Anton", 1, 280, 14, 12);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(t.basis))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Nur abgeschlossene Turniere")));
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(t.basis))
                .andExpect(status().isOk());
        mvc.perform(get(t.basis + "/ablauf")).andExpect(status().isNotFound());
        mvc.perform(get("/api/stamm/schuetzen?suche=Anton")).andExpect(jsonPath("$[0].vorname").value("Anton"));
    }

    @Test
    void druckdatenMitAmpelUndHaekchen() throws Exception {
        mvc.perform(get(t.basis + "/druck"))
                .andExpect(jsonPath("$.turnier.pfeileProPasse").value(3))
                .andExpect(jsonPath("$.teilnehmer.length()").value(4))
                .andExpect(jsonPath("$.teilnehmer[0].startgeld").value(10))
                .andExpect(jsonPath("$.mannschaften[0].mitglieder.length()").value(3))
                .andExpect(jsonPath("$.dokumente[*].schluessel", hasItem("STARTKARTEN")))
                .andExpect(jsonPath("$.warnungen", hasItem("4 Teilnehmer ohne Passnummer.")));
        mvc.perform(post(t.basis + "/druck/STARTLISTE")).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/ablauf")).andExpect(jsonPath("$.stationen[3].ampel").value("GELB"));
        mvc.perform(post(t.basis + "/druck/SCHIESSZETTEL")).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/ablauf")).andExpect(jsonPath("$.stationen[3].ampel").value("GRUEN"));
        mvc.perform(post(t.basis + "/druck/QUATSCH"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Diese Drucksache gibt es nicht."));
    }

    @Test
    void ergebnisseMannschaftQualiUndCsv() throws Exception {
        t.ergebnis("Anton", 1, 280, 14, 12);
        t.ergebnis("Bert", 1, 270, 10, 14);
        t.ergebnis("Dora", 1, 290, 20, 10);
        // Carl fehlt noch: Mannschaft ist geplatzt, Carl steht ohne Platz am Ende
        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.klassen[0].zeilen[*].vorname", contains("Dora", "Anton", "Bert", "Carl")))
                .andExpect(jsonPath("$.klassen[0].zeilen[3].platz").isEmpty())
                .andExpect(jsonPath("$.mannschaften[0].zeilen[0].geplatzt").value(true))
                // Quali nur nach Ringen ab 275 (04 Nr. 41), die Zahl der Quali-Plätze schneidet nichts ab (Nr. 43)
                .andExpect(jsonPath("$.qualifikation[0].namen", contains("Dora D", "Anton A")));

        t.ergebnis("Carl", 1, 260, 8, 14);
        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.mannschaften[0].zeilen[0].platz").value(1))
                .andExpect(jsonPath("$.mannschaften[0].zeilen[0].ringe").value(810));

        byte[] csv = mvc.perform(get(t.basis + "/ergebnisse.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andReturn().getResponse().getContentAsByteArray();
        String text = new String(csv, Charset.forName("windows-1252"));
        org.junit.jupiter.api.Assertions.assertTrue(text.startsWith("Start_Nr;Name;Verein;Klasse;K_Name;k_Zif;"), text);
        org.junit.jupiter.api.Assertions.assertTrue(text.contains("D, Dora;SV;1;Recurve Herren;6.20.10"), text);
        org.junit.jupiter.api.Assertions.assertTrue(text.contains(";290;20;10;1"), text);

        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/ablauf")).andExpect(jsonPath("$.stationen[?(@.station == 'ABSCHLUSS')].ampel").value("GRUEN"));
    }
}
