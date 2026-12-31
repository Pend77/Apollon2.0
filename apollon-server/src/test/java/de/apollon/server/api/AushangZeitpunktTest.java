package de.apollon.server.api;

import de.apollon.server.protokoll.AenderungService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Der Aushang liegt nie in der Zukunft. Die Datenbank rundet auf Mikrosekunden, auch nach oben. Bei einer Aushangfrist von
 * 0 Minuten galt sie dadurch im selben Augenblick noch als laufend.
 */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:aushangzeit;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/aushangzeit"})
@AutoConfigureMockMvc
class AushangZeitpunktTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    AenderungService aenderungen;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void liegtNieInDerZukunft() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, "{\"name\":\"Aushang\",\"typ\":\"HALLE\",\"datum\":\"2027-01-16\",\"distanzen\":1}", """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Anna;A;R;w;01.01.1990
                """);
        long id = Long.parseLong(t.basis.substring(t.basis.lastIndexOf('/') + 1));
        for (int i = 0; i < 200; i++) {
            aenderungen.aushang(id, null, true);
            LocalDateTime gespeichert = jdbc.queryForObject("SELECT zeitpunkt FROM aushang ORDER BY id DESC LIMIT 1", LocalDateTime.class);
            assertFalse(gespeichert.isAfter(LocalDateTime.now()), "Aushang in der Zukunft: " + gespeichert);
            assertEquals(0, gespeichert.getNano() % 1_000_000, "nicht abgeschnitten: " + gespeichert);
        }
    }
}
