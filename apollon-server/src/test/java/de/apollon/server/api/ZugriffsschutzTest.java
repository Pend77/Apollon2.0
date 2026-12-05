package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Turnierleitung nur am Laptop, Tablets und Handys im WLAN nur Eingabe und Monitor (README „Sicherheit“). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:zugriff;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/zugriff"})
@AutoConfigureMockMvc
class ZugriffsschutzTest {

    @Autowired
    MockMvc mvc;

    /** Ein Tablet im WLAN (Adresse aus dem Bereich, den die Fritzbox vergibt). */
    private static final RequestPostProcessor TABLET = r -> {
        r.setRemoteAddr("192.0.2.31");
        return r;
    };

    private TestTurnier turnier() throws Exception {
        return TestTurnier.mit(mvc, """
                {"name":"Zugriff","typ":"HALLE","datum":"2026-12-12",
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Anton;Adler;Recurve;m;01.01.1990
                """);
    }

    @Test
    void tabletDarfErfassenUndMonitorSehen() throws Exception {
        TestTurnier t = turnier();
        mvc.perform(get("/api/wizard/turnier/liste").with(TABLET)).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/eingabe").with(TABLET)).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/eingabe/1/1").with(TABLET)).andExpect(status().isOk());
        mvc.perform(put(t.basis + "/eingabe/1/1").with(TABLET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + t.ids.get("Anton")
                                + ",\"pfeile\":[\"10\",\"9\",\"8\"],\"version\":null}]}"))
                .andExpect(status().isOk());
        mvc.perform(get(t.basis + "/monitor").with(TABLET)).andExpect(status().isOk());
        mvc.perform(get("/api/system/zugriff").with(TABLET)).andExpect(jsonPath("$.laptop").value(false));
    }

    @Test
    void tabletDarfKeineTurnierleitung() throws Exception {
        TestTurnier t = turnier();
        mvc.perform(get(t.basis + "/teilnehmer").with(TABLET)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail", containsString("nur am Laptop")));
        mvc.perform(get(t.basis).with(TABLET)).andExpect(status().isForbidden());
        mvc.perform(post("/api/wizard/turnier").with(TABLET).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete(t.basis + "/eingabe/1").with(TABLET)).andExpect(status().isForbidden());
        mvc.perform(put(t.basis + "/monitor/einstellung").with(TABLET).contentType(MediaType.APPLICATION_JSON)
                .content("{\"ansicht\":\"VORLAUF\",\"tempo\":40}")).andExpect(status().isForbidden());
        mvc.perform(get(t.basis + "/zettel").with(TABLET)).andExpect(status().isForbidden());
    }

    /** Am Laptop geht alles, auch über die eigene Adresse. */
    @Test
    void laptopDarfAlles() throws Exception {
        TestTurnier t = turnier();
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(status().isOk());
        mvc.perform(get("/api/system/zugriff")).andExpect(jsonPath("$.laptop").value(true));
        org.junit.jupiter.api.Assertions.assertTrue(de.apollon.server.web.Zugriffsschutz.laptop("::1"));
        org.junit.jupiter.api.Assertions.assertTrue(de.apollon.server.web.Zugriffsschutz.laptop(
                java.net.InetAddress.getLocalHost().getHostAddress()));
    }
}
