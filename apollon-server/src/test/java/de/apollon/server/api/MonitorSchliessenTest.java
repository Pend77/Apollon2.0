package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.io.InputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 14 M22 Fund P14: Schließt jemand den Monitor, ist das kein Fehler. Braucht einen echten Server, MockMvc trennt nie. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.datasource.url=jdbc:h2:mem:monitorschliessen;DB_CLOSE_DELAY=-1",
                "apollon.datenverzeichnis=target/testdaten/monitorschliessen"})
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class MonitorSchliessenTest {

    @Autowired
    MockMvc mvc;
    @LocalServerPort
    int port;

    @Test
    void schliessenHinterlaesstKeinenFehlerImLog(CapturedOutput log) throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Monitor","typ":"HALLE","datum":"2026-12-12",
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Anton;Adler;Recurve;m;01.01.1990
                """);
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.getOutputStream().write(("GET " + t.basis + "/monitor/strom HTTP/1.1\r\nHost: localhost\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            InputStream in = s.getInputStream();
            assertTrue(new String(in.readNBytes(12), StandardCharsets.US_ASCII).endsWith("200"));
            // Hart trennen, wie ein geschlossenes Browserfenster
            s.setSoLinger(true, 0);
        }
        assertEquals(1, offen(t));
        // Eine Änderung, damit der Strom in die getrennte Verbindung schreibt
        mvc.perform(put(t.basis + "/monitor/einstellung").contentType("application/json")
                .content("{\"ansicht\":\"AUTOMATISCH\",\"meldung\":\"Pause\",\"tempo\":40,\"naechsteStartgruppe\":false}"))
                .andExpect(status().isOk());
        for (int i = 0; i < 100 && offen(t) > 0; i++) Thread.sleep(100);
        assertEquals(0, offen(t));
        // Der Server räumt die Verbindung in einem eigenen Thread ab
        Thread.sleep(1000);
        assertFalse(log.getAll().contains("Exception"), log.getAll());
    }

    private int offen(TestTurnier t) throws Exception {
        return JsonPath.read(t.json(t.basis + "/monitor/einstellung"), "$.offen");
    }
}
