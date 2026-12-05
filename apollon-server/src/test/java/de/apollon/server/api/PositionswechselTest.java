package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe C2: Positionswechsel auf dem Monitor. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:positionswechsel;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/positionswechsel"})
@AutoConfigureMockMvc
class PositionswechselTest {

    @Autowired
    MockMvc mvc;

    private TestTurnier turnier(String name) throws Exception {
        return TestTurnier.mit(mvc, """
                {"name":"%s","typ":"HALLE","datum":"2026-12-12",
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"HERREN","geschlecht":"MAENNLICH"}]}
                """.formatted(name), """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Anna;A;Recurve;m;01.01.1990
                Bert;B;Recurve;m;01.01.1990
                Carl;C;Recurve;m;01.01.1990
                """);
    }

    private static String eintrag(TestTurnier t, String vorname, String pfeile) {
        return "{\"teilnehmerId\":" + t.ids.get(vorname) + ",\"pfeile\":[\"" + pfeile.replace(" ", "\",\"") + "\"],\"version\":null}";
    }

    /** Wechsel eines Schützen im Monitor, nach Name. */
    private static Map<String, Object> zeile(String monitor, String name) {
        List<Map<String, Object>> z = JsonPath.read(monitor, "$.klassen[0].zeilen[?(@.name == '" + name + "')]");
        return z.get(0);
    }

    /** Drei Schützen, nach Passe 2 überholt B den A. A runter, B hoch, C gleich. */
    @Test
    void nachPasseZweiUeberholtBDenA() throws Exception {
        TestTurnier t = turnier("Pfeile");
        // Passe 1: A 30, B 27, C 20. Passe 2: A 21, B 30, C 20. Danach B 57, A 51, C 40.
        mvc.perform(put(t.basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[" + eintrag(t, "Anna", "10 10 10 7 7 7") + ","
                                + eintrag(t, "Bert", "9 9 9 10 10 10") + "," + eintrag(t, "Carl", "7 7 6 7 7 6") + "]}"))
                .andExpect(status().isOk());
        String m = t.json(t.basis + "/monitor");
        assertEquals("RUNTER", zeile(m, "Anna A").get("trend"));
        assertEquals(1, zeile(m, "Anna A").get("plaetzeVeraendert"));
        assertEquals("HOCH", zeile(m, "Bert B").get("trend"));
        assertEquals("GLEICH", zeile(m, "Carl C").get("trend"));
        assertEquals(0, zeile(m, "Carl C").get("plaetzeVeraendert"));
    }

    /** Nach der ersten Passe gibt es noch keinen Vorstand, also kein Zeichen. */
    @Test
    void nachDerErstenPasseKeinZeichen() throws Exception {
        TestTurnier t = turnier("Erste Passe");
        mvc.perform(put(t.basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[" + eintrag(t, "Anna", "10 10 10") + ","
                                + eintrag(t, "Bert", "9 9 9") + "," + eintrag(t, "Carl", "7 7 6") + "]}"))
                .andExpect(status().isOk());
        String m = t.json(t.basis + "/monitor");
        List<Object> trends = JsonPath.read(m, "$.klassen[0].zeilen[*].trend");
        assertEquals(3, trends.size());
        trends.forEach(x -> assertEquals(null, x));
    }

    /** Nur Summen: Vergleich mit dem vorigen abweichenden Abruf, den der Server im Speicher hält (C2.4). */
    @Test
    void nurSummenGegenDenVorigenAbruf() throws Exception {
        TestTurnier t = turnier("Summen");
        t.ergebnis("Anna", 1, 250, 10, 5);
        t.ergebnis("Bert", 1, 240, 8, 5);
        String erst = t.json(t.basis + "/monitor");
        assertEquals(null, zeile(erst, "Anna A").get("trend"));

        t.ergebnis("Carl", 1, 260, 12, 5);
        String dann = t.json(t.basis + "/monitor");
        assertEquals("RUNTER", zeile(dann, "Anna A").get("trend"));
        assertEquals("RUNTER", zeile(dann, "Bert B").get("trend"));
        assertEquals(null, zeile(dann, "Carl C").get("trend"));
        // ein weiterer Abruf ohne Änderung behält die Pfeile
        assertEquals("RUNTER", zeile(t.json(t.basis + "/monitor"), "Anna A").get("trend"));
    }
}
