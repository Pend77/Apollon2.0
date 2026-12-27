package de.apollon.server.api;

import de.apollon.server.upload.FtpTestserver;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ergebnisse ins Internet stellen (14 M16), Zugang und Regeln. Die Verbindung selbst prüft FtpVersandTest. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:upload;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class UploadTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    private ResultActions speichern(String json) throws Exception {
        return mvc.perform(put("/api/upload").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions laden(String name) throws Exception {
        return mvc.perform(post("/api/upload/ergebnisse").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"html\":\"<p>Ä</p>\"}"));
    }

    @Test
    void zugangSpeichernUndHochladen() throws Exception {
        try (FtpTestserver s = new FtpTestserver(null)) {
            String zugang = "{\"server\":\"ftp://localhost/\",\"port\":" + s.port() + ",\"verschluesselt\":false,\"benutzer\":\"verein\","
                    + "\"ordner\":\"/htdocs/bogen\",\"webadresse\":\"https://verein.example/bogen/\"%s}";
            speichern(zugang.formatted(",\"passwort\":\"geheim-ü\"")).andExpect(status().isOk()).andExpect(jsonPath("$.server").value("localhost"))
                    .andExpect(jsonPath("$.bereit").value(true)).andExpect(content().string(org.hamcrest.Matchers.not(containsString("geheim"))));
            // Ohne neues Passwort bleibt das alte
            speichern(zugang.formatted("")).andExpect(jsonPath("$.passwortGesetzt").value(true));
            mvc.perform(post("/api/upload/test")).andExpect(status().isNoContent());
            laden("kreis-2027.html").andExpect(status().isOk()).andExpect(jsonPath("$.adresse").value("https://verein.example/bogen/kreis-2027.html"));
            assertThat(s.dateien).containsEntry("/htdocs/bogen/kreis-2027.html", "<p>Ä</p>");
            assertThat(jdbc.queryForList("SELECT * FROM upload_einstellung").toString()).doesNotContain("geheim");
            laden("../index.php").andExpect(status().isBadRequest());
            // Ein anderer Server bekommt das gespeicherte Passwort nicht
            speichern("{\"server\":\"127.0.0.1\",\"port\":" + s.port() + ",\"verschluesselt\":false,\"benutzer\":\"verein\"}")
                    .andExpect(jsonPath("$.passwortGesetzt").value(false));
            laden("a.html").andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("Zugang in den Einstellungen")));
        }
    }

    @Test
    void falscheAngabenUndTablets() throws Exception {
        speichern("{\"server\":\"ftp server\",\"benutzer\":\"a\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("Wie heißt der Server?")));
        speichern("{\"server\":\"ftp.verein.de\",\"benutzer\":\"a\\r\\nDELE x\"}").andExpect(status().isBadRequest());
        mvc.perform(get("/api/upload").with(r -> {
            r.setRemoteAddr("192.168.178.50");
            return r;
        })).andExpect(status().isForbidden());
    }
}
