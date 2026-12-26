package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Einstellungen der KI (07 Aufgabe I1 Punkt 2 und 3). Die Adresse der KI zeigt auf einen geschlossenen Port, so ruft
 * der Test nie das Internet.
 */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:kieinstellung;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/kieinstellung", "apollon.ki.adresse=http://127.0.0.1:1"})
@AutoConfigureMockMvc
class KiEinstellungTest {

    @Autowired
    MockMvc mvc;

    /** Ohne Schlüssel ist die KI nicht eingerichtet. Ein gespeicherter Schlüssel kommt nie zurück. Ohne Netz sagt der Status das. */
    @Test
    void schluesselBleibtImServer() throws Exception {
        mvc.perform(get("/api/ki/status"))
                .andExpect(jsonPath("$.eingerichtet").value(false))
                .andExpect(jsonPath("$.erreichbar").value(false));
        mvc.perform(get("/api/ki/einstellung"))
                .andExpect(jsonPath("$.schluesselGesetzt").value(false))
                .andExpect(jsonPath("$.modell").value("claude-opus-5-5"));

        String antwort = mvc.perform(put("/api/ki/einstellung").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"schluessel\":\"sk-ant-geheim\",\"modell\":\"claude-sonnet-5-5\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schluesselGesetzt").value(true))
                .andReturn().getResponse().getContentAsString(UTF_8);
        assertThat(antwort).doesNotContain("sk-ant-geheim");

        mvc.perform(get("/api/ki/status"))
                .andExpect(jsonPath("$.eingerichtet").value(true))
                .andExpect(jsonPath("$.erreichbar").value(false))
                .andExpect(jsonPath("$.hinweis").value(de.apollon.server.ki.KiFehler.KEIN_NETZ));

        // Ohne Schlüssel in der Anfrage bleibt er, leer löscht ihn
        mvc.perform(put("/api/ki/einstellung").contentType(MediaType.APPLICATION_JSON).content("{\"modell\":\"claude-opus-5-5\",\"proxy\":\"proxy.verein.de:8080\"}"))
                .andExpect(jsonPath("$.schluesselGesetzt").value(true))
                .andExpect(jsonPath("$.proxy").value("proxy.verein.de:8080"));
        // Workspace für Schlüssel der ganzen Organisation (11 L4 Punkt 7), leer heißt ohne
        mvc.perform(put("/api/ki/einstellung").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"modell\":\"claude-opus-5-5\",\"workspace\":\" wrkspc_01AbCdEf \"}"))
                .andExpect(jsonPath("$.workspace").value("wrkspc_01AbCdEf"))
                .andExpect(jsonPath("$.schluesselGesetzt").value(true));
        mvc.perform(put("/api/ki/einstellung").contentType(MediaType.APPLICATION_JSON).content("{\"modell\":\"claude-opus-5-5\",\"workspace\":\"\"}"))
                .andExpect(jsonPath("$.workspace").isEmpty());
        mvc.perform(put("/api/ki/einstellung").contentType(MediaType.APPLICATION_JSON).content("{\"schluessel\":\"\"}"))
                .andExpect(jsonPath("$.schluesselGesetzt").value(false));
    }

    @Test
    void falscheAngaben() throws Exception {
        mvc.perform(put("/api/ki/einstellung").contentType(MediaType.APPLICATION_JSON).content("{\"proxy\":\"http://x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Proxy")));
        mvc.perform(put("/api/ki/einstellung").contentType(MediaType.APPLICATION_JSON).content("{\"schluessel\":\"zwei teile\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/ki/einstellung").contentType(MediaType.APPLICATION_JSON).content("{\"workspace\":\"meiner\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Workspace-ID")));
    }

    /** Ein Tablet kommt an die Einstellungen nicht heran. */
    @Test
    void nurAmLaptop() throws Exception {
        mvc.perform(get("/api/ki/einstellung").with(r -> {
            r.setRemoteAddr("192.0.2.31");
            return r;
        })).andExpect(status().isForbidden());
        mvc.perform(post("/api/ki/test").with(r -> {
            r.setRemoteAddr("192.0.2.31");
            return r;
        })).andExpect(status().isForbidden());
    }
}
