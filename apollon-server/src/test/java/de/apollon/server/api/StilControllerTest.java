package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import de.apollon.server.ApollonApplication;
import de.apollon.server.sicherung.Tausch;
import de.apollon.server.stil.StilService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 22 N1: eigener Stil über die echte API, mit einer Datei-Datenbank wie im fertigen Programm. */
@SpringBootTest
@AutoConfigureMockMvc
class StilControllerTest {

    static final Path DATEN = Path.of("target/testdaten/stil-" + System.nanoTime()).toAbsolutePath();

    private static final RequestPostProcessor TABLET = r -> {
        r.setRemoteAddr("192.0.2.31");
        return r;
    };

    @DynamicPropertySource
    static void einstellungen(DynamicPropertyRegistry r) {
        r.add("apollon.datenverzeichnis", DATEN::toString);
        r.add("spring.datasource.url", () -> "jdbc:h2:file:" + DATEN.toString().replace('\\', '/') + "/apollon;DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0");
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void standard() {
        jdbc.update("DELETE FROM stil");
        jdbc.update("INSERT INTO stil (id) VALUES (1)");
    }

    private static String stil(boolean oberflaeche, String akzent, boolean monitor, String text) {
        return """
                {"oberflaeche":{"eigen":%s,"akzent":"%s","grund":"#fdf6e3","schriftart":"VERDANA","stufe":"GROSS"},
                 "monitor":{"eigen":%s,"grund":"#ffffff","karte":"#f4f4f4","text":"%s","ueberschrift":"#0a5c2e","hervorhebung":"#8a0020","stufe":"SEHR_GROSS"}}
                """.formatted(oberflaeche, akzent, monitor, text);
    }

    private ResultActions speichern(String json) throws Exception {
        return mvc.perform(put("/api/stil").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String css() throws Exception {
        return mvc.perform(get("/stil.css").with(TABLET)).andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("text/css"))
                .andExpect(header().string("Cache-Control", "no-store")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void ohneEigenenStilIstDieDateiLeer() throws Exception {
        assertThat(css()).isEmpty();
        mvc.perform(get("/api/stil")).andExpect(jsonPath("$.stil.oberflaeche.eigen").value(false)).andExpect(jsonPath("$.stil.monitor.eigen").value(false))
                .andExpect(jsonPath("$.standard.oberflaeche.akzent").value("#0062cc")).andExpect(jsonPath("$.schriftarten.length()").value(5))
                .andExpect(jsonPath("$.stufen.length()").value(3));
        mvc.perform(get("/stil")).andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void oberflaecheUndMonitorSchaltenGetrenntUndDieWerteBleibenGemerkt() throws Exception {
        speichern(stil(true, "#7a0019", false, "#111111")).andExpect(status().isOk());
        assertThat(css()).contains("--ds-akzent: #7a0019;", "--ds-schriftart: Verdana", "--ds-stufe: 1.1;").doesNotContain("--mo-");
        speichern(stil(false, "#7a0019", true, "#111111")).andExpect(status().isOk());
        assertThat(css()).contains("--mo-grund: #ffffff;", "--mo-stufe: 1.2;").doesNotContain("--ds-akzent", "--ds-stufe");
        speichern(stil(false, "#7a0019", false, "#111111")).andExpect(status().isOk());
        assertThat(css()).isEmpty();
        mvc.perform(get("/api/stil")).andExpect(jsonPath("$.stil.oberflaeche.akzent").value("#7a0019"));
    }

    @Test
    void falscheUndSchlechtLesbareWerteWerdenAbgelehnt() throws Exception {
        speichern(stil(true, "red", false, "#111111")).andExpect(status().isBadRequest());
        speichern(stil(true, "#fff;} body {display:none", false, "#111111")).andExpect(status().isBadRequest());
        speichern(stil(true, "#7a0019", false, "#111111").replace("VERDANA", "url(x)")).andExpect(status().isBadRequest());
        speichern(stil(true, "#7a0019", false, "#111111").replace("SEHR_GROSS", "99")).andExpect(status().isBadRequest());
        speichern("{}").andExpect(status().isBadRequest());
        speichern(stil(true, "#ffd60a", false, "#111111")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("Links auf weißen Karten")));
        speichern(stil(false, "#7a0019", true, "#eeeeee")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("Monitor, Text auf dem Hintergrund")));
        assertThat(css()).isEmpty();
        mvc.perform(post("/api/stil/pruefen").contentType(MediaType.APPLICATION_JSON).content(stil(true, "#ffd60a", true, "#111111")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.oberflaeche.probleme.length()").value(1))
                .andExpect(jsonPath("$.oberflaeche.token['--ds-auf-fuellung']").value("#000000")).andExpect(jsonPath("$.monitor.probleme.length()").value(0));
    }

    @Test
    void tabletDarfLesenAberNichtAendern() throws Exception {
        mvc.perform(get("/stil.css").with(TABLET)).andExpect(status().isOk());
        mvc.perform(put("/api/stil").with(TABLET).contentType(MediaType.APPLICATION_JSON).content(stil(true, "#7a0019", false, "#111111")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/stil").with(TABLET)).andExpect(status().isForbidden());
        assertThat(css()).isEmpty();
    }

    /** Eine von Hand geänderte Sicherung darf nichts anderes als Farben in die Datei bringen. */
    @Test
    void verbogeneWerteInDerDatenbankErgebenDenStandard() throws Exception {
        jdbc.update("UPDATE stil SET oberflaeche_eigen = TRUE, akzent = '}*{x:y'");
        assertThat(css()).isEmpty();
        jdbc.update("UPDATE stil SET akzent = '#7a0019', schriftart = 'FREMD'");
        assertThat(css()).isEmpty();
    }

    @Test
    void giltNachSichernZurueckspielenUndNeustart() throws Exception {
        speichern(stil(true, "#7a0019", true, "#111111")).andExpect(status().isOk());
        String vorher = css();
        byte[] zip = mvc.perform(get("/api/sicherung")).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        speichern(stil(false, "#7a0019", false, "#111111")).andExpect(status().isOk());

        String p = mvc.perform(multipart("/api/sicherung/pruefen").file(new MockMultipartFile("datei", "sicherung.zip", "application/zip", zip)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        mvc.perform(post("/api/sicherung/zurueckspielen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"kennung\":\"" + JsonPath.read(p, "$.kennung") + "\"}")).andExpect(status().isOk());

        // Der Tausch an einer Kopie des Ordners, danach startet das Programm darauf neu (wie SicherungTest)
        Path kopie = Files.createDirectories(DATEN.resolveSibling(DATEN.getFileName() + "-kopie"));
        try (Stream<Path> s = Files.walk(DATEN.resolve(Tausch.ORDNER))) {
            for (Path x : s.sorted(Comparator.naturalOrder()).toList()) {
                Path ziel = kopie.resolve(DATEN.relativize(x).toString());
                if (Files.isDirectory(x)) Files.createDirectories(ziel);
                else Files.copy(x, ziel);
            }
        }
        Files.deleteIfExists(DATEN.resolve(Tausch.ORDNER).resolve("vorgemerkt"));
        Files.writeString(kopie.resolve("apollon.mv.db"), "heutiger Stand");
        assertThat(Tausch.fuehreAus(kopie).orElseThrow().fehler()).isNull();
        for (int start = 1; start <= 2; start++) {
            try (var neu = new SpringApplicationBuilder(ApollonApplication.class).web(WebApplicationType.NONE)
                    .run("--apollon.datenverzeichnis=" + kopie.toString().replace('\\', '/'))) {
                assertThat(neu.getBean(StilService.class).css()).as("Start " + start).isEqualTo(vorher).isNotEmpty();
            }
        }
    }
}
