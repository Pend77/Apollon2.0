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

    /** Ein schon vorhandenes Turnier, z. B. die zweite Runde (14 M20). */
    static TestTurnier vorhanden(MockMvc mvc, long id) throws Exception {
        TestTurnier tt = new TestTurnier(mvc, "/api/turnier/" + id);
        List<Map<String, Object>> zeilen = JsonPath.read(tt.json(tt.basis + "/teilnehmer"), "$.teilnehmer");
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
     * Hakt die drei Unterschriften eines Finalzettels ab (07_Neue_Anforderungen D3). Summen aus W7 gelten als vom Zettel
     * übertragen, mit den Unterschriften ist das Match amtlich und die nächste Runde darf beginnen.
     */
    void matchAmtlich(long match) throws Exception {
        mvc.perform(put(basis + "/finale/match/" + match + "/unterschriften").contentType(MediaType.APPLICATION_JSON)
                .content("{\"a\":true,\"b\":true,\"schreiber\":true}")).andExpect(status().isOk());
    }

    /**
     * Macht alle Ergebnisse amtlich (07_Neue_Anforderungen D1): Jeder Zettel wird mit den Werten des Ergebnisses
     * erfasst und von Schütze und Schreiber unterschrieben. Dann Frist 0 Minuten und amtliche Gesamtliste aushängen.
     * Erst danach sind Stechen, Los und Finale möglich (04_Offene_Fragen Nr. 39).
     */
    void amtlich() throws Exception {
        List<Map<String, Object>> blaetter = JsonPath.read(json(basis + "/zettel"), "$.blaetter");
        for (Map<String, Object> b : blaetter) {
            int sg = (Integer) b.get("startgruppe");
            int scheibe = (Integer) b.get("scheibe");
            int d = (Integer) b.get("durchgang");
            String eingabe = json(basis + "/eingabe/" + sg + "/" + scheibe);
            List<Integer> ids = JsonPath.read(eingabe, "$.schuetzen[*].teilnehmerId");
            StringBuilder eintraege = new StringBuilder();
            for (int id : ids) {
                List<Map<String, Object>> werte = JsonPath.read(eingabe,
                        "$.schuetzen[?(@.teilnehmerId == " + id + ")].ergebnisse[?(@.distanz == " + d + ")]");
                if (werte.isEmpty()) continue;
                Map<String, Object> w = werte.get(0);
                if (!eintraege.isEmpty()) eintraege.append(',');
                eintraege.append("{\"teilnehmerId\":").append(id).append(",\"ringe\":").append(w.get("ringe"))
                        .append(",\"zaehler1\":").append(w.get("zaehler1")).append(",\"zaehler2\":").append(w.get("zaehler2"))
                        .append(",\"zaehler3\":").append(w.get("zaehler3"))
                        .append(",\"unterschriftSchuetze\":true,\"unterschriftSchreiber\":true}");
            }
            mvc.perform(put(basis + "/zettel/" + sg + "/" + scheibe + "/" + d).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"eintraege\":[" + eintraege + "]}")).andExpect(status().isOk());
        }
        mvc.perform(post(basis + "/gleichstaende/aushangfrist").contentType(MediaType.APPLICATION_JSON)
                .content("{\"minuten\":0}")).andExpect(status().isOk());
        mvc.perform(post(basis + "/aushang")).andExpect(status().isNoContent());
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
        int startgruppe = JsonPath.<List<Integer>>read(plan, "$.teilnehmer[?(@.id == " + id + ")].durchgang").get(0);
        String daten = json(basis + "/eingabe/" + startgruppe + "/" + scheibe);
        List<Integer> versionen = JsonPath.read(daten, "$.schuetzen[?(@.teilnehmerId == " + id + ")].ergebnisse[?(@.distanz == " + distanz + ")].version");
        String version = versionen.isEmpty() ? "null" : String.valueOf(versionen.get(0));
        var anfrage = put(basis + "/eingabe/" + startgruppe + "/" + scheibe).contentType(MediaType.APPLICATION_JSON)
                .content("{\"distanz\":" + distanz + ",\"eintraege\":[{\"teilnehmerId\":" + id + ",\"ringe\":" + ringe
                        + ",\"zaehler1\":" + z1 + ",\"zaehler2\":" + z2 + ",\"version\":" + version + "}]}");
        if (grund != null) anfrage.header("X-Apollon-Grund", java.net.URLEncoder.encode(grund, StandardCharsets.UTF_8));
        if (bestaetigt) anfrage.header("X-Apollon-Bestaetigt", "true");
        return mvc.perform(anfrage);
    }
}
