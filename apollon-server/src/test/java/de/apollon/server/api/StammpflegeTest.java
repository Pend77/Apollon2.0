package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Schützen und Vereine pflegen (14 M4). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:stammpflege;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/stammpflege"})
@AutoConfigureMockMvc
class StammpflegeTest {

    private static final String P = "/api/stammpflege";
    private static final String KOPF = "Name;Vorname;Verein;Geschlecht;Geburtsdatum;Bogen;Passnummer\n";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void leer() {
        for (String t : List.of("aenderung", "aushang", "ergebnis_protokoll", "ergebnis", "mannschaft_mitglied", "mannschaft", "teilnehmer",
                "klasse", "durchgang", "turnier", "hoehermeldung", "stamm_aenderung", "rekord", "schuetze", "verein")) {
            jdbc.update("DELETE FROM " + t);
        }
    }

    private static String turnier(String name, String datum) {
        return """
                {"name":"%s","typ":"HALLE","datum":"%s","durchgaenge":1,"distanzen":1,"mannschaften":true,"mannschaftsregel":"APOLLON",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                            {"bogenart":"COMPOUND","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """.formatted(name, datum);
    }

    private String json(String pfad) throws Exception {
        return mvc.perform(get(pfad)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions put_(String pfad, String inhalt) throws Exception {
        return mvc.perform(put(P + pfad).contentType(MediaType.APPLICATION_JSON).content(inhalt));
    }

    private ResultActions post_(String pfad, String inhalt) throws Exception {
        return mvc.perform(post(P + pfad).contentType(MediaType.APPLICATION_JSON).content(inhalt));
    }

    private void abschliessen(TestTurnier t) throws Exception {
        mvc.perform(post(t.basis + "/abschliessen").contentType(MediaType.APPLICATION_JSON).content("{\"abgeschlossen\":true}"))
                .andExpect(status().is2xxSuccessful());
    }

    private long schuetze(String vorname, String nachname) {
        return jdbc.queryForObject("SELECT MIN(id) FROM schuetze WHERE vorname = ? AND nachname = ?", Long.class, vorname, nachname);
    }

    private long verein(String name) {
        return jdbc.queryForObject("SELECT id FROM verein WHERE name = ?", Long.class, name);
    }

    /** Abgeschlossenes Turnier vom Vorjahr mit Anton (270) und Bernd (260), beide BSC Hamm. */
    private TestTurnier altes() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, turnier("Altes Turnier", "2026-01-10"),
                KOPF + "Adler;Anton;BSC Hamm;M;01.02.1990;Recurve;123\nBach;Bernd;BSC Hamm;M;01.02.1985;Recurve;\n");
        t.ergebnis("Anton", 1, 260, 10, 10);
        t.ergebnis("Bernd", 1, 250, 10, 10);
        return t;
    }

    @Test
    void vereinUmbenennenAendertAbgeschlossenesTurnierNicht() throws Exception {
        TestTurnier alt = altes();
        abschliessen(alt);
        TestTurnier neu = TestTurnier.mit(mvc, turnier("Neues Turnier", "2099-01-10"), KOPF + "Adler;Anton;BSC Hamm;M;01.02.1990;Recurve;123\n");
        put_("/vereine/" + verein("BSC Hamm"), "{\"name\":\"BSC Hamm 1950\",\"vereinsnummer\":\"4711\",\"landesverband\":\"WF\"}")
                .andExpect(status().isNoContent());
        assertEquals("BSC Hamm", JsonPath.read(json(alt.basis + "/ergebnisse"), "$.klassen[0].zeilen[0].verein"));
        assertEquals("BSC Hamm 1950", JsonPath.read(json(neu.basis + "/teilnehmer"), "$.teilnehmer[0].verein"));

        // Export enthält Vereinsnummer und Landesverband
        String csv = mvc.perform(get(alt.basis + "/ergebnisse.csv")).andReturn().getResponse().getContentAsString(StandardCharsets.ISO_8859_1);
        assertTrue(csv.contains("4711") && csv.contains("WF"), csv);

        put_("/vereine/" + verein("BSC Hamm 1950"), "{\"name\":\"X\",\"landesverband\":\"XX\"}").andExpect(status().isBadRequest());
        List<String> felder = jdbc.queryForList("SELECT feld FROM stamm_aenderung WHERE art = 'VEREIN' ORDER BY id", String.class);
        assertEquals(List.of("Name", "Vereinsnummer", "Landesverband"), felder);
    }

    @Test
    void schuetzeAendernLaesstAbgeschlosseneStehen() throws Exception {
        TestTurnier alt = altes();
        abschliessen(alt);
        put_("/schuetzen/" + schuetze("Anton", "Adler"), "{\"vorname\":\"Anton\",\"nachname\":\"Neumann\",\"geschlecht\":\"MAENNLICH\"}")
                .andExpect(status().isOk());
        assertEquals("Adler", JsonPath.read(json(alt.basis + "/ergebnisse"), "$.klassen[0].zeilen[0].nachname"));
        assertFalse((Boolean) jdbc.queryForObject("SELECT geaendert_nach_abschluss IS NOT NULL FROM turnier", Boolean.class));
    }

    @Test
    void offenesTurnierMitErgebnissenProtokolliertDenNamen() throws Exception {
        TestTurnier t = altes();
        put_("/schuetzen/" + schuetze("Anton", "Adler"), "{\"vorname\":\"Anton\",\"nachname\":\"Neumann\",\"geschlecht\":\"MAENNLICH\"}")
                .andExpect(status().isOk());
        List<String> neu = JsonPath.read(json(t.basis + "/aenderungen"), "$.eintraege[?(@.feld == 'Name')].neu");
        assertEquals(List.of("Anton Neumann"), neu);
    }

    @Test
    void zusammenfuehrenMitDreiTeilnahmen() throws Exception {
        String zeile = "Adler;Anton;BSC Hamm;M;01.02.1990;Recurve;\n";
        TestTurnier a = TestTurnier.mit(mvc, turnier("A", "2026-01-10"), KOPF + zeile);
        TestTurnier.mit(mvc, turnier("B", "2026-02-10"), KOPF + zeile);
        // Ohne Geburtsdatum legt der Import eine zweite Person an
        TestTurnier.mit(mvc, turnier("C", "2026-03-10"), KOPF + "Adler;Anton;SV Unna;M;;Recurve;999\n");
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM schuetze", Integer.class));

        String v = json(P + "/schuetzen/vorschlaege");
        assertEquals(1, (int) JsonPath.read(v, "$.length()"));
        int bleibt = JsonPath.read(v, "$[0].a.id");
        int weg = JsonPath.read(v, "$[0].b.id");
        assertEquals(schuetze("Anton", "Adler"), bleibt);
        String vor = json(P + "/schuetzen/zusammenfuehren?bleibt=" + bleibt + "&weg=" + weg);
        assertEquals(List.of("C, 10.03.2026, Recurve Herren"), JsonPath.read(vor, "$.teilnahmen"));
        assertEquals(1, (int) JsonPath.read(vor, "$.hinweise.length()"));

        post_("/schuetzen/zusammenfuehren", "{\"bleibt\":" + bleibt + ",\"weg\":" + weg + "}").andExpect(status().isOk());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM schuetze", Integer.class));
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM teilnehmer WHERE schuetze_id = ?", Integer.class, bleibt));
        assertEquals("999", jdbc.queryForObject("SELECT passnummer FROM schuetze", String.class));
        assertEquals("BSC Hamm", JsonPath.read(json(a.basis + "/teilnehmer"), "$.teilnehmer[0].verein"));
    }

    @Test
    void zusammenfuehrenAbgelehntBeiGleicherKlasse() throws Exception {
        TestTurnier.mit(mvc, turnier("A", "2026-01-10"), KOPF + "Adler;Anton;;M;01.02.1990;Recurve;\nAdler;Anton;;M;;Recurve;\n");
        List<Long> ids = jdbc.queryForList("SELECT id FROM schuetze ORDER BY id", Long.class);
        assertEquals(2, ids.size());
        post_("/schuetzen/zusammenfuehren", "{\"bleibt\":" + ids.get(0) + ",\"weg\":" + ids.get(1) + "}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("A (Recurve Herren)")));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM schuetze", Integer.class));
    }

    @Test
    void vereineZusammenfuehrenUndLoeschen() throws Exception {
        TestTurnier alt = altes();
        abschliessen(alt);
        TestTurnier.mit(mvc, turnier("Neu", "2026-05-10"), KOPF + "Cramer;Carl;BSC Hamm e.V.;M;01.02.1991;Recurve;\n");
        String l = json(P + "/vereine");
        assertEquals(20, (int) JsonPath.read(l, "$.landesverbaende.length()"));
        assertEquals("BSC Hamm", JsonPath.read(l, "$.vorschlaege[0].a.name"));
        long bleibt = verein("BSC Hamm e.V.");
        long weg = verein("BSC Hamm");
        mvc.perform(delete(P + "/vereine/" + weg)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("2 Schützen")));
        assertEquals(2, (int) JsonPath.read(json(P + "/vereine/zusammenfuehren?bleibt=" + bleibt + "&weg=" + weg), "$.schuetzen"));
        post_("/vereine/zusammenfuehren", "{\"bleibt\":" + bleibt + ",\"weg\":" + weg + "}").andExpect(status().isOk());
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM schuetze WHERE verein_id = ?", Integer.class, bleibt));
        assertEquals("BSC Hamm", JsonPath.read(json(alt.basis + "/ergebnisse"), "$.klassen[0].zeilen[0].verein"));

        jdbc.update("UPDATE schuetze SET verein_id = NULL");
        mvc.perform(delete(P + "/vereine/" + bleibt)).andExpect(status().isNoContent());
        assertEquals("BSC Hamm", JsonPath.read(json(alt.basis + "/ergebnisse"), "$.klassen[0].zeilen[0].verein"));
    }

    /** 04 Nr. 67: ganz löschbar, in alten Turnieren steht „Gelöschter Schütze“, nirgends mehr der Name. */
    @Test
    void loeschenEntferntDenNamenUeberall() throws Exception {
        TestTurnier alt = altes();
        alt.ergebnis("Anton", 1, 259, 10, 10);
        abschliessen(alt);
        long id = schuetze("Anton", "Adler");
        put_("/schuetzen/" + id, "{\"vorname\":\"Anton\",\"nachname\":\"Neumann\",\"geschlecht\":\"MAENNLICH\",\"passnummer\":\"123\",\"geburtsdatum\":\"1990-02-01\"}")
                .andExpect(status().isOk());
        jdbc.update("INSERT INTO rekord (ringe, inhaber, inhaber_verein, ebene) VALUES (280, 'Anton Adler', 'BSC Hamm', 'VEREIN')");
        // Auch ein längst gelöschter Rekord nennt den Inhaber noch im Protokoll (14 M23)
        jdbc.update("INSERT INTO stamm_aenderung (zeitpunkt, art, objekt_id, betrifft, feld, alt) "
                + "VALUES (CURRENT_TIMESTAMP, 'REKORD', 999, 'Vereinsrekord', 'Rekord gelöscht', '270 Ringe, Anton Adler')");

        String auskunft = json(P + "/schuetzen/" + id + "/auskunft.txt");
        for (String s : List.of("Anton Neumann", "01.02.1990", "123", "Altes Turnier", "259 Ringe", "280 Ringe", "Anton Adler zu Anton Neumann")) {
            assertTrue(auskunft.contains(s), s + "\n" + auskunft);
        }
        String vor = json(P + "/schuetzen/" + id + "/loeschen");
        assertEquals(1, (int) JsonPath.read(vor, "$.teilnahmen.length()"));
        assertEquals(1, (int) JsonPath.read(vor, "$.rekorde.length()"));

        mvc.perform(delete(P + "/schuetzen/" + id + "?rekorde=true")).andExpect(status().isNoContent());

        String e = json(alt.basis + "/ergebnisse");
        assertEquals("Gelöschter", JsonPath.read(e, "$.klassen[0].zeilen[0].vorname"));
        assertEquals("Schütze", JsonPath.read(e, "$.klassen[0].zeilen[0].nachname"));
        assertEquals(259, (int) JsonPath.read(e, "$.klassen[0].zeilen[0].ringe"));
        assertEquals("BSC Hamm", JsonPath.read(e, "$.klassen[0].zeilen[0].verein"));
        String p = json(alt.basis + "/aenderungen");
        assertEquals(true, JsonPath.read(p, "$.pruefung.unveraendert"));
        assertTrue(p.contains("Gelöschter Schütze") && p.contains("Datenschutz"), p);
        assertFalse((Boolean) jdbc.queryForObject("SELECT geaendert_nach_abschluss IS NOT NULL FROM turnier", Boolean.class));

        // In keiner Spalte keiner Tabelle steht noch der Name, die Passnummer oder das Geburtsdatum
        for (var s : jdbc.queryForList("SELECT table_name, column_name FROM information_schema.columns WHERE table_schema = 'PUBLIC' "
                + "AND data_type IN ('CHARACTER VARYING', 'CHARACTER', 'CHARACTER LARGE OBJECT', 'DATE')")) {
            String tab = (String) s.get("TABLE_NAME");
            if (tab.equalsIgnoreCase("flyway_schema_history")) continue;
            String sp = "\"" + s.get("COLUMN_NAME") + "\"";
            int n = jdbc.queryForObject("SELECT COUNT(*) FROM \"" + tab + "\" WHERE CAST(" + sp + " AS VARCHAR) LIKE '%Anton%' OR CAST(" + sp
                    + " AS VARCHAR) LIKE '%Adler%' OR CAST(" + sp + " AS VARCHAR) LIKE '%Neumann%' OR CAST(" + sp + " AS VARCHAR) IN ('123', '1990-02-01')", Integer.class);
            assertEquals(0, n, tab + "." + sp);
        }
        // Auch über Station 2 kommt nichts Persönliches zurück
        mvc.perform(put(alt.basis + "/teilnehmer/" + alt.ids.get("Anton")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"vorname\":\"Anton\",\"nachname\":\"Adler\",\"verein\":\"SV Unna\"}")
                .header("X-Apollon-Grund", "Test").header("X-Apollon-Bestaetigt", "true")).andExpect(status().isOk());
        assertEquals("Gelöschter Schütze, BSC Hamm", jdbc.queryForObject("SELECT fest_vorname || ' ' || fest_nachname || ', ' || fest_verein "
                + "FROM teilnehmer WHERE id = ?", String.class, alt.ids.get("Anton")));
        // Weder Suche noch Pflege bieten ihn an
        assertEquals(0, (int) JsonPath.read(json("/api/stamm/schuetzen?suche=Schütze"), "$.length()"));
        assertEquals(1, (int) JsonPath.read(json(P + "/schuetzen?ausgeblendete=true"), "$.gesamt"));
    }

    @Test
    void geplantesTurnierHaeltDasLoeschenAuf() throws Exception {
        TestTurnier.mit(mvc, turnier("Bald", "2099-01-10"), KOPF + "Adler;Anton;BSC Hamm;M;01.02.1990;Recurve;\n");
        mvc.perform(delete(P + "/schuetzen/" + schuetze("Anton", "Adler"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Bald")));
    }

    /** Eine Veränderung von außen vor dem Löschen bleibt danach sichtbar. */
    @Test
    void loeschenVerdecktKeineManipulation() throws Exception {
        TestTurnier alt = altes();
        alt.ergebnis("Anton", 1, 259, 10, 10);
        abschliessen(alt);
        jdbc.update("UPDATE aenderung SET neu = 'gefälscht' WHERE id = (SELECT MIN(id) FROM aenderung WHERE alt IS NOT NULL)");
        assertEquals(false, JsonPath.read(json(alt.basis + "/aenderungen"), "$.pruefung.unveraendert"));
        mvc.perform(delete(P + "/schuetzen/" + schuetze("Anton", "Adler"))).andExpect(status().isNoContent());
        assertEquals(false, JsonPath.read(json(alt.basis + "/aenderungen"), "$.pruefung.unveraendert"));
    }

    @Test
    void ausblendenUndFiltern() throws Exception {
        altes();
        long id = schuetze("Bernd", "Bach");
        mvc.perform(put(P + "/schuetzen/" + id + "/ausgeblendet?wert=true")).andExpect(status().isNoContent());
        assertEquals(1, (int) JsonPath.read(json(P + "/schuetzen"), "$.gesamt"));
        assertEquals(0, (int) JsonPath.read(json("/api/stamm/schuetzen?suche=Bach"), "$.length()"));
        assertEquals(1, (int) JsonPath.read(json(P + "/schuetzen?ausgeblendete=true&suche=bach hamm"), "$.gesamt"));
        jdbc.update("UPDATE schuetze SET zuletzt_am = DATE '2010-01-01' WHERE id = ?", id);
        assertEquals(1, (int) JsonPath.read(json(P + "/schuetzen?ausgeblendete=true&seitJahren=5"), "$.gesamt"));
        // Ein neuer Start hebt das Ausblenden auf
        TestTurnier.mit(mvc, turnier("Neu", "2099-01-10"), KOPF + "Bach;Bernd;BSC Hamm;M;01.02.1985;Recurve;\n");
        assertEquals(2, (int) JsonPath.read(json(P + "/schuetzen"), "$.gesamt"));
    }

    @Test
    void nichtAusDemWlan() throws Exception {
        mvc.perform(get(P + "/schuetzen").with(r -> {
            r.setRemoteAddr("192.0.2.44");
            return r;
        })).andExpect(status().isForbidden());
    }
}
