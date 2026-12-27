package de.apollon.server.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Turnier nachträglich ändern (14 M3), je Zeile der Tabelle erlaubt und abgewiesen. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:aendern;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/aendern"})
@AutoConfigureMockMvc
class TurnierAendernTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

    private static final String TURNIER = """
            {"name":"Hallenturnier","typ":"HALLE","datum":"2027-11-20","ort":"Hamm","veranstalter":"BSC Hamm",
             "durchgaenge":1,"distanzen":2,"termine":[{"datum":"2027-11-20","uhrzeit":"10:00"}],
             "meisterschaft":false,"mannschaften":true,"mannschaftsregel":"APOLLON","finale":true,"schiessleitung":"LINKS",
             "scheiben":10,"schuetzenJeScheibe":4,
             "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":4},
                        {"bogenart":"RECURVE","altersklasse":"MASTER","geschlecht":"MAENNLICH","finalgroesse":0},
                        {"bogenart":"COMPOUND","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":0}]}
            """;

    /** Bernd wird 2028 fünfzig und wechselt dann von Herren zu Master (SpO 0.7.1.1). */
    private static final String CSV = """
            Name;Vorname;Verein;Geschlecht;Geburtsdatum;Bogen
            Adler;Anton;BSC Hamm;M;01.02.1990;Recurve
            Bach;Bernd;BSC Hamm;M;01.02.1978;Recurve
            Cramer;Carl;BSC Hamm;M;01.02.1991;Recurve
            Dorn;Dirk;BSC Hamm;M;01.02.1992;Recurve
            """;

    @SuppressWarnings("unchecked")
    private Map<String, Object> wunsch(String basis) throws Exception {
        Map<String, Object> w = mapper.readValue(TURNIER, Map.class);
        w.put("version", version(basis));
        return w;
    }

    private int version(String basis) throws Exception {
        return JsonPath.read(json(basis + "/einstellungen"), "$.version");
    }

    private String json(String pfad) throws Exception {
        return mvc.perform(get(pfad)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions senden(String basis, Map<String, Object> w) throws Exception {
        return mvc.perform(put(basis + "/einstellungen").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(w)));
    }

    /** Ändert genau eine Angabe. */
    private ResultActions aendern(String basis, String feld, Object wert) throws Exception {
        Map<String, Object> w = wunsch(basis);
        w.put(feld, wert);
        return senden(basis, w);
    }

    private void abgelehnt(String basis, String feld, Object wert, String grund) throws Exception {
        aendern(basis, feld, wert).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString(grund)));
    }

    private TestTurnier mitTeilnehmern() throws Exception {
        return TestTurnier.mit(mvc, TURNIER, CSV);
    }

    private String ohneTeilnehmer() throws Exception {
        String t = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content(TURNIER))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return "/api/turnier/" + JsonPath.read(t, "$.id");
    }

    private static List<Map<String, Object>> klassen(String... bogenUndAlter) {
        List<Map<String, Object>> l = new ArrayList<>();
        for (int i = 0; i < bogenUndAlter.length; i += 2) {
            l.add(new java.util.HashMap<>(Map.of("bogenart", bogenUndAlter[i], "altersklasse", bogenUndAlter[i + 1],
                    "geschlecht", "MAENNLICH", "finalgroesse", i == 0 ? 4 : 0)));
        }
        return l;
    }

    @Test
    void ohneAenderungPassiertNichts() throws Exception {
        String b = mitTeilnehmern().basis;
        senden(b, wunsch(b)).andExpect(status().isOk()).andExpect(jsonPath("$.geaendert.length()").value(0))
                .andExpect(jsonPath("$.wechsel.length()").value(0));
    }

    @Test
    void ohneTeilnehmerGehtAlles() throws Exception {
        String b = ohneTeilnehmer();
        Map<String, Object> w = wunsch(b);
        w.put("typ", "FREILUFT");
        w.put("runde", "FREILUFT");
        w.put("meisterschaft", true);
        w.put("ebene", "KREIS");
        w.put("mannschaftsregel", "SPO");
        senden(b, w).andExpect(status().isOk());
        String t = json(b);
        assertEquals("FREILUFT", JsonPath.read(t, "$.typ"));
        assertEquals(true, JsonPath.read(t, "$.meisterschaft"));
        assertEquals(List.of(1, 2, 3), JsonPath.read(t, "$.klassen[*].nummer"));
    }

    @Test
    void grundlagenSindMitTeilnehmernFest() throws Exception {
        String b = mitTeilnehmern().basis;
        abgelehnt(b, "distanzen", 1, "schon Teilnehmer gemeldet");
        abgelehnt(b, "runde", "FREILUFT", "schon Teilnehmer gemeldet");
        Map<String, Object> w = wunsch(b);
        w.put("meisterschaft", true);
        w.put("ebene", "KREIS");
        senden(b, w).andExpect(status().isBadRequest());
    }

    @Test
    void nameNachDemErstenErgebnisStehtImProtokoll() throws Exception {
        TestTurnier t = mitTeilnehmern();
        t.ergebnis("Anton", 1, 260, 10, 10);
        aendern(t.basis, "name", "Nikolausturnier").andExpect(status().isOk())
                .andExpect(jsonPath("$.geaendert", hasItem("Name: Nikolausturnier")));
        assertTrue(json(t.basis + "/druck").contains("Nikolausturnier"));
        List<Map<String, Object>> e = JsonPath.read(json(t.basis + "/aenderungen"), "$.eintraege[?(@.feld == 'Name')]");
        assertEquals(1, e.size());
        assertEquals("Hallenturnier", e.get(0).get("alt"));
        assertEquals("Nikolausturnier", e.get(0).get("neu"));
    }

    @Test
    void abDemErstenErgebnisIstVielesFest() throws Exception {
        TestTurnier t = mitTeilnehmern();
        String b = t.basis;
        aendern(b, "schiessleitung", "RECHTS").andExpect(status().isOk());
        aendern(b, "schiessleitung", "LINKS").andExpect(status().isOk());
        aendern(b, "scheiben", 12).andExpect(status().isOk());
        aendern(b, "scheiben", 10).andExpect(status().isOk());
        t.ergebnis("Anton", 1, 260, 10, 10);
        abgelehnt(b, "datum", "2027-11-19", "Es sind schon Ergebnisse erfasst");
        abgelehnt(b, "schiessleitung", "RECHTS", "Es sind schon Ergebnisse erfasst");
        abgelehnt(b, "scheiben", 12, "Es sind schon Ergebnisse erfasst");
        abgelehnt(b, "mannschaften", false, "Es sind schon Ergebnisse erfasst");
        aendern(b, "termine", List.of(Map.of("datum", "2027-11-20", "uhrzeit", "11:30"))).andExpect(status().isOk());
        aendern(b, "international", true).andExpect(status().isOk());
        aendern(b, "finale", false).andExpect(status().isOk());
    }

    @Test
    void klasseHinzufuegenUndEntfernenLaesstNummernStehen() throws Exception {
        TestTurnier t = mitTeilnehmern();
        t.ergebnis("Anton", 1, 260, 10, 10);
        // Master ist leer und fällt weg, Blankbogen kommt hinten dazu
        aendern(t.basis, "klassen", klassen("RECURVE", "HERREN", "COMPOUND", "HERREN", "BLANKBOGEN", "HERREN")).andExpect(status().isOk());
        assertEquals(List.of(1, 3, 4), JsonPath.read(json(t.basis), "$.klassen[*].nummer"));
        abgelehnt(t.basis, "klassen", klassen("COMPOUND", "HERREN"), "sind 4 Schützen gemeldet");
    }

    @Test
    void startgruppeHinzufuegenLaesstStartplaetzeStehen() throws Exception {
        TestTurnier t = mitTeilnehmern();
        List<String> vorher = JsonPath.read(json(t.basis + "/teilnehmer"), "$.teilnehmer[*].startplatz");
        assertFalse(vorher.contains(null));
        aendern(t.basis, "durchgaenge", 2).andExpect(status().isOk());
        assertEquals(vorher, JsonPath.read(json(t.basis + "/teilnehmer"), "$.teilnehmer[*].startplatz"));
        assertEquals(2, (int) JsonPath.read(json(t.basis), "$.durchgaenge"));

        long anton = t.ids.get("Anton");
        List<Map<String, Object>> k = klassen("RECURVE", "HERREN", "RECURVE", "MASTER", "COMPOUND", "HERREN");
        k.get(0).put("durchgang", 2);
        Map<String, Object> w = wunsch(t.basis);
        w.put("durchgaenge", 2);
        w.put("klassen", k);
        senden(t.basis, w).andExpect(status().isOk());
        List<Integer> gruppe = JsonPath.read(json(t.basis + "/teilnehmer"), "$.teilnehmer[?(@.id == " + anton + ")].durchgang");
        assertEquals(List.of(2), gruppe);
        abgelehnt(t.basis, "durchgaenge", 1, "In der 2. Startgruppe sind 4 Schützen gemeldet");
    }

    @Test
    void anderesDatumWechseltDieKlasseErstNachDerVorschau() throws Exception {
        TestTurnier t = mitTeilnehmern();
        Map<String, Object> w = wunsch(t.basis);
        w.put("datum", "2028-01-15");
        w.put("termine", List.of(Map.of("datum", "2028-01-15", "uhrzeit", "10:00")));
        mvc.perform(post(t.basis + "/druck/STARTLISTE").contentType(MediaType.APPLICATION_JSON).content("{\"gedruckt\":true}"));
        w.put("version", version(t.basis));
        mvc.perform(post(t.basis + "/einstellungen/vorschau").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(w)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.wechsel.length()").value(1))
                .andExpect(jsonPath("$.wechsel[0].name", containsString("Bach")))
                .andExpect(jsonPath("$.wechsel[0].nach", containsString("Master")));
        assertEquals(1, klasseVon(t, "Bernd"));
        assertEquals("2027-11-20", JsonPath.read(json(t.basis), "$.datum"));

        senden(t.basis, w).andExpect(status().isOk());
        assertEquals(2, klasseVon(t, "Bernd"));
        assertEquals(1, klasseVon(t, "Anton"));
        assertEquals("2028-01-15", JsonPath.read(json(t.basis), "$.datum"));
    }

    /** 14 M11: Klassengruppen lassen sich ändern, bis Mannschaften gemeldet sind. Dieselbe Angabe ist keine Änderung. */
    @Test
    @SuppressWarnings("unchecked")
    void klassengruppenAendern() throws Exception {
        TestTurnier t = mitTeilnehmern();
        Map<String, Object> w = wunsch(t.basis);
        List<Map<String, Object>> klassen = (List<Map<String, Object>>) w.get("klassen");
        Map<String, Object> herren = klassen.stream().filter(k -> "HERREN".equals(k.get("altersklasse")) && "RECURVE".equals(k.get("bogenart"))).findFirst().orElseThrow();
        Map<String, Object> master = klassen.stream().filter(k -> "MASTER".equals(k.get("altersklasse")) && "RECURVE".equals(k.get("bogenart"))).findFirst().orElseThrow();
        herren.put("mannschaftIn", "HERREN|MAENNLICH");
        master.put("mannschaftIn", "MASTER|MAENNLICH");
        String gleich = mvc.perform(post(t.basis + "/einstellungen/vorschau").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(w)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertFalse(gleich.contains("Mannschaft Recurve"), gleich);
        master.put("mannschaftIn", "HERREN|MAENNLICH");
        senden(t.basis, w).andExpect(status().isOk());
        assertEquals(List.of("HERREN|MAENNLICH"), JsonPath.read(json(t.basis + "/einstellungen"),
                "$.vorbelegung.klassen[?(@.bogenklasse == 'RECURVE' && @.altersgruppe == 'MASTER')].mannschaftIn"));
    }

    private int klasseVon(TestTurnier t, String vorname) throws Exception {
        return JsonPath.<List<Integer>>read(json(t.basis + "/teilnehmer"), "$.teilnehmer[?(@.vorname == '" + vorname + "')].klasseNummer").get(0);
    }

    @Test
    void mannschaftsregelNurOhneMannschaften() throws Exception {
        TestTurnier t = mitTeilnehmern();
        aendern(t.basis, "mannschaftsregel", "SPO").andExpect(status().isOk());
        aendern(t.basis, "mannschaftsregel", "APOLLON").andExpect(status().isOk());
        mvc.perform(post(t.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Hamm 1\",\"teilnehmer\":["
                + t.ids.get("Anton") + "," + t.ids.get("Carl") + "," + t.ids.get("Dirk") + "]}")).andExpect(status().is2xxSuccessful());
        abgelehnt(t.basis, "mannschaftsregel", "SPO", "schon Mannschaften gebildet");
    }

    @Test
    void finaleBisEsErstelltIst() throws Exception {
        TestTurnier t = mitTeilnehmern();
        int ringe = 260;
        for (String n : t.ids.keySet()) {
            t.ergebnis(n, 1, ringe, 10, 10);
            t.ergebnis(n, 2, ringe--, 10, 10);
        }
        List<Map<String, Object>> k = klassen("RECURVE", "HERREN", "RECURVE", "MASTER", "COMPOUND", "HERREN");
        k.get(0).put("finalgroesse", 8);
        aendern(t.basis, "klassen", k).andExpect(status().isOk());
        aendern(t.basis, "name", "Hallenturnier").andExpect(status().isOk());
        t.amtlich();
        mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().is2xxSuccessful());
        abgelehnt(t.basis, "klassen", k, "schon erstellt");
        abgelehnt(t.basis, "finale", false, "Ein Finale ist schon erstellt");
    }

    @Test
    void zweiOffeneFenster() throws Exception {
        String b = mitTeilnehmern().basis;
        Map<String, Object> eins = wunsch(b);
        Map<String, Object> zwei = wunsch(b);
        eins.put("klassen", klassen("RECURVE", "HERREN", "COMPOUND", "HERREN"));
        zwei.put("ort", "Unna");
        senden(b, eins).andExpect(status().isOk());
        assertNotEquals(eins.get("version"), version(b));
        senden(b, zwei).andExpect(status().isConflict());
        assertEquals("Hamm", JsonPath.read(json(b), "$.ort"));
    }

    @Test
    void nachDemAbschlussMitBegruendung() throws Exception {
        TestTurnier t = mitTeilnehmern();
        for (String n : t.ids.keySet()) {
            t.ergebnis(n, 1, 260, 10, 10);
            t.ergebnis(n, 2, 260, 10, 10);
        }
        mvc.perform(post(t.basis + "/abschliessen").contentType(MediaType.APPLICATION_JSON).content("{\"abgeschlossen\":true}"))
                .andExpect(status().is2xxSuccessful());
        Map<String, Object> w = wunsch(t.basis);
        w.put("ort", "Unna");
        senden(t.basis, w).andExpect(status().is(428));
        mvc.perform(put(t.basis + "/einstellungen").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(w))
                .header("X-Apollon-Grund", URLEncoder.encode("Halle verlegt", StandardCharsets.UTF_8)).header("X-Apollon-Bestaetigt", "true"))
                .andExpect(status().isOk());
        assertEquals("Unna", JsonPath.read(json(t.basis), "$.ort"));
    }

    /** Turniere von vor 07 F2 prüfen Rekorde, ohne dass eine Ebene gewählt ist. Sie müssen änderbar bleiben. */
    @Test
    void alteRekordeOhneEbenen() throws Exception {
        String b = ohneTeilnehmer();
        jdbc.update("UPDATE turnier SET rekorde = TRUE WHERE id = ?", Long.parseLong(b.substring(b.lastIndexOf('/') + 1)));
        Map<String, Object> w = wunsch(b);
        w.put("rekorde", true);
        w.put("ort", "Unna");
        senden(b, w).andExpect(status().isOk()).andExpect(jsonPath("$.geaendert.length()").value(1));
    }

    @Test
    void nurAmLaptop() throws Exception {
        String b = ohneTeilnehmer();
        mvc.perform(get(b + "/einstellungen").with(r -> {
            r.setRemoteAddr("192.0.2.44");
            return r;
        })).andExpect(status().isForbidden());
    }
}
