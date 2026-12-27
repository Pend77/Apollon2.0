package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Gruppen nach Pflock beim DSB im Feld (14 M6, 04 Nr. 10 und 68). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:pflock;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/pflock"})
@AutoConfigureMockMvc
class PflockTest {

    @Autowired
    MockMvc mvc;

    @Test
    void feldTeiltNachPflock() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Feld","typ":"FELD","datum":"2027-05-08","distanzen":1,"durchgaenge":1,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                            {"bogenart":"COMPOUND","altersklasse":"MASTER","geschlecht":"MAENNLICH"},
                            {"bogenart":"RECURVE","altersklasse":"SCHUELER_A","geschlecht":"MAENNLICH"},
                            {"bogenart":"BLANKBOGEN","altersklasse":"SCHUELER_A","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Rita;A;V1;R;m;01.01.1995
                Clara;B;V2;C;m;01.01.1970
                Sven;C;V3;R;m;01.01.2014
                Bela;D;V4;B;m;01.01.2014
                """);
        assertEquals(Map.of("Rita", "1 ROT", "Clara", "1 ROT", "Sven", "2 GELB", "Bela", "3 null"), plaetze(t));

        // Das Büro legt den fehlenden Pflock fest, die Einteilung bleibt bis zum neuen Verteilen
        mvc.perform(put(t.basis + "/scheibenplan/klassen/4/pflock").contentType(MediaType.APPLICATION_JSON).content("{\"pflock\":\"GELB\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.pflockOffen.length()").value(1))
                .andExpect(jsonPath("$.pflockOffen[0].pflock").value("GELB"));
        assertEquals("3 GELB", plaetze(t).get("Bela"));
        mvc.perform(post(t.basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"AUSLOSEN\"}")).andExpect(status().isOk());
        assertEquals(Map.of("Rita", "1 ROT", "Clara", "1 ROT", "Sven", "2 GELB", "Bela", "2 GELB"), plaetze(t));

        // Wo die Sportordnung den Pflock nennt, gilt er
        mvc.perform(put(t.basis + "/scheibenplan/klassen/1/pflock").contentType(MediaType.APPLICATION_JSON).content("{\"pflock\":\"GELB\"}"))
                .andExpect(status().isBadRequest());
        // Die Vorlage nimmt den festgelegten Pflock mit
        String druck = t.json(t.basis + "/druck");
        assertEquals(List.of("GELB"), JsonPath.read(druck, "$.teilnehmer[?(@.vorname=='Bela')].pflock"));
    }

    private static Map<String, String> plaetze(TestTurnier t) throws Exception {
        List<Map<String, Object>> l = JsonPath.read(t.json(t.basis + "/druck"), "$.teilnehmer");
        return l.stream().collect(java.util.stream.Collectors.toMap(x -> (String) x.get("vorname"), x -> x.get("scheibe") + " " + x.get("pflock")));
    }
}
