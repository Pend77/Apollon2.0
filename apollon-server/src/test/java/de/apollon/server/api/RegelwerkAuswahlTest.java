package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe B7: W1 fragt zuerst das Regelwerk, dann die Runde. Alle Vorschläge kommen mit dem Regelwerk. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:regelwerkauswahl;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class RegelwerkAuswahlTest {

    @Autowired
    MockMvc mvc;

    private static final String URL = "/api/wizard/turnier";

    @Test
    void regelwerkeMitDsbAlsVorschlag() throws Exception {
        mvc.perform(get(URL + "/regelwerke"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[?(@.schluessel == 'DSB')].vorgeschlagen", hasItem(true)))
                .andExpect(jsonPath("$[?(@.schluessel == 'IFAA')].bezeichnung", hasItem("IFAA (DFBV)")));
    }

    @Test
    void rundenDesRegelwerks() throws Exception {
        mvc.perform(get(URL + "/typen?regelwerk=IFAA"))
                .andExpect(jsonPath("$[*].runde", hasItem("FLINT")))
                .andExpect(jsonPath("$[?(@.runde == 'HALLE')].entfernungEinheit", hasItem("yd")))
                .andExpect(jsonPath("$[?(@.runde == 'HALLE')].zaehler1", hasItem("Treffer")));
        // Ohne Regelwerk wie bisher die Runden des DSB
        mvc.perform(get(URL + "/typen"))
                .andExpect(jsonPath("$[?(@.typ == 'HALLE')].runde", hasItem("HALLE")))
                .andExpect(jsonPath("$[?(@.typ == 'HALLE')].regelwerk", hasItem("DSB")));
    }

    /** WA Book 2, 4.5.2.2: Langbogen im Feld nur Freizeitrunde. Die Klasse fehlt im Katalog, der Hinweis steht an der Auswahl. */
    @Test
    void klassenMitHinweisUndFinalgroessenDesRegelwerks() throws Exception {
        mvc.perform(get(URL + "/klassenauswahl/FELD?regelwerk=WA&runde=FELD"))
                .andExpect(jsonPath("$.hinweise", hasItem(containsString("Freizeitrunde"))));
        mvc.perform(get(URL + "/klassenauswahl/FREILUFT?regelwerk=WA&runde=FREI_72"))
                .andExpect(jsonPath("$.finalgroessen", hasItem(104)));
        mvc.perform(get(URL + "/klassenauswahl/HALLE?regelwerk=IFAA&runde=HALLE"))
                .andExpect(jsonPath("$.klassen[?(@.spoZiffer == '01')].altersgruppeBezeichnung", hasItem("Damen und Herren")));
    }

    /** DFBV 7.1.3: Stilartmannschaft zu 3, alle zählen, auch im Vereinsturnier. */
    @Test
    void mannschaftsregelUndSportjahrNachRegelwerk() throws Exception {
        mvc.perform(get(URL + "/mannschaftsregeln?meisterschaft=false&regelwerk=IFAA&runde=FELD"))
                .andExpect(jsonPath("$[?(@.schluessel == 'SPO')].vorgeschlagen", hasItem(true)));
        // IFAA kennt kein folgendes Sportjahr, der DSB schlägt es für die Kreismeisterschaft im November vor
        mvc.perform(get(URL + "/vorschlag/sportjahr?datum=2026-11-15&ebene=KREIS&regelwerk=IFAA&runde=HALLE"))
                .andExpect(jsonPath("$.folgendesSportjahr").value(false));
        mvc.perform(get(URL + "/vorschlag/sportjahr?datum=2026-11-15&ebene=KREIS&regelwerk=DSB"))
                .andExpect(jsonPath("$.folgendesSportjahr").value(true));
        // Ohne Angabe gilt die Mannschaftsregel des Regelwerks
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"X","typ":"FELD","regelwerk":"IFAA","runde":"FELD","datum":"2026-06-12"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mannschaftsregel").value("SPO"));
    }

    /** DFBV 4.3: Ein Junior wählt für diesen Start die Erwachsenen. Eine Höhermeldung wie beim DSB gibt es nicht. */
    @Test
    void aeltereKlasseGiltJeStart() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DFBV Feld","typ":"FELD","regelwerk":"IFAA","runde":"FELD","datum":"2026-07-11",
                 "klassen":[{"bogenklasse":"FU","altersgruppe":"JUNIOREN","geschlecht":"MAENNLICH"},
                            {"bogenklasse":"FU","altersgruppe":"ERWACHSENE","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum;Passnummer;Verein
                Jan;J;Freestyle Unlimited;m;01.01.2012;7;BSC
                """);
        String liste = t.json(t.basis + "/teilnehmer");
        assertEquals("Freestyle Unlimited Junioren Jungen", JsonPath.read(liste, "$.teilnehmer[0].klasse"));
        assertEquals(List.of(), JsonPath.read(liste, "$.teilnehmer[0].hoehermeldungWahl"));
        int erwachsene = JsonPath.<List<Integer>>read(liste, "$.klassen[?(@.name == 'Freestyle Unlimited Herren')].nummer").get(0);
        mvc.perform(put(t.basis + "/teilnehmer/" + t.ids.get("Jan")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasseNummer\":" + erwachsene + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klasse").value("Freestyle Unlimited Herren"))
                .andExpect(jsonPath("$.hinweise", hasItem("Startet in diesem Turnier in einer älteren Klasse.")))
                .andExpect(jsonPath("$.hinweise", not(hasItem(containsString("passt nicht")))));
    }
}
