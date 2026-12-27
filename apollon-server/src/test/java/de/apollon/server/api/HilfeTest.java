package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Hilfe im Programm und „Über Apollon“ (07 J1). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:hilfe;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/hilfe"})
@AutoConfigureMockMvc
class HilfeTest {

    /** Nur für Tests im Klassenpfad oder leere Sammelpakete (Starter) ohne eigenen Code. */
    private static final Pattern NUR_TEST = Pattern.compile("^(junit|mockito|assertj|hamcrest|jsonassert|json-path|json-smart|"
            + "accessors-smart|awaitility|xmlunit|byte-buddy-agent|objenesis|opentest4j|apiguardian|android-json|asm|surefire|"
            + "spring-test|spring-boot-test|spring-boot-webmvc-test|spring-boot-resttestclient|spring-boot-starter|apollon-).*");

    @Autowired
    MockMvc mvc;

    @Test
    void seitenDerHilfeLassenSichDirektOeffnen() throws Exception {
        for (String seite : List.of("/hilfe", "/hilfe/turnier", "/ueber")) {
            mvc.perform(get(seite)).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        }
    }

    @Test
    void ueberApollonNenntVersionUndDatenverzeichnisNurAmLaptop() throws Exception {
        mvc.perform(get("/api/system/programm")).andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(matchesPattern("\\d+\\.\\d+.*")))
                .andExpect(jsonPath("$.datenverzeichnis").value(endsWith("hilfe")))
                .andExpect(jsonPath("$.datenbankstand").value(matchesPattern("\\d+")));
        mvc.perform(get("/api/system/programm").with(r -> {
            r.setRemoteAddr("192.0.2.31");
            return r;
        })).andExpect(status().isForbidden());
    }

    @Test
    void eigeneLizenzLiegtBei() throws Exception {
        String text = mvc.perform(get("/anleitung/LICENSE")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(text).startsWith("MIT No Attribution").contains("Die Mitwirkenden von Apollon Neu");
    }

    @Test
    void jedeMitgelieferteBibliothekStehtInDerListeDerLizenzen() throws Exception {
        String liste = Files.readString(Path.of("../apollon-web/public/anleitung/lizenzen.md"));
        List<String> fehlt = Stream.of(System.getProperty("java.class.path").split(Pattern.quote(java.io.File.pathSeparator)))
                .filter(p -> p.endsWith(".jar"))
                .map(p -> Path.of(p).getFileName().toString().replaceAll("-\\d[\\w.\\-]*\\.jar$", ""))
                .filter(n -> !NUR_TEST.matcher(n).matches())
                .filter(n -> !liste.contains("| " + n + " |"))
                .toList();
        assertThat(System.getProperty("java.class.path")).contains("openpdf");
        assertThat(fehlt).isEmpty();
    }
}
