package de.apollon.server.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** 14 M21: Liga über die echte API, Regeln in docs/19_Liga.md. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:liga;DB_CLOSE_DELAY=-1", "apollon.datenverzeichnis=target/testdaten/liga"})
@AutoConfigureMockMvc
class LigaControllerTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String A_GEWINNT = "[{\"ringeA\":55,\"ringeB\":50},{\"ringeA\":55,\"ringeB\":50},{\"ringeA\":55,\"ringeB\":50}]";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    private String grund;

    @BeforeEach
    void leer() {
        for (String t : List.of("liga_aufstellung", "liga", "stamm_aenderung", "schuetze", "verein")) jdbc.update("DELETE FROM " + t);
        grund = null;
    }

    private JsonNode ruf(int status, MockHttpServletRequestBuilder r, String body) throws Exception {
        if (body != null) r.contentType(MediaType.APPLICATION_JSON).content(body);
        if (grund != null) r.header("X-Apollon-Grund", java.net.URLEncoder.encode(grund, StandardCharsets.UTF_8)).header("X-Apollon-Bestaetigt", "true");
        var antwort = mvc.perform(r).andReturn().getResponse();
        String s = antwort.getContentAsString(StandardCharsets.UTF_8);
        assertEquals(status, antwort.getStatus(), s);
        return s.isEmpty() ? null : JSON.readTree(s);
    }

    private JsonNode lies(String pfad) throws Exception {
        return ruf(200, get(pfad), null);
    }

    private JsonNode sende(String pfad, String body) throws Exception {
        return ruf(200, MockMvcRequestBuilders.post(pfad), body);
    }

    private JsonNode setze(String pfad, String body) throws Exception {
        return ruf(200, MockMvcRequestBuilders.put(pfad), body);
    }

    private static String angaben(int mannschaften, int tage) {
        return "{\"name\":\"Rheinlandliga Recurve 2026/27\",\"saison\":2026,\"stufe\":\"Rheinlandliga\",\"bogenklasse\":\"RECURVE\",\"mannschaften\":["
                + String.join(",", IntStream.rangeClosed(1, mannschaften).mapToObj(i -> "{\"name\":\"Team " + i + "\",\"setzplatz\":" + i + "}").toList())
                + "],\"tage\":[" + String.join(",", IntStream.rangeClosed(1, tage).mapToObj(i -> "{\"datum\":\"2026-11-1" + i + "\",\"ort\":\"Halle " + i + "\"}").toList()) + "]}";
    }

    private String anlegen(int mannschaften, int tage) throws Exception {
        String a = angaben(mannschaften, tage);
        return "/api/liga/" + ruf(201, MockMvcRequestBuilders.post("/api/liga"), a).get("id").asLong();
    }

    private void match(String liga, JsonNode b, String saetze) throws Exception {
        setze(liga + "/match/" + b.get("id").asLong(), "{\"wertung\":\"GESCHOSSEN\",\"saetze\":" + saetze + ",\"amtlich\":true,\"version\":" + b.get("version").asLong() + "}");
    }

    /** Die Mannschaft mit dem kleineren Setzplatz gewinnt, umgekehrt die mit dem größeren. */
    private void spieleTag(String liga, int tag, boolean umgekehrt) throws Exception {
        for (JsonNode b : lies(liga + "/tage/" + tag).get("begegnungen")) {
            if (!b.get("status").asText().equals("OFFEN")) continue;
            boolean a = b.at("/a/setzplatz").asInt() < b.at("/b/setzplatz").asInt() != umgekehrt;
            match(liga, b, a ? A_GEWINNT : A_GEWINNT.replace("55", "x").replace("50", "55").replace("x", "50"));
        }
    }

    private static List<String> namen(JsonNode liste) {
        return StreamSupport.stream(liste.spliterator(), false).map(z -> z.get("name").asText()).toList();
    }

    @Test
    void zweiWettkampftageMitNeuerSetzliste() throws Exception {
        String liga = anlegen(8, 2);
        ruf(400, MockMvcRequestBuilders.post(liga + "/tage/2/spielplan"), null);
        JsonNode plan = sende(liga + "/tage/1/spielplan", null);
        assertEquals(28, plan.get("begegnungen").size());
        assertEquals("Team 5", plan.at("/begegnungen/0/a/name").asText());
        assertEquals("Team 4", plan.at("/begegnungen/0/b/name").asText());
        assertEquals(1, plan.get("aktuellesMatch").asInt());

        spieleTag(liga, 1, true);
        JsonNode u = lies(liga);
        assertTrue(u.at("/tage/0/fertig").asBoolean());
        assertEquals(List.of("Team 8", "Team 7", "Team 6", "Team 5", "Team 4", "Team 3", "Team 2", "Team 1"), namen(u.get("tabelle")));
        assertEquals(14, u.at("/tabelle/0/matchpunkte").asInt());
        assertEquals(42, u.at("/tabelle/0/differenz").asInt());

        // Der zweite Tag setzt nach der Tabelle des ersten
        JsonNode zwei = sende(liga + "/tage/2/spielplan", null);
        assertEquals("Team 8", zwei.at("/setzliste/0/name").asText());
        assertEquals("Team 4", zwei.at("/begegnungen/0/a/name").asText());
        spieleTag(liga, 2, false);
        JsonNode ende = lies(liga);
        assertEquals(28, ende.at("/tabelle/0/matchpunkte").asInt());

        ruf(400, MockMvcRequestBuilders.post(liga + "/tage/1/spielplan"), null);
        assertEquals("REGULAER", sende(liga + "/abschliessen", null).at("/liga/abschluss").asText());
        JsonNode neu = lies(liga + "/neue-saison");
        assertEquals("Rheinlandliga Recurve 2027/28", neu.get("name").asText());
        assertEquals("Team 8", neu.at("/mannschaften/0/name").asText());
        assertEquals(1, neu.at("/mannschaften/0/setzplatz").asInt());

        // Wieder öffnen nur mit Begründung
        ruf(428, MockMvcRequestBuilders.post(liga + "/oeffnen"), null);
        grund = "Zettel nachgereicht";
        assertTrue(sende(liga + "/oeffnen", null).at("/liga/abschluss").isNull());
        assertEquals("Zettel nachgereicht", lies(liga + "/protokoll").at("/0/grund").asText());

        for (String d : List.of("SPIELPLAN?tag=1", "MATCHZETTEL?tag=2", "WETTKAMPFTAG?tag=2", "TABELLE")) {
            byte[] b = mvc.perform(get(liga + "/pdf/" + d)).andReturn().getResponse().getContentAsByteArray();
            PdfReader r = new PdfReader(b);
            String text = new PdfTextExtractor(r).getTextFromPage(1);
            assertTrue(text.contains(d.startsWith("MATCHZETTEL") ? "Team 4" : "Team 8"), d + ": " + text);
            if (d.startsWith("MATCHZETTEL")) assertEquals(28, r.getNumberOfPages());
        }
        String html = mvc.perform(get(liga + "/tabelle.html")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(html.contains("Team 8") && html.contains("2. Wettkampftag"));
    }

    @Test
    void tabletIstVorlaeufigUndDerZettelFuehrt() throws Exception {
        String liga = anlegen(8, 1);
        long id = sende(liga + "/tage/1/spielplan", null).at("/begegnungen/0/id").asLong();
        String tablet = liga + "/eingabe/" + id;
        JsonNode m = tabletSetze(200, tablet, "[{\"ringeA\":55,\"ringeB\":50}]", 0);
        assertEquals("LAEUFT", m.at("/begegnung/status").asText());
        // Pfeile rechnet der Server, der Abzug des Kampfrichters dreht den Satz
        m = tabletSetze(200, tablet, "[{\"ringeA\":55,\"ringeB\":50},{\"ringeA\":0,\"ringeB\":50,\"abzugA\":10,"
                + "\"pfeileA\":[\"X\",\"10\",\"9\",\"9\",\"9\",\"9\"]}]", 1);
        assertEquals(56, m.at("/begegnung/saetze/1/ringeA").asInt());
        assertEquals("2 : 2", m.at("/begegnung/standJeSatz/1").asText());
        // Ein zweites Tablet mit altem Stand überschreibt nichts
        tabletSetze(409, tablet, "[]", 1);
        m = tabletSetze(200, tablet, A_GEWINNT, 2);
        assertEquals("VORLAEUFIG", m.at("/begegnung/status").asText());
        assertTrue(lies(liga).get("vorlaeufig").asBoolean());

        // Der Zettel sagt etwas anderes und gilt, die Abweichung steht im Protokoll
        match(liga, m.get("begegnung"), "[{\"ringeA\":55,\"ringeB\":55},{\"ringeA\":55,\"ringeB\":50},{\"ringeA\":55,\"ringeB\":50},{\"ringeA\":55,\"ringeB\":50}]");
        JsonNode p = lies(liga + "/protokoll");
        assertTrue(p.at("/0/alt").asText().startsWith("6 : 0") && p.at("/0/neu").asText().startsWith("7 : 1"), p.toString());
        tabletSetze(400, tablet, "[]", 4);

        // Danach nur mit Begründung
        String neu = "{\"wertung\":\"B_VERLIERT\",\"grund\":\"NICHT_STARTBERECHTIGT\",\"amtlich\":true,\"version\":4}";
        ruf(428, MockMvcRequestBuilders.put(liga + "/match/" + id), neu);
        grund = "Lizenz fehlte";
        JsonNode x = setze(liga + "/match/" + id, neu);
        assertEquals(6, x.at("/begegnung/stand/satzpunkteA").asInt());
        assertEquals("Lizenz fehlte", lies(liga + "/protokoll").at("/0/grund").asText());
    }

    private JsonNode tabletSetze(int status, String pfad, String saetze, int version) throws Exception {
        return ruf(status, MockMvcRequestBuilders.put(pfad).with(r -> {
            r.setRemoteAddr("192.168.178.50");
            return r;
        }), "{\"saetze\":" + saetze + ",\"version\":" + version + "}");
    }

    @Test
    void tabletDarfNurAnzeigeUndEingabe() throws Exception {
        String liga = anlegen(8, 1);
        for (String pfad : List.of("", "/protokoll", "/pdf/TABELLE")) {
            assertEquals(403, mvc.perform(get(liga + pfad).with(r -> { r.setRemoteAddr("192.168.178.50"); return r; })).andReturn().getResponse().getStatus());
        }
        assertEquals(200, mvc.perform(get(liga + "/anzeige").with(r -> { r.setRemoteAddr("192.168.178.50"); return r; })).andReturn().getResponse().getStatus());
    }

    /** RSB 3.9: Wer aufhört, wird gestrichen. Sieben Mannschaften schießen weiter, eine ist je Match spielfrei. */
    @Test
    void gestrichenUndSpielfrei() throws Exception {
        String liga = anlegen(8, 3);
        sende(liga + "/tage/1/spielplan", null);
        spieleTag(liga, 1, false);
        long team1 = lies(liga).at("/tabelle/0/id").asLong();
        JsonNode u = sende(liga + "/mannschaften/" + team1 + "/streichen", "{\"grund\":\"ausgetreten\"}");
        assertEquals("Team 2", u.at("/tabelle/0/name").asText());
        assertEquals(6, u.at("/tabelle/0/matches").asInt());
        assertEquals("Team 1", u.at("/tabelle/7/name").asText());

        JsonNode zwei = sende(liga + "/tage/2/spielplan", null);
        assertEquals(7, zwei.get("setzliste").size());
        assertEquals(7, StreamSupport.stream(zwei.get("begegnungen").spliterator(), false).filter(b -> b.get("status").asText().equals("SPIELFREI")).count());
        spieleTag(liga, 2, false);
        assertTrue(lies(liga).at("/tage/1/fertig").asBoolean());

        // Abbruch nach zwei vollständigen Wettkampftagen: Die Tabelle gilt (RSB 3.16)
        ruf(400, MockMvcRequestBuilders.post(liga + "/abschliessen"), null);
        assertEquals("ABBRUCH", sende(liga + "/abschliessen?abbruch=true", null).at("/liga/abschluss").asText());
        ruf(200, MockMvcRequestBuilders.delete(liga), null);
        assertEquals(0, lies("/api/liga").size());
    }

    /** RSB 5.2.1 c: mehr als zweimal nicht angetreten. Apollon rät dazu, entscheiden muss die Ligaleitung. */
    @Test
    void dritterAusfallRaetZumAusschluss() throws Exception {
        String liga = anlegen(2, 3);
        for (int tag = 1; tag <= 3; tag++) {
            for (JsonNode b : sende(liga + "/tage/" + tag + "/spielplan", null).get("begegnungen")) {
                if (b.get("status").asText().equals("SPIELFREI")) continue;
                boolean a = b.at("/a/name").asText().equals("Team 1");
                ruf(400, MockMvcRequestBuilders.put(liga + "/match/" + b.get("id").asLong()), "{\"wertung\":\"A_VERLIERT\",\"amtlich\":true,\"version\":0}");
                setze(liga + "/match/" + b.get("id").asLong(), "{\"wertung\":\"" + (a ? "A" : "B") + "_VERLIERT\",\"grund\":\"NICHT_ANGETRETEN\",\"amtlich\":true,\"version\":0}");
            }
            JsonNode u = lies(liga);
            assertEquals(tag == 3 ? 1 : 0, u.get("hinweise").size(), u.get("hinweise").toString());
        }
        assertTrue(lies(liga).at("/hinweise/0").asText().contains("Team 1"));
    }

    /** DSB 2.3 d: Gleichstand nach dem letzten Tag, das Stechen entscheidet. */
    @Test
    void stechenAmLetztenTag() throws Exception {
        String liga = anlegen(2, 1);
        JsonNode b = StreamSupport.stream(sende(liga + "/tage/1/spielplan", null).get("begegnungen").spliterator(), false)
                .filter(x -> x.get("status").asText().equals("OFFEN")).findFirst().orElseThrow();
        match(liga, b, "[{\"ringeA\":50,\"ringeB\":50},{\"ringeA\":50,\"ringeB\":50},{\"ringeA\":50,\"ringeB\":50},{\"ringeA\":50,\"ringeB\":50},{\"ringeA\":50,\"ringeB\":50}]");
        JsonNode u = lies(liga);
        assertTrue(u.at("/tabelle/0/stechen").asBoolean());
        assertEquals(1, u.at("/tabelle/1/platz").asInt());
        long zweiter = u.at("/tabelle/1/id").asLong();
        u = sende(liga + "/stechen", "{\"reihenfolge\":[" + zweiter + "," + u.at("/tabelle/0/id").asLong() + "]}");
        assertEquals(zweiter, u.at("/tabelle/0/id").asLong());
        assertEquals(2, u.at("/tabelle/1/platz").asInt());
        assertFalse(u.at("/tabelle/0/stechen").asBoolean());
    }

    private long schuetze(String vorname, String nachname) {
        jdbc.update("INSERT INTO schuetze (vorname, nachname, geschlecht) VALUES (?,?,'MAENNLICH')", vorname, nachname);
        return jdbc.queryForObject("SELECT MAX(id) FROM schuetze", Long.class);
    }

    @Test
    void meldelisteUndAufstellung() throws Exception {
        String liga = anlegen(8, 1);
        long team5 = lies(liga).at("/mannschaften/4/id").asLong();
        List<Long> s = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            s.add(schuetze("Vor" + i, "Nach" + i));
            sende(liga + "/mannschaften/" + team5 + "/meldungen", "{\"schuetzeId\":" + s.get(i - 1) + ",\"auslaender\":" + (i <= 2) + ",\"gemeldetAm\":\"2026-06-30\"}");
        }
        ruf(400, MockMvcRequestBuilders.post(liga + "/mannschaften/" + team5 + "/meldungen"), "{\"schuetzeId\":" + s.get(0) + "}");
        JsonNode liste = lies(liga).at("/mannschaften/4/meldungen");
        assertEquals(4, liste.get(3).get("startnummer").asInt());
        long id = sende(liga + "/tage/1/spielplan", null).at("/begegnungen/0/id").asLong();
        String ids = liste.get(0).get("id") + "," + liste.get(1).get("id") + "," + liste.get(2).get("id");
        JsonNode m = setze(liga + "/match/" + id, "{\"saetze\":[],\"aufstellungA\":[" + ids + "],\"amtlich\":false,\"version\":0}");
        assertEquals(1, m.get("hinweiseA").size());
        assertTrue(m.at("/hinweiseA/0").asText().contains("„A“"));
        assertEquals("Vor1 Nach1", lies(liga + "/eingabe/" + id).at("/namenA/0").asText());
        ruf(400, MockMvcRequestBuilders.delete(liga + "/meldungen/" + liste.get(0).get("id").asLong()), null);
        ruf(200, MockMvcRequestBuilders.delete(liga + "/meldungen/" + liste.get(3).get("id").asLong()), null);

        // Zwei Einträge derselben Person zusammenführen: Beide im selben Match geht nicht
        ruf(400, MockMvcRequestBuilders.post("/api/stammpflege/schuetzen/zusammenfuehren"), "{\"bleibt\":" + s.get(0) + ",\"weg\":" + s.get(1) + "}");

        // Datenschutz: Aus der laufenden Liga lässt sich niemand löschen, danach steht dort „Gelöschter Schütze“
        String loeschen = "/api/stammpflege/schuetzen/" + s.get(0);
        ruf(400, MockMvcRequestBuilders.delete(loeschen), null);
        sende(liga + "/abschliessen?abbruch=true", null);
        ruf(204, MockMvcRequestBuilders.delete(loeschen), null);
        assertEquals("Gelöschter Schütze", lies(liga + "/eingabe/" + id).at("/namenA/0").asText());
        for (String t : jdbc.queryForList("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'", String.class)) {
            assertFalse(jdbc.queryForList("SELECT * FROM \"" + t + "\"").toString().contains("Nach1"), t);
        }
    }

    /** Verein und Schütze, die noch nicht im Stamm stehen, entstehen beim Eintragen genau einmal. */
    @Test
    void neuerVereinUndNeuerSchuetze() throws Exception {
        String liga = "/api/liga/" + ruf(201, MockMvcRequestBuilders.post("/api/liga"),
                angaben(2, 1).replace("{\"name\":\"Team 1\"", "{\"verein\":\"BSC Neu\",\"name\":\"Team 1\"")).get("id").asLong();
        JsonNode m = lies(liga).at("/mannschaften/0");
        assertEquals("BSC Neu", m.get("verein").asText());
        String neu = "{\"neu\":{\"vorname\":\"Kim\",\"nachname\":\"Berg\",\"geschlecht\":\"WEIBLICH\"}}";
        String pfad = liga + "/mannschaften/" + m.get("id") + "/meldungen";
        assertEquals("Berg", sende(pfad, neu).at("/mannschaften/0/meldungen/0/nachname").asText());
        ruf(400, MockMvcRequestBuilders.post(pfad), neu);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM schuetze", Integer.class));
    }

    /** Sicherung und Vereinspflege kennen die Liga. */
    @Test
    void vereinZusammenfuehrenUndLoeschen() throws Exception {
        jdbc.update("INSERT INTO verein (name) VALUES ('BSC Alt')");
        jdbc.update("INSERT INTO verein (name) VALUES ('BSC Neu')");
        long alt = jdbc.queryForObject("SELECT id FROM verein WHERE name = 'BSC Alt'", Long.class);
        long neu = jdbc.queryForObject("SELECT id FROM verein WHERE name = 'BSC Neu'", Long.class);
        String liga = "/api/liga/" + ruf(201, MockMvcRequestBuilders.post("/api/liga"),
                angaben(2, 1).replace("{\"name\":\"Team 1\"", "{\"vereinId\":" + alt + ",\"name\":\"Team 1\"")).get("id").asLong();
        ruf(400, MockMvcRequestBuilders.delete("/api/stammpflege/vereine/" + alt), null);
        sende("/api/stammpflege/vereine/zusammenfuehren", "{\"bleibt\":" + neu + ",\"weg\":" + alt + "}");
        assertEquals("BSC Neu", lies(liga).at("/mannschaften/0/verein").asText());
    }

    @Test
    void angabenWerdenGeprueft() throws Exception {
        ruf(400, MockMvcRequestBuilders.post("/api/liga"), angaben(9, 4));
        ruf(400, MockMvcRequestBuilders.post("/api/liga"), angaben(8, 4).replace("Team 2", "team 1"));
        ruf(400, MockMvcRequestBuilders.post("/api/liga"), angaben(8, 4).replace("\"setzplatz\":2", "\"setzplatz\":1"));
        ruf(400, MockMvcRequestBuilders.post("/api/liga"), angaben(8, 0));
    }
}
