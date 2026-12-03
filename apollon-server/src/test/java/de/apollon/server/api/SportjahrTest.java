package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 06_Umsetzung_Review Aufgaben 6, 9, 10 und 11: Sportjahr = Kalenderjahr (SpO 0.1.5), Ebene der Meisterschaft
 * und Höhermeldung (SpO 0.7.1.1).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:sportjahr;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class SportjahrTest {

    @Autowired
    MockMvc mvc;

    /** Lena 2027 Jugend (2026 Schüler A), Paul Jugend, Max, Jan und Tim Junioren. */
    private static final String CSV = """
            Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
            Lena;Jung;BSC;R;m;01.04.2012
            Paul;Jung;BSC;R;m;05.05.2010
            Max;Alt;BSC;R;m;05.05.2008
            Jan;Alt;BSC;R;m;06.06.2008
            Tim;Alt;BSC;R;m;07.07.2008
            """;

    private TestTurnier turnier(String datum, Boolean folgendes) throws Exception {
        return TestTurnier.mit(mvc, """
                {"name":"Sportjahr","typ":"HALLE","datum":"%s","distanzen":2,"meisterschaft":true,"ebene":"KREIS",
                 "folgendesSportjahr":%s}
                """.formatted(datum, folgendes), CSV);
    }

    private TestTurnier mitMannschaft(String regel) throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Mannschaft","typ":"HALLE","datum":"2027-01-16","distanzen":2,"mannschaften":true,
                 "mannschaftsregel":"%s"}
                """.formatted(regel), CSV);
        mvc.perform(post(t.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"BSC Junioren\",\"teilnehmer\":[" + t.ids.get("Max") + "," + t.ids.get("Jan") + ","
                        + t.ids.get("Tim") + "]}")).andExpect(status().isCreated());
        return t;
    }

    private String klasse(TestTurnier t, String vorname) throws Exception {
        String liste = t.json(t.basis + "/teilnehmer");
        return com.jayway.jsonpath.JsonPath.<java.util.List<String>>read(liste,
                "$.teilnehmer[?(@.vorname == '" + vorname + "')].klasse").get(0);
    }

    private org.springframework.test.web.servlet.ResultActions hoehermelden(TestTurnier t, String vorname, String ak)
            throws Exception {
        return mvc.perform(put(t.basis + "/teilnehmer/" + t.ids.get(vorname) + "/hoehermeldung")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"altersklasse\":" + (ak == null ? "null" : "\"" + ak + "\"") + "}"));
    }

    @Test
    void imNovemberGiltDasLaufendeSportjahr() throws Exception {
        TestTurnier t = turnier("2026-11-15", null);
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.sportjahr").value(2026));
        assertEquals("Recurve Schüler A", klasse(t, "Lena"));
    }

    @Test
    void mitKlassenDesFolgendenSportjahres() throws Exception {
        TestTurnier t = turnier("2026-11-15", true);
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.sportjahr").value(2027));
        assertEquals("Recurve Jugend", klasse(t, "Lena"));
    }

    /** SpO 0.1.5: nur unterhalb der Landesmeisterschaft und von Oktober bis Dezember. */
    @Test
    void vorschlagNachEbeneUndMonat() throws Exception {
        mvc.perform(get("/api/wizard/turnier/vorschlag/sportjahr?datum=2026-11-15&ebene=KREIS"))
                .andExpect(jsonPath("$.sportjahr").value(2026))
                .andExpect(jsonPath("$.folgendesSportjahr").value(true))
                .andExpect(jsonPath("$.folgendes").value(2027));
        mvc.perform(get("/api/wizard/turnier/vorschlag/sportjahr?datum=2026-11-15&ebene=LAND"))
                .andExpect(jsonPath("$.folgendesSportjahr").value(false));
        mvc.perform(get("/api/wizard/turnier/vorschlag/sportjahr?datum=2026-11-15"))
                .andExpect(jsonPath("$.folgendesSportjahr").value(false));
        mvc.perform(get("/api/wizard/turnier/ebenen")).andExpect(jsonPath("$[1].text").value("Kreismeisterschaft"));
    }

    /** SpO 0.7.1.1: Junioren dürfen zu den Herren. Vor dem ersten Ergebnis wechselt der Start die Klasse. */
    @Test
    void hoehermeldungJuniorZuHerren() throws Exception {
        TestTurnier t = turnier("2027-01-16", null);
        assertEquals("Recurve Junioren", klasse(t, "Max"));
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Max')].hoehermeldungWahl[*].wert", hasItem("HERREN")));

        hoehermelden(t, "Max", "HERREN")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klasse").value("Recurve Herren"))
                .andExpect(jsonPath("$.hoehergemeldet").value("HERREN"))
                .andExpect(jsonPath("$.startplatz").doesNotExist())
                .andExpect(jsonPath("$.hinweise.length()").value(0));

        // Junioren dürfen nicht zu Master (Grafik in 0.7.1.1)
        hoehermelden(t, "Max", "MASTER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("keine höhere Klasse")));

        // Zurücknehmen: wieder nach Alter
        hoehermelden(t, "Max", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klasse").value("Recurve Junioren"))
                .andExpect(jsonPath("$.hoehergemeldet").doesNotExist());
    }

    /** SpO 0.7.1.1: Schüler- und Jugendklassen sind festgeschrieben. */
    @Test
    void jugendKannNichtHoehergemeldetWerden() throws Exception {
        TestTurnier t = turnier("2027-01-16", null);
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Paul')].hoehermeldungWahl.length()").value(0));
        hoehermelden(t, "Paul", "JUNIOREN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("keine höhere Klasse")));
    }

    /** Die Höhermeldung gilt nur im Sportjahr, für das sie erklärt wurde. */
    @Test
    void hoehermeldungGiltNurImSportjahr() throws Exception {
        TestTurnier a = turnier("2028-02-01", null);
        hoehermelden(a, "Max", "HERREN").andExpect(status().isOk());
        // Max ist 2026 18 Jahre und Junior, die Meldung für 2028 gilt dort nicht
        TestTurnier b = turnier("2026-02-01", null);
        assertEquals("Recurve Junioren", klasse(b, "Max"));
        mvc.perform(get(b.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Max')].hoehergemeldet").value(org.hamcrest.Matchers.contains((Object) null)));
    }

    /** Aufgabe 9: Nach dem ersten Ergebnis (auch einem Zwischenstand) bleibt die Klasse. */
    @Test
    void hoehermeldungNachErstemErgebnisAbgewiesen() throws Exception {
        TestTurnier t = turnier("2027-01-16", null);
        t.ergebnis("Max", 1, 250, 5, 10);
        hoehermelden(t, "Max", "HERREN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Für Max Alt sind schon Ergebnisse erfasst")));
        assertEquals("Recurve Junioren", klasse(t, "Max"));
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Max')].hoehergemeldet").value(org.hamcrest.Matchers.contains((Object) null)));
    }

    /** Aufgabe 9, SpO 0.7.2.2: In einer Mannschaft nach SpO starten alle in derselben Klasse. */
    @Test
    void hoehermeldungInMannschaftNachSpoAbgewiesen() throws Exception {
        TestTurnier t = mitMannschaft("SPO");
        hoehermelden(t, "Max", "HERREN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Max Alt steht in der Mannschaft BSC Junioren")));
        assertEquals("Recurve Junioren", klasse(t, "Max"));
    }

    /** Aufgabe 9: Bei der freien Regel dürfen die Klassen in einer Mannschaft gemischt sein. */
    @Test
    void hoehermeldungInMannschaftNachFreierRegelErlaubt() throws Exception {
        TestTurnier t = mitMannschaft("APOLLON");
        hoehermelden(t, "Max", "HERREN")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klasse").value("Recurve Herren"));
        // Aufräumen: Die Höhermeldung hängt am Schützen im Stamm
        hoehermelden(t, "Max", null).andExpect(status().isOk());
    }
}
