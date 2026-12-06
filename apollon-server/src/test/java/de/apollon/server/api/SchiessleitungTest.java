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
import java.util.TreeMap;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Entfernungen zur Schießleitung hin sortiert, Nachmeldung und „neu sortieren“ (09 K6). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:schiessleitung;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/schiessleitung"})
@AutoConfigureMockMvc
class SchiessleitungTest {

    @Autowired
    MockMvc mvc;

    private static final String KLASSEN = """
            "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                       {"bogenart":"RECURVE","altersklasse":"MASTER","geschlecht":"MAENNLICH"},
                       {"bogenart":"COMPOUND","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]""";

    private TestTurnier turnier(String name, String schiessleitung) throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n");
        for (int i = 1; i <= 4; i++) csv.append("C").append(i).append(";Compound;Verein ").append(i).append(";C;m;01.01.1990\n");
        for (int i = 1; i <= 4; i++) csv.append("H").append(i).append(";Herr;Verein ").append(i).append(";R;m;01.01.1990\n");
        return TestTurnier.mit(mvc, "{\"name\":\"" + name + "\",\"typ\":\"FREILUFT\",\"datum\":\"2027-06-05\","
                + (schiessleitung == null ? "" : "\"schiessleitung\":\"" + schiessleitung + "\",") + KLASSEN + "}", csv.toString());
    }

    /** Entfernung je Scheibe der ersten Startgruppe. */
    private static Map<Integer, Integer> entfernungen(String plan) {
        List<Map<String, Object>> scheiben = JsonPath.read(plan, "$.durchgaenge[0].scheiben");
        Map<Integer, Integer> out = new TreeMap<>();
        for (var s : scheiben) out.put((Integer) s.get("nummer"), (Integer) s.get("entfernung"));
        return out;
    }

    @Test
    void w1SchlaegtLinksVorUndFragtBeiFeldNicht() throws Exception {
        String typen = mvc.perform(get("/api/wizard/turnier/typen")).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(List.of("LINKS", "RECHTS"), JsonPath.read(typen, "$[?(@.runde == 'FREILUFT')].schiessleitung[*].wert"));
        assertEquals(List.of("LINKS", "RECHTS", "KEINE"), JsonPath.read(typen, "$[?(@.runde == 'HALLE')].schiessleitung[*].wert"));
        assertEquals(List.of(true), JsonPath.read(typen, "$[?(@.runde == 'HALLE')].schiessleitung[?(@.wert == 'LINKS')].vorgeschlagen"));
        assertEquals(List.of(), JsonPath.read(typen, "$[?(@.runde == 'FELD')].schiessleitung[*]"));

        // Ohne Angabe gilt der Vorschlag: die größte Entfernung bei Scheibe 1
        TestTurnier t = turnier("Ohne Angabe", null);
        String plan = t.json(t.basis + "/scheibenplan");
        assertEquals("LINKS", JsonPath.read(plan, "$.schiessleitung"));
        assertEquals(Map.of(1, 70, 2, 50), entfernungen(plan));
    }

    @Test
    void rechtsLiegtDieGroessteEntfernungHinten() throws Exception {
        TestTurnier t = turnier("Rechts", "RECHTS");
        String plan = t.json(t.basis + "/scheibenplan");
        assertEquals("RECHTS", JsonPath.read(plan, "$.schiessleitung"));
        assertEquals(Map.of(1, 50, 2, 70), entfernungen(plan));
        assertNull(JsonPath.read(plan, "$.durchgaenge[0].sortierung"));
        // Der Auflagenplan und der Monitor kennen die Seite
        mvc.perform(get(t.basis + "/auflagenplan")).andExpect(jsonPath("$.schiessleitung").value("RECHTS"));
        mvc.perform(get(t.basis + "/monitor")).andExpect(jsonPath("$.schiessleitung").value("RECHTS"));
        // Die Einstellung geht in Vorlagen mit (09 K6 Punkt 6)
        String id = t.basis.substring(t.basis.lastIndexOf('/') + 1);
        mvc.perform(get("/api/vorlagen/vorbelegung").param("quelle", "turnier:" + id))
                .andExpect(jsonPath("$.schiessleitung").value("RECHTS"))
                .andExpect(jsonPath("$.vorlage.schiessleitung").value("RECHTS"));
    }

    /**
     * Eine Nachmeldung mit neuer Entfernung kommt hinten auf eine neue Scheibe und bricht die Sortierung. W3 warnt,
     * sortiert aber nicht still um. „Neu sortieren“ stellt die Reihenfolge wieder her und wird protokolliert (A2).
     */
    @Test
    void nachmeldungWarntUndNeuSortierenStelltDieReihenfolgeHer() throws Exception {
        TestTurnier t = turnier("Nachmeldung", "LINKS");
        t.ergebnis("H1", 1, 300, 10, 5);
        mvc.perform(post(t.basis + "/teilnehmer/import?nurPruefen=false").contentType(MediaType.TEXT_PLAIN)
                .content("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\nM1;Master;Verein 9;R;m;01.01.1970\n"))
                .andExpect(status().isOk());
        String plan = mvc.perform(post(t.basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"durchgang\":1,\"proScheibe\":4,\"verteilung\":\"NUR_NEUE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durchgaenge[0].sortierung", containsString("Scheibe 3 mit 60 m liegt neben Scheibe 2 mit 50 m")))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(Map.of(1, 70, 2, 50, 3, 60), entfernungen(plan));

        String danach = mvc.perform(post(t.basis + "/scheibenplan/startgruppe/1/sortieren"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durchgaenge[0].sortierung").doesNotExist())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(Map.of(1, 70, 2, 60, 3, 50), entfernungen(danach));
        // Wer zusammen schoss, schießt weiter zusammen: die Compounds jetzt auf Scheibe 3
        List<String> compound = JsonPath.read(danach, "$.durchgaenge[0].scheiben[?(@.nummer == 3)].plaetze[*].name");
        assertEquals(4, compound.size());
        assertFalse(compound.stream().anyMatch(n -> n.contains("Master")));

        String p = t.json(t.basis + "/aenderungen");
        List<Map<String, Object>> startplaetze = JsonPath.read(p, "$.eintraege[?(@.art == 'STARTPLATZ')]");
        // Die Nachmeldung bekommt einen Platz (1), dann wechseln 4 Compounds und 1 Master die Scheibe
        assertEquals(6, startplaetze.size(), p);
        assertEquals(List.of("2A"), JsonPath.read(p, "$.eintraege[?(@.art == 'STARTPLATZ' && @.alt == '3A')].neu"));
    }

    @Test
    void halleOhneSortierungZeigtKeineSchiessleitung() throws Exception {
        String antwort = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Halle ohne","typ":"HALLE","datum":"2027-01-16","schiessleitung":"KEINE",
                                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String basis = "/api/turnier/" + JsonPath.read(antwort, "$.id");
        mvc.perform(get(basis + "/scheibenplan")).andExpect(jsonPath("$.schiessleitung").doesNotExist());
        mvc.perform(post(basis + "/scheibenplan/startgruppe/1/sortieren")).andExpect(status().isBadRequest());
    }
}
