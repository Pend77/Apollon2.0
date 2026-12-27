package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe B4: Ein Turnier nach World Archery über die echte API. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:waturnier;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/waturnier"})
@AutoConfigureMockMvc
class WaTurnierTest {

    @Autowired
    MockMvc mvc;

    @Test
    void freiluftNachWorldArcheryMitKuerzelUndEntfernung() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"WA Freiluft","typ":"FREILUFT","regelwerk":"WA","runde":"FREI_72","datum":"2026-06-13",
                 "finale":true,
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"U18","geschlecht":"WEIBLICH","finalgroesse":104},
                            {"bogenklasse":"RECURVE","altersgruppe":"AB50","geschlecht":"MAENNLICH"},
                            {"bogenklasse":"BAREBOW","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Uta;U;Recurve;w;15.12.2009
                Otto;O;Recurve;m;31.12.1976
                Bert;B;Blankbogen;m;01.01.1990
                """);
        String turnier = t.json("/api/turnier/" + t.basis.substring(t.basis.lastIndexOf('/') + 1));
        assertEquals("WA", JsonPath.read(turnier, "$.regelwerk"));
        assertEquals("RU18W", JsonPath.read(turnier, "$.klassen[0].spoZiffer"));
        assertEquals("R50M", JsonPath.read(turnier, "$.klassen[1].spoZiffer"));
        // Book 2, 4.5.2.2 und 4.5.1.2: Größe aus den WA-Größen, 104 ist erlaubt
        assertEquals(104, (int) JsonPath.read(turnier, "$.klassen[0].finalgroesse"));

        String liste = t.json(t.basis + "/teilnehmer");
        assertEquals(List.of("Recurve U18 Damen"), JsonPath.read(liste, "$.teilnehmer[?(@.vorname == 'Uta')].klasse"));
        assertEquals(List.of("Recurve 50+ Herren"), JsonPath.read(liste, "$.teilnehmer[?(@.vorname == 'Otto')].klasse"));
        assertEquals(List.of("BAREBOW"), JsonPath.read(liste, "$.teilnehmer[?(@.vorname == 'Bert')].bogen"));

        // Recurve 50+ schießt 60 m, Recurve U18 auch, Barebow 50 m (Book 2, 4.5.1.1)
        String druck = t.json(t.basis + "/druck");
        assertEquals(List.of(60), JsonPath.read(druck, "$.teilnehmer[?(@.vorname == 'Otto')].entfernung"));
        assertEquals(List.of(50), JsonPath.read(druck, "$.teilnehmer[?(@.vorname == 'Bert')].entfernung"));

        // Im Freien X, 10 bis 1. Gleichstand erst X (Feld 2), dann 10er (Book 3, 12.5.1)
        mvc.perform(get(t.basis + "/eingabe"))
                .andExpect(jsonPath("$.zaehlerFelder[1].name").value("X"));

        // 12 ist bei World Archery keine Finalgröße
        mvc.perform(post(t.basis + "/gleichstaende/finalgroesse").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"groesse\":12}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("24")));
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.finalgroessen[2]").value(24));
    }

    @Test
    void feldFinaleUeberZieleMitFreilosen() throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum\n");
        for (int i = 1; i <= 20; i++) csv.append("S").append(i).append(";N;Compound;m;01.01.1990\n");
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"WA Feld","typ":"FELD","regelwerk":"WA","runde":"FELD","datum":"2026-07-04","finale":true,
                 "klassen":[{"bogenklasse":"COMPOUND","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"}]}
                """, csv.toString());
        for (int i = 1; i <= 20; i++) {
            t.ergebnis("S" + i, 1, 190 - i, 20, 10);
            t.ergebnis("S" + i, 2, 190 - i, 20, 10);
        }
        t.amtlich();
        // 20 Schützen: kein Feld für 24, das Büro wählt 16 (Book 2, 4.5.2.5)
        mvc.perform(post(t.basis + "/gleichstaende/finalgroesse").contentType(MediaType.APPLICATION_JSON)
                .content("{\"klasse\":1,\"groesse\":16}")).andExpect(status().isOk());
        String finale = mvc.perform(post(t.basis + "/finale/1/erstellen"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(JsonPath.<Boolean>read(finale, "$[0].parcours"));
        assertEquals(6, (int) JsonPath.read(finale, "$[0].maxPassen"));
        // 1/8: 6 Ziele zu 3 Pfeilen, Halbfinale 4 Ziele (4.5.2.5.1 und 4.5.2.6)
        assertEquals(6, (int) JsonPath.read(finale, "$[0].runden[0].matches[0].maxPassen"));
        assertEquals(4, (int) JsonPath.read(finale, "$[0].runden[2].matches[0].maxPassen"));
        assertEquals(18, (int) JsonPath.read(finale, "$[0].runden[0].matches[0].maxProPasse"));
    }
}
