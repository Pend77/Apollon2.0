package de.apollon.server.api;

import de.apollon.server.sicherung.AutoSicherung;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Automatische Sicherung (14 M2). Der Zeitplan steht im Test auf einer Stunde, gesichert wird von Hand über denselben
 * Weg wie der Zeitplan.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AutoSicherungTest {

    static final Path DATEN = Path.of("target/testdaten/autosicherung-" + System.nanoTime()).toAbsolutePath();

    @DynamicPropertySource
    static void einstellungen(DynamicPropertyRegistry r) {
        r.add("apollon.datenverzeichnis", DATEN::toString);
        r.add("spring.datasource.url", () -> "jdbc:h2:file:" + DATEN.toString().replace('\\', '/') + "/apollon;DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0");
        r.add("apollon.sicherung.abstand-ms", () -> "3600000");
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    AutoSicherung automatisch;
    @org.springframework.beans.factory.annotation.Value("${spring.datasource.username}")
    String benutzer;
    @org.springframework.beans.factory.annotation.Value("${spring.datasource.password:}")
    String passwort;

    private long anzahl() throws Exception {
        Path ordner = DATEN.resolve("sicherungen");
        if (!Files.isDirectory(ordner)) return 0;
        try (Stream<Path> s = Files.list(ordner)) {
            return s.filter(p -> p.getFileName().toString().startsWith("apollon-auto-")).count();
        }
    }

    private void aenderung(String name) throws Exception {
        mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"%s","typ":"HALLE","datum":"2027-01-16","distanzen":1,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """.formatted(name))).andExpect(status().isCreated());
    }

    @Test
    void nurNachEinerAenderungUndMitZweitemOrdner() throws Exception {
        automatisch.sichereWennGeaendert();
        long vorher = anzahl();

        // Ohne Änderung keine neue Datei, Lesen zählt nicht
        mvc.perform(get("/api/wizard/turnier/liste")).andExpect(status().isOk());
        assertThat(automatisch.sichereWennGeaendert()).isFalse();
        assertThat(anzahl()).isEqualTo(vorher);

        Thread.sleep(1100); // sonst dieselbe Sekunde wie die Sicherung davor, auch aus einem anderen Test
        aenderung("Erstes");
        assertThat(automatisch.sichereWennGeaendert()).isTrue();
        assertThat(anzahl()).isEqualTo(vorher + 1);
        assertThat(automatisch.sichereWennGeaendert()).isFalse();

        // Zweiter Ordner fehlt (Stick abgezogen): Hinweis, die Hauptsicherung klappt trotzdem
        Path stick = DATEN.resolveSibling(DATEN.getFileName() + "-stick");
        mvc.perform(put("/api/sicherung/automatisch").contentType(MediaType.APPLICATION_JSON)
                .content("{\"zweitordner\":\"" + stick.toString().replace("\\", "\\\\") + "\"}")).andExpect(status().isOk());
        Thread.sleep(1100); // neuer Dateiname, er trägt die Sekunde
        aenderung("Zweites");
        assertThat(automatisch.sichereWennGeaendert()).isTrue();
        assertThat(anzahl()).isEqualTo(vorher + 2);
        mvc.perform(get("/api/sicherung/hinweis")).andExpect(jsonPath("$.text").value(containsString("USB-Stick")));

        // Stick wieder da: Kopie liegt dort, Hinweis weg
        Files.createDirectories(stick);
        Thread.sleep(1100);
        aenderung("Drittes");
        assertThat(automatisch.sichereWennGeaendert()).isTrue();
        try (Stream<Path> s = Files.list(stick)) {
            assertThat(s.map(p -> p.getFileName().toString())).anyMatch(n -> n.startsWith("apollon-auto-") && n.endsWith(".zip"));
        }
        mvc.perform(get("/api/sicherung/hinweis")).andExpect(jsonPath("$.text").doesNotExist());

        // Liste mit Größe, und aus der Liste lässt sich prüfen wie beim Hochladen
        String name = automatisch.stand().sicherungen().get(0).name();
        mvc.perform(get("/api/sicherung/automatisch"))
                .andExpect(jsonPath("$.sicherungen[0].name").value(name))
                .andExpect(jsonPath("$.sicherungen[0].groesse").isNumber());
        mvc.perform(post("/api/sicherung/automatisch/" + name + "/pruefen")).andExpect(status().isOk())
                .andExpect(jsonPath("$.turniere[?(@.name == 'Drittes')]").exists());
        mvc.perform(post("/api/sicherung/automatisch/..%2Fapollon.mv.db/pruefen")).andExpect(status().is4xxClientError());
    }

    /** 14 M21: Die Liga steckt in derselben Datei, eine Änderung an ihr löst die Sicherung aus. */
    @Test
    void ligaIstInDerSicherung() throws Exception {
        automatisch.sichereWennGeaendert();
        Thread.sleep(1100);
        mvc.perform(post("/api/liga").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Gesicherte Liga","saison":2026,"bogenklasse":"RECURVE","mannschaften":[{"name":"A","setzplatz":1},{"name":"B","setzplatz":2}],"tage":[{}]}
                """)).andExpect(status().isCreated());
        assertThat(automatisch.sichereWennGeaendert()).isTrue();
        Path zip = DATEN.resolve("sicherungen").resolve(automatisch.stand().sicherungen().get(0).name());
        Path kopie = Files.createDirectories(DATEN.resolve("kopie"));
        try (var z = new java.util.zip.ZipInputStream(Files.newInputStream(zip))) {
            assertThat(z.getNextEntry().getName()).isEqualTo("apollon.mv.db");
            Files.copy(z, kopie.resolve("apollon.mv.db"));
        }
        try (var c = java.sql.DriverManager.getConnection("jdbc:h2:file:" + kopie.toString().replace('\\', '/') + "/apollon", benutzer, passwort);
             var rs = c.createStatement().executeQuery("SELECT l.name, COUNT(*) FROM liga l JOIN liga_mannschaft m ON m.liga_id = l.id GROUP BY l.name")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString(1)).isEqualTo("Gesicherte Liga");
            assertThat(rs.getInt(2)).isEqualTo(2);
        }
    }

    @Test
    void zweiterOrdnerNichtImDatenordnerUndMitLaufwerk() throws Exception {
        mvc.perform(put("/api/sicherung/automatisch").contentType(MediaType.APPLICATION_JSON).content("{\"zweitordner\":\"Sicherungen\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(containsString("Laufwerk")));
        mvc.perform(put("/api/sicherung/automatisch").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"zweitordner\":\"" + DATEN.resolve("x").toString().replace("\\", "\\\\") + "\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(containsString("nicht im Datenordner")));
    }
}
