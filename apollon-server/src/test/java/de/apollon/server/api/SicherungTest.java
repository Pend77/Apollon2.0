package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import de.apollon.server.ki.Anbieter;
import de.apollon.server.ki.KiSchluesselablage;
import de.apollon.server.sicherung.Sicherungsdatei;
import de.apollon.server.sicherung.Tausch;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sicherung zurückspielen (14 M1). Läuft mit einer echten Datei-Datenbank in einem eigenen Ordner, denn {@code BACKUP TO}
 * und der Tausch brauchen Dateien. Den Tausch selbst prüft er an einer Kopie, die laufende Datenbank ist im Test geöffnet.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SicherungTest {

    static final Path DATEN = Path.of("target/testdaten/sicherung-" + System.nanoTime()).toAbsolutePath();

    @DynamicPropertySource
    static void einstellungen(DynamicPropertyRegistry r) {
        r.add("apollon.datenverzeichnis", DATEN::toString);
        r.add("spring.datasource.url", () -> "jdbc:h2:file:" + url(DATEN) + "/apollon;DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0");
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    KiSchluesselablage schluessel;

    private static String url(Path p) {
        return p.toAbsolutePath().toString().replace('\\', '/');
    }

    @AfterEach
    void vormerkungWeg() throws Exception {
        Files.deleteIfExists(DATEN.resolve(Tausch.ORDNER).resolve("vorgemerkt"));
    }

    private ResultActions pruefen(byte[] zip) throws Exception {
        return mvc.perform(multipart("/api/sicherung/pruefen")
                .file(new MockMultipartFile("datei", "sicherung.zip", "application/zip", zip)));
    }

    private static byte[] entpackt(byte[] zip) throws Exception {
        try (var z = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            z.getNextEntry();
            return z.readAllBytes();
        }
    }

    private byte[] sicherung() throws Exception {
        return mvc.perform(get("/api/sicherung")).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }

    @Test
    void sichernAendernZurueckspielenUndDerAlteStandIstDa() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Vorher","typ":"HALLE","datum":"2027-01-16","distanzen":1,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;R;m;01.01.1980
                Bert;B;BSC;R;m;01.01.1980
                """);
        long id = Long.parseLong(t.basis.substring(t.basis.lastIndexOf('/') + 1));
        // Der Schlüssel der KI steht neben der Datenbank und kommt in keine Sicherung (11 L5 Punkt 11)
        schluessel.setzen(Anbieter.ANTHROPIC, "sk-ant-test-laptop");
        byte[] zip = sicherung();
        assertThat(new String(entpackt(zip), StandardCharsets.ISO_8859_1))
                .doesNotContain("sk-ant-test-laptop");

        // Danach ändert sich etwas
        jdbc.update("UPDATE turnier SET name = 'Nachher' WHERE id = ?", id);

        String p = pruefen(zip).andExpect(status().isOk())
                .andExpect(jsonPath("$.turniere[?(@.id == " + id + ")].name").value("Vorher"))
                .andExpect(jsonPath("$.turniere[?(@.id == " + id + ")].teilnehmer").value(2))
                .andExpect(jsonPath("$.angehoben").value(false))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String kennung = JsonPath.read(p, "$.kennung");

        mvc.perform(post("/api/sicherung/zurueckspielen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kennung\":\"" + kennung + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.neustart").value(false))
                .andExpect(jsonPath("$.text").value(containsString("vorgemerkt")));
        mvc.perform(get("/api/sicherung/status")).andExpect(jsonPath("$.vorgemerkt").value(true));

        // Vorher automatisch gesichert (Punkt 4), die laufende Datenbank ist bis zum Neustart unverändert
        try (Stream<Path> s = Files.list(DATEN.resolve("sicherungen"))) {
            assertThat(s.map(x -> x.getFileName().toString())).anyMatch(n -> n.startsWith("apollon-vor-zurueckspielen-"));
        }
        assertThat(jdbc.queryForObject("SELECT name FROM turnier WHERE id = ?", String.class, id)).isEqualTo("Nachher");

        // Tausch an einer Kopie des Datenordners, wie beim Neustart
        Path kopie = Files.createDirectories(DATEN.resolveSibling(DATEN.getFileName() + "-kopie"));
        kopiere(DATEN.resolve(Tausch.ORDNER), kopie.resolve(Tausch.ORDNER));
        Files.writeString(kopie.resolve(Sicherungsdatei.DATENBANK), "heutiger Stand");
        var e = Tausch.fuehreAus(kopie).orElseThrow();
        assertThat(e.fehler()).isNull();
        assertThat(Files.readString(e.alteDatei())).isEqualTo("heutiger Stand");
        try (Connection c = DriverManager.getConnection("jdbc:h2:file:" + url(kopie) + "/apollon;IFEXISTS=TRUE", "apollon", "");
             Statement s = c.createStatement()) {
            assertThat(wert(s, "SELECT name FROM turnier WHERE id = " + id)).isEqualTo("Vorher");
            assertThat(wert(s, "SELECT COUNT(*) FROM teilnehmer WHERE turnier_id = " + id)).isEqualTo("2");
        }
        // 14 M1 Punkt 6: Der Schlüssel des Laptops bleibt, er liegt nicht in der Datenbank
        assertThat(schluessel.lesen(Anbieter.ANTHROPIC)).isEqualTo("sk-ant-test-laptop");
        assertThat(DATEN.resolve(KiSchluesselablage.DATEI)).exists();
    }

    @Test
    void fremdeUndBeschaedigteDateienWerdenAbgelehntUndDieDatenBleiben() throws Exception {
        int vorher = jdbc.queryForObject("SELECT COUNT(*) FROM turnier", Integer.class);

        pruefen(zip("hallo.txt", "Hallo".getBytes())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("keine Sicherung von Apollon")));
        pruefen("kein ZIP, nur Text".getBytes()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("keine Sicherung von Apollon")));
        byte[] echt = sicherung();
        pruefen(Arrays.copyOf(echt, echt.length / 2)).andExpect(status().isBadRequest());
        pruefen(zip(Sicherungsdatei.DATENBANK, "keine Datenbank".getBytes())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("beschädigt")));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM turnier", Integer.class)).isEqualTo(vorher);
        try (Stream<Path> s = Files.list(DATEN.resolve(Tausch.ORDNER))) {
            assertThat(s.filter(Files::isDirectory)).isEmpty();
        }
    }

    @Test
    void pfadeImZipWerdenAbgelehnt() throws Exception {
        pruefen(zip("../" + Sicherungsdatei.DATENBANK, "x".getBytes())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("unerlaubte Pfade")));
        pruefen(zip("unter/" + Sicherungsdatei.DATENBANK, "x".getBytes())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("unerlaubte Pfade")));
        assertThat(DATEN.getParent().resolve(Sicherungsdatei.DATENBANK)).doesNotExist();
    }

    @Test
    void sicherungMitAltemSchemaWirdAngehoben() throws Exception {
        byte[] zip = fremdeDatenbank("alt", "30", false);
        String bis = jdbc.queryForObject("SELECT \"version\" FROM \"flyway_schema_history\" ORDER BY \"installed_rank\" DESC LIMIT 1", String.class);
        pruefen(zip).andExpect(status().isOk())
                .andExpect(jsonPath("$.vonVersion").value("30"))
                .andExpect(jsonPath("$.bisVersion").value(bis))
                .andExpect(jsonPath("$.angehoben").value(true));
    }

    @Test
    void sicherungAusNeuererVersionWirdAbgelehnt() throws Exception {
        pruefen(fremdeDatenbank("neu", null, true)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("neueren Version von Apollon")))
                .andExpect(jsonPath("$.detail").value(containsString("V999")));
    }

    @Test
    void tabletDarfNicht() throws Exception {
        mvc.perform(get("/api/sicherung").with(r -> { r.setRemoteAddr("192.168.178.50"); return r; }))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/sicherung/pruefen").file(new MockMultipartFile("datei", new byte[1]))
                .with(r -> { r.setRemoteAddr("192.168.178.50"); return r; })).andExpect(status().isForbidden());
        mvc.perform(post("/api/sicherung/zurueckspielen").contentType(MediaType.APPLICATION_JSON).content("{}")
                .with(r -> { r.setRemoteAddr("192.168.178.50"); return r; })).andExpect(status().isForbidden());
    }

    /**
     * Baut eine eigene Datenbank wie die eines anderen Laptops und sichert sie.
     *
     * @param bis     Flyway nur bis zu dieser Version, null für alle
     * @param zukunft trägt eine Migration V999 ein, wie eine neuere Programmversion
     */
    private byte[] fremdeDatenbank(String name, String bis, boolean zukunft) throws Exception {
        Path ordner = Files.createDirectories(DATEN.resolveSibling(DATEN.getFileName() + "-" + name));
        String url = "jdbc:h2:file:" + url(ordner) + "/apollon";
        var konfiguration = Flyway.configure().dataSource(url, "apollon", "");
        if (bis != null) konfiguration.target(bis);
        konfiguration.load().migrate();
        Path zip = ordner.resolve("sicherung.zip");
        try (Connection c = DriverManager.getConnection(url, "apollon", ""); Statement s = c.createStatement()) {
            if (zukunft) {
                s.execute("INSERT INTO \"flyway_schema_history\" (\"installed_rank\", \"version\", \"description\", \"type\", \"script\", "
                        + "\"installed_by\", \"installed_on\", \"execution_time\", \"success\") "
                        + "VALUES (999, '999', 'zukunft', 'SQL', 'V999__zukunft.sql', 'apollon', CURRENT_TIMESTAMP, 1, TRUE)");
            }
            s.execute("BACKUP TO '" + zip.toString().replace("'", "''") + "'");
        }
        return Files.readAllBytes(zip);
    }

    private static byte[] zip(String name, byte[] inhalt) throws Exception {
        var aus = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(aus)) {
            z.putNextEntry(new ZipEntry(name));
            z.write(inhalt);
            z.closeEntry();
        }
        return aus.toByteArray();
    }

    private static String wert(Statement s, String sql) throws Exception {
        try (ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getString(1);
        }
    }

    private static void kopiere(Path von, Path nach) throws Exception {
        try (Stream<Path> s = Files.walk(von)) {
            for (Path p : s.sorted(Comparator.naturalOrder()).toList()) {
                Path ziel = nach.resolve(von.relativize(p).toString());
                if (Files.isDirectory(p)) Files.createDirectories(ziel);
                else Files.copy(p, ziel, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
}
