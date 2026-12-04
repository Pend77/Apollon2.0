package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Baut für Tests ein Turnier bis zum Ende des Turniertags über die echte API auf. */
final class TestTurnier {

    final MockMvc mvc;
    final String basis;
    /** Vorname zu Teilnehmer-ID. */
    final Map<String, Long> ids = new LinkedHashMap<>();

    private TestTurnier(MockMvc mvc, String basis) {
        this.mvc = mvc;
        this.basis = basis;
    }

    /**
     * @param turnierJson Anlage-Anfrage für Wizard 1
     * @param csv         Teilnehmer mit Kopfzeile
     */
    static TestTurnier mit(MockMvc mvc, String turnierJson, String csv) throws Exception {
        String t = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content(turnierJson))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        TestTurnier tt = new TestTurnier(mvc, "/api/turnier/" + JsonPath.read(t, "$.id"));
        mvc.perform(post(tt.basis + "/teilnehmer/import?nurPruefen=false").contentType(MediaType.TEXT_PLAIN).content(csv))
                .andExpect(status().isOk());
        mvc.perform(post(tt.basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"MELDEREIHENFOLGE\"}")).andExpect(status().isOk());
        String liste = tt.json(tt.basis + "/teilnehmer");
        List<Map<String, Object>> zeilen = JsonPath.read(liste, "$.teilnehmer");
        for (Map<String, Object> z : zeilen) tt.ids.put((String) z.get("vorname"), ((Number) z.get("id")).longValue());
        return tt;
    }

    String json(String pfad) throws Exception {
        return mvc.perform(get(pfad)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** Trägt ein Ergebnis ein. Werte: Ringe, Zähler 1, Zähler 2. */
    void ergebnis(String vorname, int distanz, int ringe, int z1, int z2) throws Exception {
        ergebnisMit(vorname, distanz, ringe, z1, z2, null, false).andExpect(status().isOk());
    }

    /**
     * Wie {@link #ergebnis}, aber mit Begründung und Bestätigung (07 A2) und ohne Prüfung der Antwort.
     *
     * @param grund null = ohne Begründung
     */
    org.springframework.test.web.servlet.ResultActions ergebnisMit(String vorname, int distanz, int ringe, int z1, int z2,
                                                                  String grund, boolean bestaetigt) throws Exception {
        long id = ids.get(vorname);
        String plan = json(basis + "/teilnehmer");
        String platz = JsonPath.<List<String>>read(plan, "$.teilnehmer[?(@.id == " + id + ")].startplatz").get(0);
        int scheibe = Integer.parseInt(platz.substring(0, platz.length() - 1));
        String daten = json(basis + "/eingabe/1/" + scheibe);
        List<Integer> versionen = JsonPath.read(daten, "$.schuetzen[?(@.teilnehmerId == " + id + ")].ergebnisse[?(@.distanz == " + distanz + ")].version");
        String version = versionen.isEmpty() ? "null" : String.valueOf(versionen.get(0));
        var anfrage = put(basis + "/eingabe/1/" + scheibe).contentType(MediaType.APPLICATION_JSON)
                .content("{\"distanz\":" + distanz + ",\"eintraege\":[{\"teilnehmerId\":" + id + ",\"ringe\":" + ringe
                        + ",\"zaehler1\":" + z1 + ",\"zaehler2\":" + z2 + ",\"version\":" + version + "}]}");
        if (grund != null) anfrage.header("X-Apollon-Grund", java.net.URLEncoder.encode(grund, StandardCharsets.UTF_8));
        if (bestaetigt) anfrage.header("X-Apollon-Bestaetigt", "true");
        return mvc.perform(anfrage);
    }
}
