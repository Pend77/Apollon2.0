package de.apollon.server.api;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
            if (!b.get("status").asString().equals("OFFEN")) continue;
            boolean a = b.at("/a/setzplatz").asInt() < b.at("/b/setzplatz").asInt() != umgekehrt;
            match(liga, b, a ? A_GEWINNT : A_GEWINNT.replace("55", "x").replace("50", "55").replace("x", "50"));
        }
    }

    private static List<String> namen(JsonNode liste) {
        return StreamSupport.stream(liste.spliterator(), false).map(z -> z.get("name").asString()).toList();
    }

    @Test
    void zweiWettkampftageMitNeuerSetzliste() throws Exception {
        String liga = anlegen(8, 2);
        ruf(400, MockMvcRequestBuilders.post(liga + "/tage/2/spielplan"), null);
        JsonNode plan = sende(liga + "/tage/1/spielplan", null);
        assertEquals(28, plan.get("begegnungen").size());
        assertEquals("Team 5", plan.at("/begegnungen/0/a/name").asString());
        assertEquals("Team 4", plan.at("/begegnungen/0/b/name").asString());
        assertEquals(1, plan.get("aktuellesMatch").asInt());

        spieleTag(liga, 1, true);
        JsonNode u = lies(liga);
        assertTrue(u.at("/tage/0/fertig").asBoolean());
        assertEquals(List.of("Team 8", "Team 7", "Team 6", "Team 5", "Team 4", "Team 3", "Team 2", "Team 1"), namen(u.get("tabelle")));
        assertEquals(14, u.at("/tabelle/0/matchpunkte").asInt());
        assertEquals(42, u.at("/tabelle/0/differenz").asInt());

        // Der zweite Tag setzt nach der Tabelle des ersten
        JsonNode zwei = sende(liga + "/tage/2/spielplan", null);
        assertEquals("Team 8", zwei.at("/setzliste/0/name").asString());
        assertEquals("Team 4", zwei.at("/begegnungen/0/a/name").asString());
        spieleTag(liga, 2, false);
        JsonNode ende = lies(liga);
        assertEquals(28, ende.at("/tabelle/0/matchpunkte").asInt());

        ruf(400, MockMvcRequestBuilders.post(liga + "/tage/1/spielplan"), null);
        assertEquals("REGULAER", sende(liga + "/abschliessen", null).at("/liga/abschluss").asString());
        JsonNode neu = lies(liga + "/neue-saison");
        assertEquals("Rheinlandliga Recurve 2027/28", neu.get("name").asString());
        assertEquals("Team 8", neu.at("/mannschaften/0/name").asString());
        assertEquals(1, neu.at("/mannschaften/0/setzplatz").asInt());

        // Wieder öffnen nur mit Begründung
        ruf(428, MockMvcRequestBuilders.post(liga + "/oeffnen"), null);
        grund = "Zettel nachgereicht";
        assertTrue(sende(liga + "/oeffnen", null).at("/liga/abschluss").isNull());
        assertEquals("Zettel nachgereicht", lies(liga + "/protokoll").at("/0/grund").asString());

        for (String d : List.of("SPIELPLAN?tag=1", "MATCHZETTEL?tag=2", "WETTKAMPFTAG?tag=2", "TABELLE")) {
            byte[] b = mvc.perform(get(liga + "/pdf/" + d)).andReturn().getResponse().getContentAsByteArray();
            PdfReader r = new PdfReader(b);
            String text = new PdfTextExtractor(r).getTextFromPage(1);
            assertTrue(text.contains("Team 8"), d + ": " + text);
            if (d.startsWith("MATCHZETTEL")) assertEquals(56, r.getNumberOfPages());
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
        assertEquals("LAEUFT", m.at("/begegnung/status").asString());
        // Pfeile rechnet der Server, der Abzug des Kampfrichters dreht den Satz
        m = tabletSetze(200, tablet, "[{\"ringeA\":55,\"ringeB\":50},{\"ringeA\":0,\"ringeB\":50,\"abzugA\":10,"
                + "\"pfeileA\":[\"X\",\"10\",\"9\",\"9\",\"9\",\"9\"]}]", 1);
        assertEquals(56, m.at("/begegnung/saetze/1/ringeA").asInt());
        assertEquals("2 : 2", m.at("/begegnung/standJeSatz/1").asString());
        // Ein zweites Tablet mit altem Stand überschreibt nichts
        tabletSetze(409, tablet, "[]", 1);
        m = tabletSetze(200, tablet, A_GEWINNT, 2);
        assertEquals("VORLAEUFIG", m.at("/begegnung/status").asString());
        assertTrue(lies(liga).get("vorlaeufig").asBoolean());

        // Der Zettel sagt etwas anderes und gilt, die Abweichung steht im Protokoll
        match(liga, m.get("begegnung"), "[{\"ringeA\":55,\"ringeB\":55},{\"ringeA\":55,\"ringeB\":50},{\"ringeA\":55,\"ringeB\":50},{\"ringeA\":55,\"ringeB\":50}]");
        JsonNode p = lies(liga + "/protokoll");
        assertTrue(p.at("/0/alt").asString().startsWith("6 : 0") && p.at("/0/neu").asString().startsWith("7 : 1"), p.toString());
        tabletSetze(400, tablet, "[]", 4);

        // Danach nur mit Begründung
        String neu = "{\"wertung\":\"B_VERLIERT\",\"grund\":\"NICHT_STARTBERECHTIGT\",\"amtlich\":true,\"version\":4}";
        ruf(428, MockMvcRequestBuilders.put(liga + "/match/" + id), neu);
        grund = "Lizenz fehlte";
        JsonNode x = setze(liga + "/match/" + id, neu);
        assertEquals(6, x.at("/begegnung/stand/satzpunkteA").asInt());
        assertEquals("Lizenz fehlte", lies(liga + "/protokoll").at("/0/grund").asString());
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
        assertEquals("Team 2", u.at("/tabelle/0/name").asString());
        assertEquals(6, u.at("/tabelle/0/matches").asInt());
        assertEquals("Team 1", u.at("/tabelle/7/name").asString());

        JsonNode zwei = sende(liga + "/tage/2/spielplan", null);
        assertEquals(7, zwei.get("setzliste").size());
        assertEquals(7, StreamSupport.stream(zwei.get("begegnungen").spliterator(), false).filter(b -> b.get("status").asString().equals("SPIELFREI")).count());
        spieleTag(liga, 2, false);
        assertTrue(lies(liga).at("/tage/1/fertig").asBoolean());

        // Abbruch nach zwei vollständigen Wettkampftagen: Die Tabelle gilt (RSB 3.16)
        ruf(400, MockMvcRequestBuilders.post(liga + "/abschliessen"), null);
        assertEquals("ABBRUCH", sende(liga + "/abschliessen?abbruch=true", null).at("/liga/abschluss").asString());
        ruf(200, MockMvcRequestBuilders.delete(liga), null);
        assertEquals(0, lies("/api/liga").size());
    }

    /** RSB 5.2.1 c: mehr als zweimal nicht angetreten. Apollon rät dazu, entscheiden muss die Ligaleitung. */
    @Test
    void dritterAusfallRaetZumAusschluss() throws Exception {
        String liga = anlegen(2, 3);
        for (int tag = 1; tag <= 3; tag++) {
            for (JsonNode b : sende(liga + "/tage/" + tag + "/spielplan", null).get("begegnungen")) {
                if (b.get("status").asString().equals("SPIELFREI")) continue;
                boolean a = b.at("/a/name").asString().equals("Team 1");
                ruf(400, MockMvcRequestBuilders.put(liga + "/match/" + b.get("id").asLong()), "{\"wertung\":\"A_VERLIERT\",\"amtlich\":true,\"version\":0}");
                setze(liga + "/match/" + b.get("id").asLong(), "{\"wertung\":\"" + (a ? "A" : "B") + "_VERLIERT\",\"grund\":\"NICHT_ANGETRETEN\",\"amtlich\":true,\"version\":0}");
            }
            JsonNode u = lies(liga);
            assertEquals(tag == 3 ? 1 : 0, u.get("hinweise").size(), u.get("hinweise").toString());
        }
        assertTrue(lies(liga).at("/hinweise/0").asString().contains("Team 1"));
    }

    /** DSB 2.3 d: Gleichstand nach dem letzten Tag, das Stechen entscheidet. */
    @Test
    void stechenAmLetztenTag() throws Exception {
        String liga = anlegen(2, 1);
        JsonNode b = StreamSupport.stream(sende(liga + "/tage/1/spielplan", null).get("begegnungen").spliterator(), false)
                .filter(x -> x.get("status").asString().equals("OFFEN")).findFirst().orElseThrow();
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
        assertEquals(504, liste.get(3).get("startnummer").asInt());
        long id = sende(liga + "/tage/1/spielplan", null).at("/begegnungen/0/id").asLong();
        String ids = liste.get(0).get("id") + "," + liste.get(1).get("id") + "," + liste.get(2).get("id");
        JsonNode m = setze(liga + "/match/" + id, "{\"saetze\":[],\"aufstellungA\":[" + ids + "],\"amtlich\":false,\"version\":0}");
        assertEquals(1, m.get("hinweiseA").size());
        assertTrue(m.at("/hinweiseA/0").asString().contains("„A“"));
        assertEquals("Vor1 Nach1", lies(liga + "/eingabe/" + id).at("/namenA/0").asString());
        ruf(400, MockMvcRequestBuilders.delete(liga + "/meldungen/" + liste.get(0).get("id").asLong()), null);
        ruf(200, MockMvcRequestBuilders.delete(liga + "/meldungen/" + liste.get(3).get("id").asLong()), null);

        // Zwei Einträge derselben Person zusammenführen: Beide im selben Match geht nicht
        ruf(400, MockMvcRequestBuilders.post("/api/stammpflege/schuetzen/zusammenfuehren"), "{\"bleibt\":" + s.get(0) + ",\"weg\":" + s.get(1) + "}");

        // Datenschutz: Aus der laufenden Liga lässt sich niemand löschen, danach steht dort „Gelöschter Schütze“
        String loeschen = "/api/stammpflege/schuetzen/" + s.get(0);
        ruf(400, MockMvcRequestBuilders.delete(loeschen), null);
        sende(liga + "/abschliessen?abbruch=true", null);
        ruf(204, MockMvcRequestBuilders.delete(loeschen), null);
        assertEquals("Gelöschter Schütze", lies(liga + "/eingabe/" + id).at("/namenA/0").asString());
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
        assertEquals("BSC Neu", m.get("verein").asString());
        String neu = "{\"neu\":{\"vorname\":\"Kim\",\"nachname\":\"Berg\",\"geschlecht\":\"WEIBLICH\"}}";
        String pfad = liga + "/mannschaften/" + m.get("id") + "/meldungen";
        assertEquals("Berg", sende(pfad, neu).at("/mannschaften/0/meldungen/0/nachname").asString());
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
        assertEquals("BSC Neu", lies(liga).at("/mannschaften/0/verein").asString());
    }

    @Test
    void angabenWerdenGeprueft() throws Exception {
        ruf(400, MockMvcRequestBuilders.post("/api/liga"), angaben(9, 4));
        ruf(400, MockMvcRequestBuilders.post("/api/liga"), angaben(8, 4).replace("Team 2", "team 1"));
        ruf(400, MockMvcRequestBuilders.post("/api/liga"), angaben(8, 4).replace("\"setzplatz\":2", "\"setzplatz\":1"));
        ruf(400, MockMvcRequestBuilders.post("/api/liga"), angaben(8, 0));
    }

    // ------------------------------------------------------------------ M24

    private List<String> seiten(String pfad) throws Exception {
        var antwort = mvc.perform(get(pfad)).andReturn().getResponse();
        assertEquals(200, antwort.getStatus(), antwort.getContentAsString(StandardCharsets.UTF_8));
        // Zum Ansehen nach jedem Umbau, siehe CLAUDE.md
        java.nio.file.Path ordner = java.nio.file.Files.createDirectories(java.nio.file.Path.of("target/liga-pdf"));
        java.nio.file.Files.write(ordner.resolve(pfad.replaceAll("^/api/liga/\\d+/pdf/", "").replaceAll("\\W+", "-") + ".pdf"), antwort.getContentAsByteArray());
        PdfReader r = new PdfReader(antwort.getContentAsByteArray());
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= r.getNumberOfPages(); i++) out.add(new PdfTextExtractor(r).getTextFromPage(i).replaceAll("\\s+", " "));
        return out;
    }

    private static int wieOft(String text, String was) {
        return text.split(java.util.regex.Pattern.quote(was), -1).length - 1;
    }

    private static List<JsonNode> liste(JsonNode n) {
        return StreamSupport.stream(n.spliterator(), false).toList();
    }

    private long melden(String liga, long team, String vorname, String nachname, boolean a) throws Exception {
        long wer = schuetze(vorname, nachname);
        sende(liga + "/mannschaften/" + team + "/meldungen", "{\"schuetzeId\":" + wer + ",\"auslaender\":" + a + ",\"gemeldetAm\":\"2026-09-01\"}");
        return wer;
    }

    /** RSB-A 7.8: Jeder Verein schreibt sein eigenes Exemplar. Verein 1 mit Match 1 bis 7, dann Verein 2. */
    @Test
    void matchzettelJeVereinSortiert() throws Exception {
        String liga = anlegen(8, 1);
        JsonNode plan = sende(liga + "/tage/1/spielplan", null);
        List<String> s = seiten(liga + "/pdf/MATCHZETTEL?tag=1");
        assertEquals(56, s.size());
        for (int i = 0; i < 56; i++) {
            assertTrue(s.get(i).contains("Exemplar für Team " + (i / 7 + 1) + " "), s.get(i));
            assertTrue(s.get(i).contains("Match " + (i % 7 + 1) + ","), s.get(i));
        }
        // Jede Begegnung zweimal, A steht auf beiden Exemplaren oben
        for (JsonNode b : plan.get("begegnungen")) {
            String a = "A " + b.at("/a/name").asString() + " (Scheibe";
            String c = "B " + b.at("/b/name").asString() + " (Scheibe";
            List<String> beide = s.stream().filter(x -> x.contains("Match " + b.get("match").asInt() + ",") && x.contains(a) && x.contains(c)).toList();
            assertEquals(2, beide.size());
            assertTrue(beide.stream().allMatch(x -> x.indexOf(a) < x.indexOf(c)));
        }
        long team3 = plan.at("/setzliste/2/id").asLong();
        assertEquals(7, seiten(liga + "/pdf/MATCHZETTEL?tag=1&mannschaft=" + team3).size());
        assertEquals(1, seiten(liga + "/pdf/MATCHZETTEL?tag=1&match=4&mannschaft=" + team3).size());

        String sieben = anlegen(7, 1);
        sende(sieben + "/tage/1/spielplan", null);
        List<String> z = seiten(sieben + "/pdf/MATCHZETTEL?tag=1");
        assertEquals(42, z.size());
        for (int i = 1; i <= 7; i++) {
            String team = "Exemplar für Team " + i + " ";
            assertEquals(6, z.stream().filter(x -> x.contains(team)).count());
        }
    }

    /** RSB-A 3.6: eine Seite je Verein mit zweimal sieben kleinen Zetteln und der Meldeliste. */
    @Test
    void meldezettel() throws Exception {
        String liga = "/api/liga/" + ruf(201, MockMvcRequestBuilders.post("/api/liga"), angaben(8, 1)
                .replace("\"name\":\"Team 5\"", "\"name\":\"Bogensportgemeinschaft Köln-Mülheim und Bergisch Gladbach 1962 e. V. II\"")).get("id").asLong();
        List<JsonNode> teams = liste(lies(liga).get("mannschaften"));
        long lang = teams.get(4).get("id").asLong();
        for (int i = 1; i <= 14; i++) melden(liga, lang, "Käthe-Elisabeth", "Müller-Lüdenscheidt" + (char) ('A' + i - 1), i == 3);
        for (int i = 1; i <= 8; i++) melden(liga, teams.get(0).get("id").asLong(), "Jörg", "Weiß" + (char) ('A' + i - 1), i == 8);
        JsonNode meldungen = lies(liga).at("/mannschaften/4/meldungen");
        JsonNode plan = sende(liga + "/tage/1/spielplan", null);
        assertTrue(plan.at("/hinweise/0").asString().startsWith("Ohne Meldeliste: Team 2, Team 3, Team 4, Team 6"), plan.get("hinweise").toString());

        // Eine Aufstellung ist schon eingetragen, eine Schützin ist disqualifiziert
        long match1 = plan.at("/begegnungen/0/id").asLong();
        setze(liga + "/match/" + match1, "{\"saetze\":[],\"aufstellungA\":[" + meldungen.get(0).get("id") + "," + meldungen.get(1).get("id") + "," + meldungen.get(3).get("id")
                + "],\"amtlich\":false,\"version\":0}");
        List<String> s = seiten(liga + "/pdf/MELDEZETTEL?tag=1");
        assertEquals(8, s.size());
        for (String x : s) {
            assertEquals(7, wieOft(x, "für den Kampfrichter"));
            assertEquals(7, wieOft(x, "für die Mannschaft"));
            for (int m = 1; m <= 7; m++) assertEquals(2, wieOft(x.replace(" ", ""), "Match" + m + "Scheibe"), x);
        }
        assertTrue(s.get(4).contains("K. Müller-LüdenscheidtN") && s.get(4).contains("LüdenscheidtC (A)"), s.get(4));
        assertEquals(3, wieOft(s.get(4), "504"), "einmal in der Liste, auf beiden Zetteln von Match 1");
        assertEquals(1, wieOft(s.get(4), "503"));

        setze(liga + "/meldungen/" + meldungen.get(4).get("id"), "{\"gesperrt\":true}");
        melden(liga, lang, "Anna", "Fünfzehnte", false);
        assertEquals(1, seiten(liga + "/pdf/MELDEZETTEL?tag=1&mannschaft=" + lang).size());
        melden(liga, lang, "Berta", "Sechzehnte", false);
        List<String> zwei = seiten(liga + "/pdf/MELDEZETTEL?tag=1&mannschaft=" + lang);
        assertEquals(2, zwei.size());
        assertEquals(7, wieOft(zwei.get(0), "für den Kampfrichter"));
        assertTrue(zwei.get(1).contains("Sechzehnte") && !zwei.get(1).contains("LüdenscheidtE"));

        String sieben = anlegen(7, 1);
        sende(sieben + "/tage/1/spielplan", null);
        for (String x : seiten(sieben + "/pdf/MELDEZETTEL?tag=1")) assertEquals(2, wieOft(x, "spielfrei"));
    }

    /** RSB-A 3.4: 100er Bereich je Mannschaft, eindeutig nur innerhalb der Mannschaft. */
    @Test
    void startnummern() throws Exception {
        String liga = anlegen(8, 1);
        List<JsonNode> teams = liste(lies(liga).get("mannschaften"));
        for (int i = 0; i < 6; i++) melden(liga, teams.get(i / 3).get("id").asLong(), "Vör" + i, "Nach" + i, i == 1);
        JsonNode u = lies(liga);
        assertEquals("BEREICH", u.at("/liga/startnummern").asString());
        assertEquals(101, u.at("/mannschaften/0/meldungen/0/startnummer").asInt());
        assertEquals(203, u.at("/mannschaften/1/meldungen/2/startnummer").asInt());
        long erste = u.at("/mannschaften/0/meldungen/0/id").asLong();
        ruf(400, MockMvcRequestBuilders.put(liga + "/meldungen/" + erste), "{\"startnummer\":102}");
        ruf(400, MockMvcRequestBuilders.put(liga + "/meldungen/" + erste), "{\"startnummer\":0}");
        assertEquals(203, setze(liga + "/meldungen/" + erste, "{\"startnummer\":203}").at("/mannschaften/0/meldungen/2/startnummer").asInt());
        melden(liga, teams.get(0).get("id").asLong(), "Neu", "Gemeldet", false);
        assertEquals(101, lies(liga).at("/mannschaften/0/meldungen/0/startnummer").asInt(), "die nächste freie");

        List<String> alle = seiten(liga + "/pdf/STARTNUMMERN");
        assertEquals(2, alle.size());
        assertTrue(alle.get(0).contains("Vör1 Nach1") && alle.get(0).contains("Rheinlandliga Recurve 2026/27"), alle.get(0));
        List<String> eine = seiten(liga + "/pdf/STARTNUMMERN?meldung=" + erste);
        assertEquals(1, eine.size());
        assertEquals(1, wieOft(eine.get(0), "Rheinlandliga"));
        assertTrue(eine.get(0).contains("203"));
        assertEquals(1, seiten(liga + "/pdf/STARTNUMMERN?mannschaft=" + teams.get(1).get("id")).size());

        // Setzplätze tauschen vor dem ersten Spielplan: Die Nummer der Mannschaft bleibt
        String getauscht = angaben(8, 1);
        for (int i = 1; i <= 8; i++) {
            int platz = i == 1 ? 2 : i == 2 ? 1 : i;
            getauscht = getauscht.replace("{\"name\":\"Team " + i + "\",\"setzplatz\":" + i + "}",
                    "{\"id\":" + teams.get(i - 1).get("id") + ",\"name\":\"Team " + i + "\",\"setzplatz\":" + platz + "}");
        }
        setze(liga, getauscht);
        melden(liga, teams.get(1).get("id").asLong(), "Spät", "Gemeldet", false);
        assertEquals(204, lies(liga).at("/mannschaften/0/meldungen/3/startnummer").asInt());
    }

    /** Laufende Ligen zählen je Mannschaft ab 1, bis der Ligaleiter umstellt. */
    @Test
    void neuNummerieren() throws Exception {
        String liga = "/api/liga/" + ruf(201, MockMvcRequestBuilders.post("/api/liga"), angaben(8, 1).replaceFirst("\\{", "{\"startnummern\":\"FORTLAUFEND\",")).get("id").asLong();
        long team5 = lies(liga).at("/mannschaften/4/id").asLong();
        for (int i = 0; i < 3; i++) melden(liga, team5, "V" + i, "N" + i, false);
        JsonNode m = lies(liga).at("/mannschaften/4/meldungen");
        assertEquals(3, m.at("/2/startnummer").asInt());
        JsonNode b = sende(liga + "/tage/1/spielplan", null).at("/begegnungen/0");
        setze(liga + "/match/" + b.get("id"), "{\"saetze\":[],\"aufstellungA\":[" + m.at("/0/id") + "],\"amtlich\":false,\"version\":0}");
        assertEquals(503, sende(liga + "/startnummern", null).at("/mannschaften/4/meldungen/2/startnummer").asInt());
        // Nur wer schon eingesetzt war, steht im Protokoll
        assertEquals("[\"501\"]", JSON.writeValueAsString(liste(lies(liga + "/protokoll")).stream().map(x -> x.get("neu").asString()).toList()));
        match(liga, lies(liga + "/tage/1").at("/begegnungen/0"), A_GEWINNT);
        ruf(400, MockMvcRequestBuilders.post(liga + "/startnummern"), null);
    }

    /** RSB-A 2.4, 3.3 und 8.7: Der Gegner schießt allein, seine Ringe stehen im Ergebnis und ändern die Punkte nicht. */
    @Test
    void kampflosMitRingen() throws Exception {
        String liga = anlegen(8, 1);
        long id = sende(liga + "/tage/1/spielplan", null).at("/begegnungen/0/id").asLong();
        JsonNode m = setze(liga + "/match/" + id, "{\"wertung\":\"A_VERLIERT\",\"grund\":\"FALSCHE_AUFSTELLUNG\",\"saetze\":[{\"ringeA\":58,\"ringeB\":51},{\"ringeA\":57,\"ringeB\":49}],"
                + "\"amtlich\":true,\"version\":0}");
        assertEquals(2, m.at("/begegnung/saetze").size());
        assertEquals(0, m.at("/begegnung/saetze/0/ringeA").asInt());
        assertEquals(49, m.at("/begegnung/saetze/1/ringeB").asInt());
        assertEquals(6, m.at("/begegnung/stand/satzpunkteB").asInt());
        assertEquals(2, m.at("/begegnung/stand/matchpunkteB").asInt());
        String s = seiten(liga + "/pdf/WETTKAMPFTAG?tag=1").get(0);
        assertTrue(s.contains("falsche Aufstellung, Team 4 allein: 51 49"), s);
    }

    /** RSB-A 2.7.2: Die Tasten kommen vom Server. Hinweis zur Bogenart nur noch beim DSB. */
    @Test
    void blankbogenUndAusschreibung() throws Exception {
        String a = angaben(8, 1).replace("\"RECURVE\"", "\"BLANKBOGEN\"");
        String liga = "/api/liga/" + ruf(201, MockMvcRequestBuilders.post("/api/liga"), a).get("id").asLong();
        assertEquals("RSB", lies(liga).at("/liga/ausschreibung").asString());
        assertEquals(0, lies(liga).get("hinweise").size());
        String tablet = liga + "/eingabe/" + sende(liga + "/tage/1/spielplan", null).at("/begegnungen/0/id").asLong();
        assertEquals(12, lies(tablet).get("pfeilwerte").size());
        String pfeile = "[{\"ringeA\":0,\"ringeB\":20,\"pfeileA\":[\"10\",\"5\",\"4\",\"3\",\"1\",\"M\"]}]";
        assertEquals(23, tabletSetze(200, tablet, pfeile, 0).at("/begegnung/saetze/0/ringeA").asInt());

        String dsb = "/api/liga/" + ruf(201, MockMvcRequestBuilders.post("/api/liga"), a.replaceFirst("\\{", "{\"ausschreibung\":\"DSB\",")).get("id").asLong();
        assertTrue(lies(dsb).at("/hinweise/0").asString().contains("Blankbogen"));
        String recurve = anlegen(8, 1);
        String t2 = recurve + "/eingabe/" + sende(recurve + "/tage/1/spielplan", null).at("/begegnungen/0/id").asLong();
        assertEquals(7, lies(t2).get("pfeilwerte").size());
        tabletSetze(400, t2, pfeile, 0);
    }

    /** RSB-A 5: Hinweis nur unter der Abschlusstabelle. */
    @Test
    void aufUndAbstiegUnterDerAbschlusstabelle() throws Exception {
        String liga = anlegen(8, 1);
        sende(liga + "/tage/1/spielplan", null);
        spieleTag(liga, 1, false);
        assertTrue(lies(liga).get("aufAbstieg").isNull());
        assertTrue(sende(liga + "/abschliessen", null).get("aufAbstieg").asString().contains("Platz 7 und 8"));
        assertTrue(seiten(liga + "/pdf/TABELLE").get(0).contains("Platz 7 und 8"));
    }

    /** RSB-A 3.7: Hinweis bei zwei Ligen am selben Tag und nach zwei Wettkampftagen in der höheren Liga. */
    @Test
    void einsatzInHoehererLiga() throws Exception {
        String hoch = anlegen(2, 3);
        String tief = "/api/liga/" + ruf(201, MockMvcRequestBuilders.post("/api/liga"), angaben(2, 3).replace("\"Rheinlandliga\"", "\"Landesliga\"")
                .replace("Rheinlandliga Recurve", "Landesliga Recurve").replace("2026-11-1", "2026-11-2")).get("id").asLong();
        long wer = melden(hoch, lies(hoch).at("/mannschaften/0/id").asLong(), "Anna", "Ast", false);
        sende(tief + "/mannschaften/" + lies(tief).at("/mannschaften/0/id") + "/meldungen", "{\"schuetzeId\":" + wer + "}");
        List<Integer> hinweise = new ArrayList<>();
        for (int tag = 1; tag <= 3; tag++) {
            // Am dritten Tag schießt Anna nur noch unten
            if (tag < 3) einsatz(hoch, tag);
            hinweise.add((int) liste(einsatz(tief, tag).get("hinweiseA")).stream().filter(x -> x.asString().contains("3.7")).count()
                    + (int) liste(einsatz(tief, tag).get("hinweiseB")).stream().filter(x -> x.asString().contains("3.7")).count());
        }
        // Tag 1 und 2: andere Liga am selben Wettkampftag. Tag 3: zweimal höher eingesetzt
        assertEquals(List.of(1, 1, 1), hinweise);
    }

    /** Stellt Anna auf, schießt das Match und liefert es zurück. */
    private JsonNode einsatz(String liga, int tag) throws Exception {
        JsonNode plan = lies(liga + "/tage/" + tag);
        if (plan.get("begegnungen").isEmpty()) plan = sende(liga + "/tage/" + tag + "/spielplan", null);
        JsonNode b = liste(plan.get("begegnungen")).stream().filter(x -> !x.get("status").asString().equals("SPIELFREI")).findFirst().orElseThrow();
        if (b.get("status").asString().equals("AMTLICH")) return lies(liga + "/match/" + b.get("id"));
        String seite = b.at("/a/name").asString().equals("Team 1") ? "A" : "B";
        long meldung = lies(liga).at("/mannschaften/0/meldungen/0/id").asLong();
        return setze(liga + "/match/" + b.get("id"), "{\"saetze\":" + A_GEWINNT + ",\"aufstellung" + seite + "\":[" + meldung + "],\"amtlich\":true,\"version\":0}");
    }
}
