package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 14 M19: Mannschaft im Feld nach World Archery Book 2, 4.5.2.7, vom Melden bis zur Ergebnisliste. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:wamannschaft;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/wamannschaft"})
@AutoConfigureMockMvc
class WaMannschaftTest {

    @Autowired
    MockMvc mvc;

    private ResultActions melden(TestTurnier t, String name, String... wer) throws Exception {
        String ids = Stream.of(wer).map(x -> String.valueOf(t.ids.get(x))).collect(Collectors.joining(","));
        return mvc.perform(post(t.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"teilnehmer\":[" + ids + "]}"));
    }

    @Test
    void feldmannschaftAusDreiBoegen() throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n");
        for (char v : "ABCD".toCharArray()) {
            csv.append(v).append("r;X;SV ").append(v).append(";Recurve;m;01.01.1990\n");
            csv.append(v).append("c;X;SV ").append(v).append(";Compound;m;01.01.1990\n");
            csv.append(v).append("b;X;SV ").append(v).append(";Barebow;m;01.01.1990\n");
        }
        csv.append("A2;X;SV A;Recurve;m;01.01.1990\nAw;X;SV A;Recurve;w;01.01.1990\n");
        // 13 B7: Der Rekord einer Mannschaft im Feld gilt für alle Bogenarten zusammen
        mvc.perform(post("/api/rekorde").contentType(MediaType.APPLICATION_JSON).content("""
                {"regelwerk":"WA","runde":"FELD","bogenklasse":"ALLE","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH",
                 "mannschaft":true,"ebene":"LAND","gebiet":"Westfalen","ringe":850,"inhaber":"Alt","datum":"2020-01-18"}
                """)).andExpect(status().isOk());
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"WA Feld","typ":"FELD","regelwerk":"WA","runde":"FELD","datum":"2027-06-05","finale":true,
                 "rekorde":true,"rekordebenen":[{"ebene":"LAND","gebiet":"Westfalen"}],
                 "mannschaften":true,"mannschaftsregel":"SPO",
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH","finalgroesse":0},
                            {"bogenklasse":"COMPOUND","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH","finalgroesse":0},
                            {"bogenklasse":"BAREBOW","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH","finalgroesse":0},
                            {"bogenklasse":"RECURVE","altersgruppe":"ALLGEMEIN","geschlecht":"WEIBLICH","finalgroesse":0}]}
                """, csv.toString());
        String liste = t.json(t.basis + "/teilnehmer");
        assertTrue(JsonPath.<Boolean>read(liste, "$.jeBogenEiner"));
        assertTrue(JsonPath.<String>read(liste, "$.mannschaftsregelText").contains("je einen Schützen mit Recurve, Compound, Barebow"));
        melden(t, "falsch", "Ar", "A2", "Ab").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("je einen Schützen")));
        melden(t, "falsch", "Aw", "Ac", "Ab").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("dasselbe Geschlecht")));
        // Der Compound zuerst: Die Wertung hängt trotzdem an der ersten Klasse der Gruppe
        for (char v : "ABCD".toCharArray()) melden(t, "Team " + v, v + "c", v + "r", v + "b").andExpect(status().isCreated());

        for (String x : t.ids.keySet()) {
            int ringe = 150 - (x.charAt(0) - 'A') * 10;
            for (int d = 1; d <= 2; d++) t.ergebnis(x, d, ringe, 5, 5);
        }
        t.amtlich();
        String e = t.json(t.basis + "/ergebnisse");
        assertEquals("Herren", JsonPath.read(e, "$.mannschaften[0].titel"));
        assertEquals(900, (int) JsonPath.read(e, "$.mannschaften[0].zeilen[0].ringe"));
        assertEquals("LR", JsonPath.read(e, "$.mannschaften[0].zeilen[0].rekord"));
        org.junit.jupiter.api.Assertions.assertNull(JsonPath.<String>read(e, "$.mannschaften[0].zeilen[1].rekord"));

        String f = mvc.perform(post(t.basis + "/finale/1/erstellen?wettbewerb=MANNSCHAFT")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String m = "$[?(@.wettbewerb == 'MANNSCHAFT')]";
        assertEquals(List.of("Herren Mannschaft"), JsonPath.read(f, m + ".name"));
        assertEquals(List.of(4), JsonPath.read(f, m + ".groesse"));
        assertEquals(List.of(3), JsonPath.read(f, m + ".pfeileProPasse"));
        assertEquals(List.of(3), JsonPath.read(f, m + ".stechenPfeile"));
        long match = ((Number) JsonPath.<List<Object>>read(f, m + ".runden[0].matches[0].id").get(0)).longValue();
        int version = JsonPath.<List<Integer>>read(f, m + ".runden[0].matches[0].version").get(0);
        // 4 Ziele zu 3 Pfeilen, höchstens 18 Ringe
        mvc.perform(put(t.basis + "/finale/match/" + match).contentType(MediaType.APPLICATION_JSON)
                .content("{\"passenA\":[18,17,16,15],\"passenB\":[17,17,16,15],\"version\":" + version + "}")).andExpect(status().isOk());
        assertEquals(List.of("A"), JsonPath.read(t.json(t.basis + "/finale"), m + ".runden[0].matches[0].sieger"));
        mvc.perform(get(t.basis + "/pdf/FINALZETTEL?klasse=1&wettbewerb=MANNSCHAFT")).andExpect(status().isOk());
    }
}
