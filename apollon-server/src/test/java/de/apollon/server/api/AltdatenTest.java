package de.apollon.server.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.healthmarketscience.jackcess.ColumnBuilder;
import com.healthmarketscience.jackcess.DataType;
import com.healthmarketscience.jackcess.Database;
import com.healthmarketscience.jackcess.DatabaseBuilder;
import com.healthmarketscience.jackcess.Table;
import com.healthmarketscience.jackcess.TableBuilder;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Altes Apollon einlesen (14 M15, docs/15_Import_mdb.md). Die Muster sind erfunden und hier erzeugt. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:altdaten;DB_CLOSE_DELAY=-1", "apollon.datenverzeichnis=target/testdaten/altdaten"})
@AutoConfigureMockMvc
class AltdatenTest {

    private static final Path EINLESEN = Path.of("target/testdaten/altdaten/einlesen");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper om;

    @BeforeEach
    void leeren() throws Exception {
        for (Long id : jdbc.queryForList("SELECT id FROM turnier", Long.class)) {
            mvc.perform(delete("/api/turnier/" + id)).andReturn();
        }
        for (String t : List.of("alt_import", "rekord", "stamm_aenderung", "schuetze", "verein")) jdbc.update("DELETE FROM " + t);
    }

    // ------------------------------------------------------------------ Muster

    private static Map<String, Object> z(Object... paare) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < paare.length; i += 2) m.put((String) paare[i], paare[i + 1]);
        return m;
    }

    private static Map<String, Object> starter(String nr, String name, int klasse, String verein, int r1, int z1, int n1, int r2, int z2, int n2) {
        return z("Start_Nr", nr, "Name", name, "Klasse", klasse, "Verein", verein, "Land", "BL", "Ring1", r1, "Zehn1", z1, "Neun1", n1,
                "Ring2", r2, "Zehn2", z2, "Neun2", n2, "GesSum", r1 + r2, "ZehnG", z1 + z2, "NeunG", n1 + n2, "Gleich", 0);
    }

    /** Hallenturnier mit zwei Startgruppen, einer Mannschaft, zwei Rekorden und einer Namenstabelle. */
    private static Map<String, List<Map<String, Object>>> muster() {
        Map<String, List<Map<String, Object>>> t = new LinkedHashMap<>();
        t.put("Klassen", List.of(z("K_Zahl", 10, "K_Name", "Recurve Herren"), z("K_Zahl", 11, "K_Name", "Recurve Damen"),
                z("K_Zahl", 601, "K_Name", "Recurve Mannschaft")));
        t.put("Turnier_Typ", List.of(z("Turnier_typ", "H", "Anz_durchgang", 2)));
        t.put("TitelG", List.of(z("Titel_1", "SV Beispiel", "Titel_2", "Hallenturnier", "Titel_4", "Musterstadt, 06. - 07. März 2026")));
        t.put("Startzeit_durch", List.of(z("Gruppe", 1, "Startzeit_d", "Freitag 06.03.2026 18:00 Uhr"), z("Gruppe", 2, "Startzeit_d", "Samstag 07.03.2026 10:00 Uhr")));
        t.put("eGruppe1", List.of(starter("01A", "Adler, Anton", 10, "SV Beispiel", 290, 20, 10, 280, 15, 10),
                starter("01B", "Bussard, Bernd", 10, "SV Beispiel", 285, 18, 9, 285, 18, 9),
                starter("01C", "Dohle, Dirk", 10, "SV Beispiel", 250, 5, 9, 240, 5, 9)));
        t.put("eGruppe2", List.of(starter("01A", "Elster, Eva", 11, "BSC Probe", 270, 10, 10, 275, 12, 10),
                starter("01B", "Falke, Franz", 10, "BSC Probe", 0, 0, 0, 0, 0, 0)));
        t.put("Einzel_Zusatz", List.of(z("Gruppe", 1, "Start_Nr", "01A", "Geb_Datum", "1990-05-01", "Pass_Nr", "4711", "Einzel_nein", "X")));
        t.put("mGruppe1", List.of(z("Mannschaft", "SV Beispiel 1", "Mklasse", 601, "Start_Nr1", "01A", "Start_Nr2", "01B", "Start_Nr3", "01C", "MGesSum", 1630)));
        t.put("NamenTabelle", List.of(z("NameT", "Adler, Anton", "KlasseT", 10, "VereinT", "SV Beispiel", "VereinsNrVT", "2004", "Pass_NrT", "4711", "Geb_datumT", "1990-05-01"),
                z("NameT", "Gans Gustav", "KlasseT", 10, "VereinT", "SV Beispiel")));
        t.put("Rekorde", List.of(z("Turniertyp", "H", "Kl_nr", 10, "E_Ges", 590, "E_Name", "Habicht, Hans", "E_Verein", "SV Alt", "E_Datum", "05.03.2023", "E_Ort", "Berlin", "M_Ges", 1700, "M_Name", "SV Alt 1", "M_Datum", "05.03.2023"),
                z("Turniertyp", "H", "Kl_nr", 11, "E_Ges", 696, "E_Name", "Imker, Ina", "E_Datum", "05.03.2023", "M_Name", "neu", "M_Ges", 1)));
        return t;
    }

    private static byte[] mdb(Map<String, List<Map<String, Object>>> tabellen) throws Exception {
        Path p = Files.createTempFile("muster", ".mdb");
        try (Database db = DatabaseBuilder.create(Database.FileFormat.V2003, p.toFile())) {
            for (var t : tabellen.entrySet()) {
                Map<String, Object> spalten = new LinkedHashMap<>();
                t.getValue().forEach(z -> z.forEach(spalten::putIfAbsent));
                TableBuilder tb = new TableBuilder(t.getKey());
                spalten.forEach((n, w) -> tb.addColumn(w instanceof Integer ? new ColumnBuilder(n, DataType.DOUBLE) : new ColumnBuilder(n, DataType.TEXT).setLengthInUnits(100)));
                Table neu = tb.toTable(db);
                for (var z : t.getValue()) neu.addRowFromMap(new LinkedHashMap<>(z));
            }
            // Die alte Datei hat Verweise auf ein Netzlaufwerk und eine Tabelle mit Zugangsdaten
            db.createLinkedTable("Titel1", "Z:\\gibt\\es\\nicht.mdb", "Titel1");
            new TableBuilder("ftp-parameter").addColumn(new ColumnBuilder("Kennwort", DataType.TEXT)).toTable(db).addRow("GEHEIM");
        }
        byte[] b = Files.readAllBytes(p);
        Files.delete(p);
        return b;
    }

    /** So, wie Access Tabellen als XML ausgibt. */
    private static byte[] xml(Map<String, List<Map<String, Object>>> tabellen) {
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<dataroot generated=\"2026-03-08T10:00:00\">");
        tabellen.forEach((t, zeilen) -> zeilen.forEach(z -> {
            sb.append("<").append(t).append(">");
            z.forEach((k, v) -> sb.append("<").append(k).append(">").append(v).append("</").append(k).append(">"));
            sb.append("</").append(t).append(">\n");
        }));
        return sb.append("</dataroot>").toString().getBytes(StandardCharsets.UTF_8);
    }

    private JsonNode pruefen(Object... namenUndInhalt) throws Exception {
        var r = multipart("/api/altdaten/pruefen");
        for (int i = 0; i < namenUndInhalt.length; i += 2) {
            r.file(new MockMultipartFile("datei", (String) namenUndInhalt[i], null, (byte[]) namenUndInhalt[i + 1]));
        }
        return om.readTree(mvc.perform(r).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String abgelehnt(String name, byte[] inhalt) throws Exception {
        return mvc.perform(multipart("/api/altdaten/pruefen").file(new MockMultipartFile("datei", name, null, inhalt)))
                .andExpect(status().is4xxClientError()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private JsonNode senden(String pfad, JsonNode angaben) throws Exception {
        return om.readTree(mvc.perform(post("/api/altdaten/" + pfad).contentType(MediaType.APPLICATION_JSON).content(angaben.toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private ObjectNode angaben(JsonNode v) {
        ObjectNode a = om.createObjectNode().put("kennung", v.get("kennung").asText());
        a.set("turnier", v.at("/turnier/angabe"));
        return a;
    }

    private int anzahl(String tabelle) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle, Integer.class);
    }

    private static boolean gemeldet(JsonNode v, String teil) {
        List<String> texte = new ArrayList<>();
        v.get("meldungen").forEach(m -> texte.add(m.get("text").asText()));
        return texte.stream().anyMatch(t -> t.contains(teil));
    }

    // ------------------------------------------------------------------ Tests

    @Test
    void probelaufAendertNichtsUndUebernahmeLegtAllesAn() throws Exception {
        JsonNode v = pruefen("Apollon_11_4.mdb", mdb(muster()));
        assertFalse(v.toString().contains("GEHEIM"));
        assertEquals(0, anzahl("schuetze"));
        assertEquals(0, anzahl("turnier"));
        try (var dateien = Files.list(EINLESEN)) {
            assertEquals(0, dateien.count(), "die Kopie wird gelöscht");
        }

        assertEquals(2, v.get("vereineNeu").size());
        // Fünf Starter, Anton Adler steht auch in der Namenstabelle
        assertEquals(5, v.get("schuetzenNeu").size());
        assertEquals("Gans Gustav", v.at("/ohneKomma/0").asText());
        assertEquals("Hallenturnier 2026", v.at("/turnier/angabe/name").asText());
        assertEquals("Musterstadt", v.at("/turnier/angabe/ort").asText());
        assertEquals("2026-03-06", v.at("/turnier/angabe/datum").asText());
        assertEquals("18:00:00", v.at("/turnier/startgruppen/0/uhrzeit").asText());
        v.at("/turnier/klassen").forEach(k -> assertEquals(0, k.get("abweichungen").size()));
        assertEquals(3, v.at("/rekorde/zeilen").size());
        assertTrue(v.at("/rekorde/zeilen/0/gewaehlt").asBoolean());
        assertFalse(v.at("/rekorde/zeilen/2/gewaehlt").asBoolean(), "696 Ringe in der Halle nur nach Rückfrage");

        ObjectNode a = angaben(v);
        a.putObject("namen").put("Gans Gustav", "Gans, Gustav");
        assertEquals(6, senden("vorschau", a).get("schuetzenNeu").size());
        JsonNode u = senden("uebernehmen", a);
        assertEquals(2, u.get("vereine").asInt());
        assertEquals(6, u.get("schuetzen").asInt());
        assertEquals(2, u.get("rekorde").asInt());

        long id = u.get("turnierId").asLong();
        assertTrue(jdbc.queryForObject("SELECT abgeschlossen FROM turnier WHERE id = ?", Boolean.class, id));
        assertEquals("2004", jdbc.queryForObject("SELECT vereinsnummer FROM verein WHERE name = 'SV Beispiel'", String.class));
        assertEquals("NEIN", jdbc.queryForObject("SELECT t.weitermeldung FROM teilnehmer t JOIN schuetze s ON s.id = t.schuetze_id WHERE s.nachname = 'Adler'", String.class));

        // Ringe, Plätze und Mannschaft wie im alten Apollon
        JsonNode e = om.readTree(mvc.perform(get("/api/turnier/" + id + "/ergebnisse")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        String text = e.toString();
        assertTrue(text.indexOf("Bussard") < text.indexOf("Adler") && text.indexOf("Adler") < text.indexOf("Dohle"), text);
        assertTrue(text.contains("1630"), text);
        assertTrue(text.contains("545"), text);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ergebnis WHERE NOT unterschrift_schuetze OR zettel_ringe IS NULL", Integer.class));
        // Falke trat nicht an: Er hält das Turnier nicht für immer im Zwischenstand
        e.get("klassen").forEach(k -> k.get("zeilen").forEach(z -> assertTrue(z.get("vollstaendig").asBoolean(), z.toString())));
        assertFalse(text.contains("Falke"));
        assertTrue(om.readTree(mvc.perform(get("/api/turnier/" + id + "/ablauf")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("naechster").isNull());
        assertTrue(mvc.perform(get("/api/turnier/" + id + "/aenderungen")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8).contains("aus dem alten Apollon"));
    }

    @Test
    void zweiterLaufLegtNichtsDoppeltAn() throws Exception {
        byte[] datei = mdb(muster());
        senden("uebernehmen", angaben(pruefen("a.mdb", datei)));
        int schuetzen = anzahl("schuetze");
        int rekorde = anzahl("rekord");

        JsonNode v = pruefen("a.mdb", datei);
        assertTrue(v.get("schonEingelesen").asText().contains("schon am"));
        assertFalse(v.get("neu").asBoolean());
        assertTrue(v.at("/turnier/hindernis").asText().contains("schon eingelesen"));
        // Dasselbe Turnier aus dem Archiv ist auch dasselbe
        Map<String, List<Map<String, Object>>> nurTurnier = muster();
        assertTrue(pruefen("Ergebnisse.xml", xml(nurTurnier)).at("/turnier/hindernis").asText().contains("schon eingelesen"));

        ObjectNode a = angaben(pruefen("a.mdb", datei));
        ((ObjectNode) a.get("turnier")).put("uebernehmen", true);
        mvc.perform(post("/api/altdaten/uebernehmen").contentType(MediaType.APPLICATION_JSON).content(a.toString())).andExpect(status().is4xxClientError());
        assertEquals(1, anzahl("turnier"));
        assertEquals(schuetzen, anzahl("schuetze"));
        assertEquals(rekorde, anzahl("rekord"));
    }

    @Test
    void archivAusMehrerenDateien() throws Exception {
        Map<String, List<Map<String, Object>>> daten = muster();
        Map<String, List<Map<String, Object>>> ergebnisse = new LinkedHashMap<>();
        for (String t : List.of("eGruppe1", "eGruppe2", "mGruppe1", "Einzel_Zusatz")) ergebnisse.put(t, daten.remove(t));
        daten.remove("NamenTabelle");
        var aus = new ByteArrayOutputStream();
        try (var wb = new XSSFWorkbook()) {
            var s = wb.createSheet();
            String[][] w = {{"NameT", "KlasseT", "VereinT"}, {"Zeisig, Zoe", "11", "SV Beispiel"}};
            for (int i = 0; i < 2; i++) for (int j = 0; j < 3; j++) (j == 0 ? s.createRow(i) : s.getRow(i)).createCell(j).setCellValue(w[i][j]);
            wb.write(aus);
        }
        JsonNode v = pruefen("Ergebnisse.xml", xml(ergebnisse), "Turnierdaten.xml", xml(daten), "Namen_v10_1.xlsx", aus.toByteArray());
        assertEquals(3, v.get("dateien").size());
        assertEquals(5, v.at("/turnier/teilnehmer").asInt());
        assertEquals(6, v.get("schuetzenNeu").size());
        assertEquals("Hallenturnier 2026", v.at("/turnier/angabe/name").asText());
    }

    /** Fehlt einem von dreien das Ergebnis, ist die Mannschaft geplatzt, wie im alten Apollon. Ein falsches Kürzel verdrängt kein richtiges. */
    @Test
    void geplatzteMannschaftUndFalschesKuerzel() throws Exception {
        var m = muster();
        List<Map<String, Object>> g = new ArrayList<>(m.get("eGruppe1"));
        g.set(2, starter("01C", "Dohle, Dirk", 10, "SV Beispiel", 0, 0, 0, 0, 0, 0));
        g.get(0).put("Land", "XX");
        m.put("eGruppe1", g);
        m.put("mGruppe1", List.of(z("Mannschaft", "SV Beispiel 1", "Mklasse", 601, "Start_Nr1", "01A", "Start_Nr2", "01B", "Start_Nr3", "01C", "MGesSum", 0)));
        JsonNode v = pruefen("a.mdb", mdb(m));
        assertFalse(gemeldet(v, "verschiedene Landesverbände"));
        assertTrue(gemeldet(v, "XX"));
        assertFalse(gemeldet(v, "Mannschaft „SV Beispiel 1“"));
        long id = senden("uebernehmen", angaben(v)).get("turnierId").asLong();
        assertEquals("BL", jdbc.queryForObject("SELECT landesverband FROM verein WHERE name = 'SV Beispiel'", String.class));
        JsonNode e = om.readTree(mvc.perform(get("/api/turnier/" + id + "/ergebnisse")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertTrue(e.at("/mannschaften/0/zeilen/0/platz").isNull(), e.toString());
        assertEquals("SV Beispiel 1", e.at("/mannschaften/0/zeilen/0/name").asText());
    }

    /** Scheitert das Turnier, bleiben auch Vereine, Schützen und Rekorde weg. */
    @Test
    void allesOderNichts() throws Exception {
        ObjectNode a = angaben(pruefen("a.mdb", mdb(muster())));
        ((ObjectNode) a.get("turnier")).put("name", " ");
        String antwort = mvc.perform(post("/api/altdaten/uebernehmen").contentType(MediaType.APPLICATION_JSON).content(a.toString()))
                .andExpect(status().is4xxClientError()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(antwort.contains("Wie heißt das alte Turnier?"), antwort);
        for (String t : List.of("verein", "schuetze", "rekord", "turnier", "alt_import")) assertEquals(0, anzahl(t), t);
    }

    @Test
    void vorhandeneSchuetzenWerdenErkanntUndNieGeaendert() throws Exception {
        jdbc.update("INSERT INTO verein (name) VALUES ('BSC Probe e. V.')");
        jdbc.update("INSERT INTO schuetze (vorname, nachname, geschlecht, verein_id, geburtsdatum) SELECT 'Eva', 'Elster', 'WEIBLICH', id, DATE '1985-01-01' FROM verein");
        JsonNode v = pruefen("a.mdb", mdb(muster()));
        assertEquals(1, v.get("vereineVorhanden").asInt());
        assertEquals(1, v.get("fragen").size());
        assertTrue(v.at("/fragen/0/gleich").asBoolean());
        assertEquals(1, v.get("schuetzenVorhanden").asInt());

        ObjectNode a = angaben(v);
        a.putArray("neueSchuetzen").add(v.at("/fragen/0/schluessel").asText());
        assertEquals(5, senden("vorschau", a).get("schuetzenNeu").size());
        a.remove("neueSchuetzen");
        assertEquals(4, senden("uebernehmen", a).get("schuetzen").asInt());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM schuetze WHERE nachname = 'Elster'", Integer.class));
        assertEquals("BSC Probe e. V.", jdbc.queryForObject("SELECT v.name FROM schuetze s JOIN verein v ON v.id = s.verein_id WHERE s.nachname = 'Elster'", String.class));
    }

    @Test
    void rekordeMitAndererRundeUndEbene() throws Exception {
        JsonNode v = pruefen("a.mdb", mdb(muster()));
        ObjectNode a = angaben(v);
        ObjectNode r = a.putObject("rekorde").put("ebene", "LAND");
        r.putArray("auswahl").add(3);
        assertTrue(mvc.perform(post("/api/altdaten/uebernehmen").contentType(MediaType.APPLICATION_JSON).content(a.toString()))
                .andExpect(status().is4xxClientError()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8).contains("Für welches Gebiet"));
        r.put("gebiet", "Berlin");
        r.putObject("runden").put("3", "HALLE");
        assertTrue(senden("vorschau", a).at("/rekorde/zeilen/2/fehler").asText().contains("600"));
        r.putObject("runden").put("3", "FREILUFT");
        assertEquals(1, senden("uebernehmen", a).get("rekorde").asInt());
        assertEquals("FREILUFT", jdbc.queryForObject("SELECT runde FROM rekord", String.class));
    }

    @Test
    void fremdeDateienWerdenAbgelehnt() throws Exception {
        assertTrue(abgelehnt("foto.jpg", new byte[]{1, 2, 3}).contains("keine Datei des alten Apollon"));
        assertTrue(abgelehnt("leer.xml", "<a><Kunde><x>1</x></Kunde></a>".getBytes()).contains("Gefunden: Kunde"));
        // Verweise auf andere Dateien werden nicht aufgelöst
        String boese = "<!DOCTYPE a [<!ENTITY x SYSTEM \"file:///C:/Windows/win.ini\">]><a><Rekorde><E_Name>&x;</E_Name></Rekorde></a>";
        assertTrue(abgelehnt("boese.xml", boese.getBytes()).contains("lässt sich nicht lesen"));
    }

    /** Die echte Datei neben dem Projekt, nur auf Rechnern, auf denen sie liegt. */
    @Test
    void echteDatei() throws Exception {
        Path echt = Path.of("../../Apollon_11_4.mdb");
        assumeTrue(Files.exists(echt));
        JsonNode v = pruefen("Apollon_11_4.mdb", Files.readAllBytes(echt));
        long mannschaft = java.util.stream.StreamSupport.stream(v.at("/rekorde/zeilen").spliterator(), false).filter(x -> x.get("mannschaft").asBoolean()).count();
        assertTrue(v.get("turnier").isNull());
        // 16 Zeilen ohne Namen und 6 mit dem Namen „neu“
        assertEquals(36 + 23, v.at("/rekorde/zeilen").size());
        assertEquals(23, mannschaft);
        assertEquals(22, v.at("/rekorde/platzhalterEinzel").asInt());
        assertEquals(35, v.at("/rekorde/platzhalterMannschaft").asInt());
        assertTrue(gemeldet(v, "kein Turnier"));
    }
}
