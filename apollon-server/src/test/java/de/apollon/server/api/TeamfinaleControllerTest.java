package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Mannschafts- und Mixed-Finale (06_Umsetzung_Review Aufgabe 7, docs/02_Wizards.md W7).
 * Fünf Vereine mit je drei Herren, vier davon mit einer Dame. D und E haben gleich viele Ringe an der Finalgrenze.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:teamfinale;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class TeamfinaleControllerTest {

    @Autowired
    MockMvc mvc;

    TestTurnier t;

    private static final String VEREINE = "ABCDE";

    @BeforeEach
    void vorbereiten() throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n");
        for (char v : VEREINE.toCharArray()) {
            for (int i = 1; i <= 3; i++) csv.append(v).append(i).append(";X;SV ").append(v).append(";R;m;01.01.1990\n");
            if (v != 'E') csv.append(v).append("w;X;SV ").append(v).append(";R;w;01.01.1990\n");
        }
        t = TestTurnier.mit(mvc, """
                {"name":"Teamfinale","typ":"FREILUFT","datum":"2027-06-05","distanzen":2,"finale":true,"mannschaften":true,
                 "mannschaftsregel":"SPO",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":0},
                            {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH","finalgroesse":0}]}
                """, csv.toString());
        for (char v : VEREINE.toCharArray()) {
            mvc.perform(post(t.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"" + v + "\",\"teilnehmer\":[" + t.ids.get(v + "1") + "," + t.ids.get(v + "2") + ","
                            + t.ids.get(v + "3") + "]}")).andExpect(status().isCreated());
        }
    }

    /** Herren je Durchgang: A 300, B 290, C 280, D und E 270 (E mit mehr 10ern). Damen A 280 bis D 250. */
    private void alleErgebnisse() throws Exception {
        int[] herren = {300, 290, 280, 270, 270};
        int[] damen = {280, 270, 260, 250};
        for (int i = 0; i < VEREINE.length(); i++) {
            char v = VEREINE.charAt(i);
            for (int n = 1; n <= 3; n++) {
                for (int d = 1; d <= 2; d++) t.ergebnis(v + "" + n, d, herren[i], v == 'E' ? 12 : 10, 4);
            }
            if (i < damen.length) for (int d = 1; d <= 2; d++) t.ergebnis(v + "w", d, damen[i], 10, 4);
        }
        t.amtlich();
    }

    private long mannschaft(String name) throws Exception {
        return ((Number) JsonPath.<List<Object>>read(t.json(t.basis + "/teilnehmer"),
                "$.mannschaften[?(@.name == '" + name + "')].id").get(0)).longValue();
    }

    private String finale() throws Exception {
        return t.json(t.basis + "/finale");
    }

    private Object wert(String json, String wettbewerb, String pfad) {
        List<Object> l = JsonPath.read(json, "$[?(@.wettbewerb == '" + wettbewerb + "')]" + pfad);
        return l.get(0);
    }

    private String passen(long match, String a, String b, String rest) throws Exception {
        int version = JsonPath.<List<Integer>>read(finale(), "$[*].runden[*].matches[?(@.id == " + match + ")].version").get(0);
        var antwort = mvc.perform(put(t.basis + "/finale/match/" + match).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passenA\":[" + a + "],\"passenB\":[" + b + "]," + rest + "\"version\":" + version + "}"))
                .andReturn().getResponse();
        if (antwort.getStatus() != 200) return antwort.getContentAsString(StandardCharsets.UTF_8);
        // Summen aus W7, danach unterschreiben alle (07 D3)
        t.matchAmtlich(match);
        return finale();
    }

    private long match(String json, String wettbewerb, int runde, int nummer) {
        return ((Number) wert(json, wettbewerb, ".runden[?(@.runde == " + runde + ")].matches[" + (nummer - 1) + "].id")).longValue();
    }

    @Test
    void mannschaftsfinaleMitStechenUndEndplaetzen() throws Exception {
        alleErgebnisse();
        // Wizard 6: 5 Mannschaften, Finale mit 4. D und E stechen um einen Platz (SpO 6.5.3.1.1)
        String u = t.json(t.basis + "/gleichstaende");
        assertEquals(4, (Integer) JsonPath.<List<Integer>>read(u, "$.klassen[?(@.wettbewerb == 'MANNSCHAFT')].finalgroesse").get(0));
        assertEquals("STECHEN", JsonPath.<List<String>>read(u, "$.klassen[?(@.wettbewerb == 'MANNSCHAFT')].faelle[0].art").get(0));
        assertEquals(1, (Integer) JsonPath.<List<Integer>>read(u, "$.klassen[?(@.wettbewerb == 'MANNSCHAFT')].faelle[0].plaetze").get(0));
        assertEquals("Recurve Herren Mannschaft", JsonPath.<List<String>>read(u, "$.klassen[?(@.wettbewerb == 'MANNSCHAFT')].name").get(0));

        mvc.perform(post(t.basis + "/finale/1/erstellen?wettbewerb=MANNSCHAFT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Gleichstände klären")));
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"wettbewerb\":\"MANNSCHAFT\",\"weiter\":[" + mannschaft("D") + "]}"))
                .andExpect(status().isOk());

        String f = mvc.perform(post(t.basis + "/finale/1/erstellen?wettbewerb=MANNSCHAFT"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(6, (Integer) wert(f, "MANNSCHAFT", ".pfeileProPasse"));
        assertEquals(3, (Integer) wert(f, "MANNSCHAFT", ".stechenPfeile"));
        // Setzliste: 1 A gegen 4 D, 3 C gegen 2 B
        assertEquals("A", wert(f, "MANNSCHAFT", ".runden[0].matches[0].a.name"));
        assertEquals("D", wert(f, "MANNSCHAFT", ".runden[0].matches[0].b.name"));
        assertEquals(3, ((List<?>) wert(f, "MANNSCHAFT", ".runden[0].matches[0].a.mitglieder")).size());

        // Halbfinale 1: A gewinnt nach 3 Sätzen 6:0 (Sieg bei 5)
        f = passen(match(f, "MANNSCHAFT", 1, 1), "55,55,55", "50,50,50", "");
        assertEquals("A", wert(f, "MANNSCHAFT", ".runden[0].matches[0].sieger"));
        // Halbfinale 2: 4:4 nach 4 Sätzen, Stechen mit je einem Pfeil je Mitglied (SpO 6.5.3.3.8)
        long hf2 = match(f, "MANNSCHAFT", 1, 2);
        f = passen(hf2, "55,50,50,50", "50,55,50,50", "");
        assertEquals("STECHEN_NOETIG", wert(f, "MANNSCHAFT", ".runden[0].matches[1].status"));
        String gleich = passen(hf2, "55,50,50,50", "50,55,50,50", "\"stechenA\":[10,9,9],\"stechenB\":[9,10,9],");
        assertEquals(true, gleich.contains("Wessen Pfeil liegt näher am Zentrum"));
        f = passen(hf2, "55,50,50,50", "50,55,50,50", "\"stechenA\":[10,9,9],\"stechenB\":[9,10,9],\"stechenSieger\":\"B\",");
        assertEquals("B", wert(f, "MANNSCHAFT", ".runden[0].matches[1].sieger"));
        assertEquals(List.of(9, 10, 9), wert(f, "MANNSCHAFT", ".runden[0].matches[1].stechenB"));
        // Finale A gegen B, um Platz 3 D gegen C
        f = passen(match(f, "MANNSCHAFT", 2, 1), "50,50,50", "55,55,55", "");
        f = passen(match(f, "MANNSCHAFT", 0, 1), "55,55,55", "50,50,50", "");
        assertEquals(true, wert(f, "MANNSCHAFT", ".fertig"));

        // Ergebnisliste: Plätze aus dem Finale, E bleibt Fünfter
        String e = t.json(t.basis + "/ergebnisse");
        assertEquals(List.of("B", "A", "D", "C", "E"),
                JsonPath.read(e, "$.mannschaften[?(@.titel == 'Recurve Herren')].zeilen[*].name"));
        assertEquals(List.of(1, 2, 3, 4, 5),
                JsonPath.read(e, "$.mannschaften[?(@.titel == 'Recurve Herren')].zeilen[*].platz"));
    }

    /** 04 Nr. 89: Das Finale entsteht aus den Teams, die das Büro auf Antrag angelegt hat. */
    @Test
    void mixedFinaleAusTeamsAufAntrag() throws Exception {
        for (char v : "ABCD".toCharArray()) vonHand(v + "w", v + "1").andExpect(status().isCreated());
        alleErgebnisse();
        String u = mvc.perform(get(t.basis + "/gleichstaende")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mixedGebildet").value(4))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals("Recurve Mixed", JsonPath.<List<String>>read(u, "$.klassen[?(@.wettbewerb == 'MIXED')].name").get(0));
        assertEquals(4, (Integer) JsonPath.<List<Integer>>read(u, "$.klassen[?(@.wettbewerb == 'MIXED')].finalgroesse").get(0));
        // Mixed-Teams tauchen nicht unter den gemeldeten Mannschaften auf
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.mannschaften.length()").value(5));

        String f = mvc.perform(post(t.basis + "/finale/1/erstellen?wettbewerb=MIXED"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(4, (Integer) wert(f, "MIXED", ".pfeileProPasse"));
        assertEquals("SV A Recurve Mixed", wert(f, "MIXED", ".runden[0].matches[0].a.name"));
        assertEquals(java.util.Set.of("Aw X", "A1 X"),
                new java.util.HashSet<>((List<?>) wert(f, "MIXED", ".runden[0].matches[0].a.mitglieder")));
        // Das Einzel ist davon nicht berührt: hier ist kein Einzelfinale gewählt
        assertEquals(0, JsonPath.<List<Object>>read(f, "$[?(@.wettbewerb == 'EINZEL')]").size());

        // 13 B11: Am Tablet heißt das Finale wie überall sonst
        long match = match(f, "MIXED", 1, 1);
        String pfad = t.basis + "/eingabe/finale/" + match;
        String tablet = t.json(pfad);
        assertEquals("Recurve Mixed", JsonPath.read(tablet, "$.klasse"));

        // 13 B1: Kürzel je Pfeil, freiwillig, auch im Stechen und nur Schützen aus dem Team
        assertEquals(java.util.Set.of("AX1", "AX2"), new java.util.HashSet<>(JsonPath.<List<String>>read(tablet, "$.teamA[*].kuerzel")));
        long erster = ((Number) JsonPath.read(tablet, "$.teamA[0].id")).longValue();
        long fremd = ((Number) JsonPath.read(tablet, "$.teamB[0].id")).longValue();
        String koerper = "{\"saetzeA\":[[\"10\",\"9\",\"9\",\"9\"]],\"saetzeB\":[[\"8\",\"8\",\"8\",\"8\"]],\"stechenA\":[],\"stechenB\":[],"
                + "\"mitgliederA\":[[%d,null,null,%d]],\"version\":" + JsonPath.read(tablet, "$.version") + "}";
        mvc.perform(put(pfad).contentType(MediaType.APPLICATION_JSON).content(koerper.formatted(erster, fremd)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Dieser Schütze gehört nicht zu diesem Team."));
        mvc.perform(put(pfad).contentType(MediaType.APPLICATION_JSON).content(koerper.formatted(erster, erster)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mitgliederA[0][0]").value(erster))
                .andExpect(jsonPath("$.mitgliederA[0][1]").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.mitgliederA[0][3]").value(erster))
                .andExpect(jsonPath("$.mitgliederB[0][0]").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.stechenMitgliederA.length()").value(0));
        assertEquals("Recurve Mixed, Runde 1 Match 1", JsonPath.<List<String>>read(t.json(t.basis + "/aenderungen"),
                "$.eintraege[?(@.feld == 'Pfeile Tablet')].betrifft").getFirst());
    }

    private org.springframework.test.web.servlet.ResultActions vonHand(String... wer) throws Exception {
        String ids = java.util.Arrays.stream(wer).map(w -> String.valueOf(t.ids.get(w))).collect(java.util.stream.Collectors.joining(","));
        return mvc.perform(post(t.basis + "/mannschaften/mixed").contentType(MediaType.APPLICATION_JSON).content("{\"teilnehmer\":[" + ids + "]}"));
    }

    /** 07 H1, 04 Nr. 89: Von Hand anlegen und auflösen, niemand schießt in zwei Teams, verschiedene Vereine sind erlaubt. */
    @Test
    void mixedVonHandAnlegenUndAufloesen() throws Exception {
        vonHand("Aw", "A3").andExpect(status().isCreated()).andExpect(jsonPath("$.automatisch").value(false))
                .andExpect(jsonPath("$.name").value("SV A Recurve Mixed"));
        vonHand("Aw", "Bw").andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("aus einer Frau und einem Mann")));
        vonHand("Aw", "A2").andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("schießt schon im Mixed-Team SV A")));
        vonHand("Bw", "A2").andExpect(status().isCreated()).andExpect(jsonPath("$.verein").value("SV B / SV A"));

        alleErgebnisse();
        mvc.perform(get(t.basis + "/gleichstaende")).andExpect(status().isOk()).andExpect(jsonPath("$.mixedGebildet").value(2));
        String l = t.json(t.basis + "/teilnehmer");
        assertEquals(List.of(false), JsonPath.read(l, "$.mixed.teams[?(@.name=='SV A Recurve Mixed')].automatisch"));
        assertEquals(List.of(List.of("A3 X", "Aw X")), JsonPath.read(l, "$.mixed.teams[?(@.name=='SV A Recurve Mixed')].namen"));

        // Wer in einem Team steht, kommt erst nach dem Auflösen in ein anderes
        vonHand("Bw", "B3").andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("Bw X schießt schon im Mixed-Team")));

        // Auflösen geht, bis das Finale begonnen hat. Die Liste hängt schon aus, also mit Begründung (04 Nr. 34)
        int id = JsonPath.<List<Integer>>read(l, "$.mixed.teams[?(@.name=='SV A Recurve Mixed')].id").get(0);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(t.basis + "/mannschaften/" + id))
                .andExpect(status().is(428));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(t.basis + "/mannschaften/" + id)
                        .header("X-Apollon-Grund", "Falsch%20gemeldet"))
                .andExpect(status().isNoContent());
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.mixed.teams.length()").value(1));
    }

    /**
     * Freie Regel mit Zweiermannschaft (06_Umsetzung_Review Aufgabe 8, SpO 6.5.3.3): E hat nur 2 Schützen. Sie ist
     * in der Ergebnisliste gewertet, nimmt aber nicht am Finale teil und sticht auch nicht mit D.
     */
    private TestTurnier freiMitZweier(String vereine) throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n");
        for (char v : vereine.toCharArray()) {
            for (int i = 1; i <= (v == 'E' ? 2 : 3); i++) csv.append(v).append(i).append(";X;SV ").append(v).append(";R;m;01.01.1990\n");
        }
        TestTurnier f = TestTurnier.mit(mvc, """
                {"name":"Frei","typ":"FREILUFT","datum":"2027-06-05","distanzen":2,"finale":true,"mannschaften":true,
                 "mannschaftsregel":"APOLLON",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":0}]}
                """, csv.toString());
        // A 300, B 290, C 280, D 100 je Durchgang (3 x 200 = 600), E 150 je Durchgang (2 x 300 = 600)
        java.util.Map<Character, Integer> ringe = java.util.Map.of('A', 300, 'B', 290, 'C', 280, 'D', 100, 'E', 150);
        for (char v : vereine.toCharArray()) {
            int n = v == 'E' ? 2 : 3;
            StringBuilder ids = new StringBuilder();
            for (int i = 1; i <= n; i++) {
                ids.append(i > 1 ? "," : "").append(f.ids.get(v + "" + i));
                for (int d = 1; d <= 2; d++) f.ergebnis(v + "" + i, d, ringe.get(v), v == 'D' || v == 'E' ? 4 : 10, v == 'D' || v == 'E' ? 2 : 4);
            }
            mvc.perform(post(f.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"" + v + "\",\"teilnehmer\":[" + ids + "]}")).andExpect(status().isCreated());
        }
        f.amtlich();
        return f;
    }

    @Test
    void zweiermannschaftInDerListeAberNichtImFinale() throws Exception {
        TestTurnier f = freiMitZweier("ABCDE");
        String u = t.json(f.basis + "/gleichstaende");
        String mannschaft = "$.klassen[?(@.wettbewerb == 'MANNSCHAFT')]";
        assertEquals(4, (Integer) JsonPath.<List<Integer>>read(u, mannschaft + ".finalgroesse").get(0));
        assertEquals(4, (Integer) JsonPath.<List<Integer>>read(u, mannschaft + ".schuetzen").get(0));
        // D und E haben beide 600 Ringe, E ist aber nicht finalfähig: kein Stechen
        assertEquals(0, JsonPath.<List<Object>>read(u, mannschaft + ".faelle[*]").size());
        assertEquals(true, JsonPath.<List<String>>read(u, mannschaft + ".ohneFinale").get(0)
                .contains("1 Mannschaft hat keine 3 gewerteten Schützen und nimmt nicht am Finale teil."));

        String fin = mvc.perform(post(f.basis + "/finale/1/erstellen?wettbewerb=MANNSCHAFT"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(List.of("A", "C"), JsonPath.read(fin, "$[?(@.wettbewerb == 'MANNSCHAFT')].runden[0].matches[*].a.name"));
        assertEquals(List.of("D", "B"), JsonPath.read(fin, "$[?(@.wettbewerb == 'MANNSCHAFT')].runden[0].matches[*].b.name"));

        String e = t.json(f.basis + "/ergebnisse");
        assertEquals(true, JsonPath.<List<String>>read(e, "$.mannschaften[?(@.titel == 'Recurve Herren')].zeilen[*].name").contains("E"));
    }

    @Test
    void dreiVolleUndEinZweierErgebenKeinFinale() throws Exception {
        TestTurnier f = freiMitZweier("ABCE");
        String u = t.json(f.basis + "/gleichstaende");
        assertEquals(0, (Integer) JsonPath.<List<Integer>>read(u, "$.klassen[?(@.wettbewerb == 'MANNSCHAFT')].finalgroesse").get(0));
        assertEquals(3, (Integer) JsonPath.<List<Integer>>read(u, "$.klassen[?(@.wettbewerb == 'MANNSCHAFT')].schuetzen").get(0));
    }

    /** SpO: Teil 6.4 (Halle) kennt kein Mannschaftsfinale. */
    @Test
    void inDerHalleKeinMannschaftsfinale() throws Exception {
        TestTurnier h = TestTurnier.mit(mvc, """
                {"name":"Halle","typ":"HALLE","datum":"2027-01-16","distanzen":1,"finale":true,"mannschaften":true}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anna;A;BSC;R;w;01.01.1990
                """);
        mvc.perform(get(h.basis + "/gleichstaende")).andExpect(jsonPath("$.mixedMoeglich").value(false));
        mvc.perform(post(h.basis + "/mannschaften/mixed").contentType(MediaType.APPLICATION_JSON).content("{\"teilnehmer\":[" + h.ids.get("Anna") + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("nur im Freien")));
    }
}
