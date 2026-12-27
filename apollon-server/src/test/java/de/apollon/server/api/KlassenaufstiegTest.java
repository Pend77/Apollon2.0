package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** W2 „Alle in die nächsthöhere Klasse setzen“ (04 Nr. 63). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:klassenaufstieg;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/klassenaufstieg"})
@AutoConfigureMockMvc
class KlassenaufstiegTest {

    @Autowired
    MockMvc mvc;

    private static final String DSB = """
            {"name":"Vereinsturnier","typ":"HALLE","datum":"2027-02-20","distanzen":1,"mindestzahlKlasse":3,
             "scheiben":10,"schuetzenJeScheibe":4,"plaetzeJeKlasse":true,
             "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","plaetze":2},
                        {"bogenart":"RECURVE","altersklasse":"SENIOREN","geschlecht":"MAENNLICH","plaetze":4},
                        {"bogenart":"COMPOUND","altersklasse":"SENIOREN","geschlecht":"MAENNLICH","plaetze":4}]}
            """;
    private static final String CSV = """
            Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
            Otto;O;BSC;R;m;01.01.1950
            Paul;P;BSC;R;m;01.01.1950
            Carl;C;SV;C;m;01.01.1950
            Hans;H;SV;R;m;01.01.1990
            """;

    private ResultActions bestaetigen(TestTurnier t, int klasse, String wechsel) throws Exception {
        return mvc.perform(post(t.basis + "/klassen/" + klasse + "/aufstieg").contentType(MediaType.APPLICATION_JSON)
                .content("{\"wechsel\":{" + wechsel + "}}"));
    }

    /** Senioren weichen auf Herren aus, weil Master nicht angeboten wird (SpO 0.7.1.1). Vor der Bestätigung passiert nichts. */
    @Test
    void vorschauDannBestaetigung() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, DSB, CSV);
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.klassen[1].zuWenige").value(true))
                .andExpect(jsonPath("$.klassen[1].aufstiegHinweis").isEmpty())
                .andExpect(jsonPath("$.klassen[0].aufstiegHinweis").value(containsString("keine höhere")))
                .andExpect(jsonPath("$.klassen[2].aufstiegHinweis").value(containsString("gibt es in diesem Turnier nicht")));
        mvc.perform(get(t.basis + "/klassen/2/aufstieg"))
                .andExpect(jsonPath("$.hinweis").isEmpty())
                .andExpect(jsonPath("$.wechsel.length()").value(2))
                .andExpect(jsonPath("$.wechsel[0].zielNummer").value(1))
                .andExpect(jsonPath("$.wechsel[0].grund").isEmpty())
                .andExpect(jsonPath("$.ziele[0].vorher").value(1))
                .andExpect(jsonPath("$.ziele[0].nachher").value(3))
                .andExpect(jsonPath("$.ziele[0].voll").value(true));
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.klassen[1].gemeldet").value(2));

        // Passt die Bestätigung nicht zur Vorschau, bleibt alles
        bestaetigen(t, 2, "\"" + t.ids.get("Otto") + "\":1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("inzwischen geändert")));
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.klassen[1].gemeldet").value(2));

        bestaetigen(t, 2, "\"" + t.ids.get("Otto") + "\":1,\"" + t.ids.get("Paul") + "\":1").andExpect(status().isNoContent());
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.klassen[0].gemeldet").value(3))
                .andExpect(jsonPath("$.klassen[1].gemeldet").value(0))
                .andExpect(jsonPath("$.klassen[1].zuWenige").value(false))
                .andExpect(jsonPath("$.teilnehmer[?(@.id == " + t.ids.get("Otto") + ")].startplatz").value((Object) null));
        bestaetigen(t, 2, "").andExpect(status().isBadRequest());
    }

    /** Wer schon in der höheren Klasse steht oder ein Ergebnis hat, bleibt. Die anderen wechseln, das Protokoll hält es fest. */
    @Test
    void werNichtWechselnKannBleibt() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, DSB.replace("\"mindestzahlKlasse\":3", "\"mindestzahlKlasse\":5"), CSV);
        mvc.perform(put(t.basis + "/teilnehmer/" + t.ids.get("Hans")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"klasseNummer\":2}")).andExpect(status().isOk());
        t.ergebnis("Otto", 1, 250, 5, 5);
        mvc.perform(get(t.basis + "/klassen/2/aufstieg"))
                .andExpect(jsonPath("$.wechsel.length()").value(3))
                .andExpect(jsonPath("$.wechsel[?(@.name == 'Otto O')].grund").value(org.hamcrest.Matchers.hasItem(
                        containsString("Die Klasse lässt sich nur vor dem ersten Ergebnis ändern"))))
                .andExpect(jsonPath("$.ziele[0].nachher").value(2));
        bestaetigen(t, 2, "\"" + t.ids.get("Hans") + "\":1,\"" + t.ids.get("Paul") + "\":1").andExpect(status().isNoContent());
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.klassen[0].gemeldet").value(2))
                .andExpect(jsonPath("$.klassen[1].gemeldet").value(1));
        mvc.perform(get(t.basis + "/aenderungen")).andExpect(jsonPath("$..betrifft").value(
                org.hamcrest.Matchers.hasItem("P, Paul")));
    }

    /** Bei der Klasseneröffnung des DBSV bleibt es bei W3 (WKO 1.11.2), ohne Meisterschaft gilt WKO 1.11.3. */
    @Test
    void dbsvMeisterschaftVerweistAufStation3() throws Exception {
        String turnier = """
                {"name":"DBSV","typ":"HALLE","regelwerk":"DBSV","runde":"HALLE_18","datum":"2027-02-20","distanzen":1,"mindestzahlKlasse":3,
                 %s"klassen":[{"bogenklasse":"RC","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"},
                            {"bogenklasse":"RC","altersgruppe":"U18","geschlecht":"MAENNLICH"}]}
                """;
        String csv = """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Jan;J;Rc;m;01.01.2011
                """;
        TestTurnier m = TestTurnier.mit(mvc, turnier.formatted("\"meisterschaft\":true,\"ebene\":\"LAND\","), csv);
        mvc.perform(get(m.basis + "/teilnehmer")).andExpect(jsonPath("$.klassen[1].aufstiegHinweis").value(containsString("Station 3")));
        mvc.perform(get(m.basis + "/klassen/2/aufstieg")).andExpect(jsonPath("$.wechsel.length()").value(0));
        bestaetigen(m, 2, "\"" + m.ids.get("Jan") + "\":1").andExpect(status().isBadRequest());

        TestTurnier ohne = TestTurnier.mit(mvc, turnier.formatted(""), csv);
        mvc.perform(get(ohne.basis + "/klassen/2/aufstieg")).andExpect(jsonPath("$.wechsel[0].zielNummer").value(1));
    }
}
