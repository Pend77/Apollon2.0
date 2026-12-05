package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe B6: Turniere nach der DFBV-Sportordnung (IFAA) über die echte API. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:ifaaturnier;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/ifaaturnier"})
@AutoConfigureMockMvc
class IfaaTurnierTest {

    @Autowired
    MockMvc mvc;

    private static String pfeile(int anzahl, String wert, int rest, String restwert) {
        List<String> p = new ArrayList<>(Collections.nCopies(anzahl, "\"" + wert + "\""));
        p.addAll(Collections.nCopies(rest, "\"" + restwert + "\""));
        return String.join(",", p);
    }

    private void schiesse(TestTurnier t, String vorname, int distanz, String pfeile) throws Exception {
        long id = t.ids.get(vorname);
        mvc.perform(put(t.basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":" + distanz + ",\"eintraege\":[{\"teilnehmerId\":" + id + ",\"pfeile\":["
                                + pfeile + "],\"version\":null}]}"))
                .andExpect(status().isOk());
    }

    /** DFBV 7.1.4: Halle 240 zu 240, mehr Treffer gewinnt, obwohl der andere mehr X hat. Entfernung in Yards. */
    @Test
    void halleMehrTrefferGewinnt() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DFBV Halle","typ":"HALLE","regelwerk":"IFAA","runde":"HALLE","datum":"2026-12-12",
                 "klassen":[{"bogenklasse":"BB_R","altersgruppe":"ERWACHSENE","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum;Passnummer
                Xaver;X;Barebow Recurve;m;01.01.1980;111
                Tim;T;Barebow Recurve;m;01.01.1980;222
                """);
        String scheibe = t.json(t.basis + "/eingabe/1/1");
        assertEquals(30, (int) JsonPath.read(scheibe, "$.schuetzen[0].pfeileProDistanz"));
        // Xaver 24 mal X, 6 Fehler: 120 mit 24 Treffern. Tim 20 mal 5 und 10 mal 2: 120 mit 30 Treffern
        for (int d = 1; d <= 2; d++) {
            schiesse(t, "Xaver", d, pfeile(24, "5X", 6, "M"));
            schiesse(t, "Tim", d, pfeile(20, "5", 10, "2"));
        }
        String e = t.json(t.basis + "/ergebnisse");
        assertEquals(List.of("Tim", "Xaver"), JsonPath.read(e, "$.klassen[0].zeilen[*].vorname"));
        assertEquals(List.of(240, 240), JsonPath.read(e, "$.klassen[0].zeilen[*].ringe"));
        assertEquals(2, (int) JsonPath.read(e, "$.klassen[0].zeilen[1].platz"));

        String plan = t.json(t.basis + "/scheibenplan");
        assertEquals("yd", JsonPath.read(plan, "$.entfernungEinheit"));
        assertEquals(20, (int) JsonPath.read(plan, "$.durchgaenge[0].scheiben[0].entfernung"));
    }

    /** DFBV 6.10.2 und 6.10.3: Gaststarter in der Ergebnisliste, Hinweis ohne Mitgliedsnummer. */
    @Test
    void gaststarterUndMitgliedsnummer() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DFBV Feld","typ":"FELD","regelwerk":"IFAA","runde":"FELD","datum":"2026-07-11",
                 "klassen":[{"bogenklasse":"LB","altersgruppe":"ERWACHSENE","geschlecht":"WEIBLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Gisela;G;Longbow;w;01.01.1980
                """);
        long id = t.ids.get("Gisela");
        String liste = t.json(t.basis + "/teilnehmer");
        List<String> hinweise = JsonPath.read(liste, "$.teilnehmer[0].hinweise");
        assertTrue(hinweise.stream().anyMatch(h -> h.contains("Score Card")), hinweise.toString());
        assertFalse(JsonPath.<Boolean>read(liste, "$.teilnehmer[0].gaststarter"));

        mvc.perform(put(t.basis + "/teilnehmer/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gaststarter\":true,\"passnummer\":\"4711\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gaststarter").value(true))
                .andExpect(jsonPath("$.klasse").value("Longbow Damen"));
        String nachher = t.json(t.basis + "/teilnehmer");
        List<String> h2 = JsonPath.read(nachher, "$.teilnehmer[0].hinweise");
        assertFalse(h2.stream().anyMatch(h -> h.contains("Score Card")), h2.toString());

        schiesse(t, "Gisela", 1, pfeile(4, "5X", 0, "M"));
        String e = t.json(t.basis + "/ergebnisse");
        assertTrue(JsonPath.<Boolean>read(e, "$.klassen[0].zeilen[0].gaststarter"));
    }

    /** DFBV 4: Alter am ersten Wettkampftag. Wird die Schülerin am Tag danach 13, startet sie noch als Schülerin. */
    @Test
    void alterAmErstenWettkampftag() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DFBV 3D","typ":"DREI_D","regelwerk":"IFAA","runde":"DOPPELHUNTER","datum":"2026-05-09",
                 "klassen":[{"bogenklasse":"BH_R","altersgruppe":"SCHUELER","geschlecht":"WEIBLICH"},
                            {"bogenklasse":"BH_R","altersgruppe":"JUNIOREN","geschlecht":"WEIBLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum;Passnummer
                Sina;S;Bowhunter Recurve;w;10.05.2013;5
                """);
        String liste = t.json(t.basis + "/teilnehmer");
        assertEquals("Bowhunter Recurve Schüler Mädchen", JsonPath.read(liste, "$.teilnehmer[0].klasse"));
        // Doppelhunter: Kill und Wound ergeben 15
        schiesse(t, "Sina", 1, pfeile(1, "10", 1, "5"));
        String scheibe = t.json(t.basis + "/eingabe/1/1");
        assertEquals(15, (int) JsonPath.read(scheibe, "$.schuetzen[0].ergebnisse[0].ringe"));
    }
}
