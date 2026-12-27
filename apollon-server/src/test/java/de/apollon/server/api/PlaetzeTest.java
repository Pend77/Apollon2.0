package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Plätze je Klasse in W2, Limitrechner und Scheibenplan (11 L1, 04 Nr. 61 bis 64). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:plaetze;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/plaetze"})
@AutoConfigureMockMvc
class PlaetzeTest {

    @Autowired
    MockMvc mvc;

    private static final String CSV = """
            Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum;Vorleistung
            Anton;A;BSC;R;m;01.01.1980;300
            Bert;B;BSC;R;m;01.01.1980;290
            Carl;C;BSC;R;m;01.01.1980;285
            Jule;J;SV;R;m;01.01.2008;270
            """;

    /** 20 Scheiben, 2 Startgruppen: 160 Plätze. Recurve Herren mit 3 Plätzen ist voll, die Junioren unter der Mindestzahl. */
    @Test
    void meisterschaftMitZwanzigScheibenUndZweiStartgruppen() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Bezirksmeisterschaft","typ":"HALLE","datum":"2027-02-20","distanzen":1,"meisterschaft":true,
                 "ebene":"BEZIRK","durchgaenge":2,"scheiben":20,"schuetzenJeScheibe":4,"plaetzeJeKlasse":true,
                 "mindestzahlKlasse":3,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","plaetze":3},
                            {"bogenart":"RECURVE","altersklasse":"JUNIOREN","geschlecht":"MAENNLICH","plaetze":20}]}
                """, CSV);
        // W2: 4 von 160, Recurve Herren voll (Warnung, kein Sperren), Junioren mit 1 Meldung unter 3
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.plaetzeGesamt").value(160))
                .andExpect(jsonPath("$.gemeldetGesamt").value(4))
                .andExpect(jsonPath("$.mindestzahl").value(3))
                .andExpect(jsonPath("$.klassen[0].plaetze").value(3))
                .andExpect(jsonPath("$.klassen[0].gemeldet").value(3))
                .andExpect(jsonPath("$.klassen[0].voll").value(true))
                .andExpect(jsonPath("$.klassen[0].zuWenige").value(false))
                .andExpect(jsonPath("$.klassen[1].voll").value(false))
                .andExpect(jsonPath("$.klassen[1].zuWenige").value(true));
        // Volle Klasse sperrt nicht: Ein vierter Herr lässt sich melden
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(t.basis + "/teilnehmer/import?nurPruefen=false")
                        .contentType(MediaType.TEXT_PLAIN).content("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\nDora;D;SV;R;m;01.01.1980\n"))
                .andExpect(status().isOk());
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.klassen[0].gemeldet").value(4));

        // Limitrechner: 40 Scheiben (2 mal 20) und 4 je Scheibe aus W1, noch nicht gespeichert
        mvc.perform(get(t.basis + "/limit"))
                .andExpect(jsonPath("$.scheiben").value(40))
                .andExpect(jsonPath("$.jeScheibe").value(4))
                .andExpect(jsonPath("$.ausStation1").value(true))
                // Vorschlag sind die Plätze aus W1: Herren 3 (1 Scheibe), Junioren 20 (5 Scheiben)
                .andExpect(jsonPath("$.nachStation1").value(true))
                .andExpect(jsonPath("$.verteilt").value(6))
                .andExpect(jsonPath("$.verteiltPlaetze").value(23))
                .andExpect(jsonPath("$.klassen[0].plaetze").value(3))
                .andExpect(jsonPath("$.klassen[0].plaetzeAusStation1").value(true))
                .andExpect(jsonPath("$.klassen[1].plaetze").value(20));
        // Bestätigtes Limit, danach eine eigene Zahl nur für die Junioren: Herren behalten Vorschlag und Limit
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(t.basis + "/limit/bestaetigen")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"klasseNummer\":1,\"ringe\":290}"))
                .andExpect(status().isOk());
        mvc.perform(put(t.basis + "/limit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheiben\":40,\"jeScheibe\":4,\"klassen\":{\"2\":2}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[0].plaetze").value(3))
                .andExpect(jsonPath("$.klassen[0].bestaetigt").value(290))
                .andExpect(jsonPath("$.klassen[1].plaetze").value(8))
                .andExpect(jsonPath("$.klassen[1].scheibenVorschlag").value(false))
                .andExpect(jsonPath("$.klassen[1].plaetzeAusStation1").value(false));
        // Andere Gesamtzahl: neu geplant, die Junioren behalten ihre eigene Zahl
        mvc.perform(put(t.basis + "/limit").contentType(MediaType.APPLICATION_JSON).content("{\"scheiben\":30,\"jeScheibe\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheiben").value(30))
                .andExpect(jsonPath("$.nachStation1").value(false))
                .andExpect(jsonPath("$.klassen[0].plaetzeAusStation1").value(false))
                .andExpect(jsonPath("$.klassen[0].bestaetigt").value(290))
                .andExpect(jsonPath("$.klassen[1].plaetze").value(6))
                .andExpect(jsonPath("$.ausStation1").value(false));
    }

    /** Scheibenplan warnt, wenn mehr Scheiben gebraucht werden als in W1 angegeben, nicht erst bei der Höchstzahl. */
    @Test
    void scheibenplanWarntUeberDerScheibenzahl() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Wenig Scheiben","typ":"HALLE","datum":"2027-02-20","distanzen":1,"scheiben":1,"schuetzenJeScheibe":2,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                            {"bogenart":"RECURVE","altersklasse":"JUNIOREN","geschlecht":"MAENNLICH"}]}
                """, CSV + """
                Dora;D;SV;R;m;01.01.1980;
                Emil;E;SV;R;m;01.01.1980;
                Fritz;F;SV;R;m;01.01.1980;
                """);
        // 6 Herren und 1 Junior bei 4 je Scheibe brauchen 2 Scheiben, Station 1 nennt nur 1
        mvc.perform(get(t.basis + "/scheibenplan"))
                .andExpect(jsonPath("$.durchgaenge[0].warnungen", hasItem(containsString("es stehen aber nur 1 zur Verfügung"))));
    }

    /** Altes Turnier ohne Angaben: keine Plätze, keine Warnung, Limitrechner wie bisher. */
    @Test
    void altesTurnierOhneAngabenWieBisher() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Ohne Scheiben","typ":"HALLE","datum":"2027-02-20","distanzen":1,"meisterschaft":true,"ebene":"KREIS",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, CSV);
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.plaetzeGesamt").isEmpty())
                .andExpect(jsonPath("$.klassen[0].plaetze").isEmpty())
                .andExpect(jsonPath("$.klassen[0].voll").value(false))
                .andExpect(jsonPath("$.klassen[0].zuWenige").value(false));
        mvc.perform(get(t.basis + "/limit"))
                .andExpect(jsonPath("$.scheiben").isEmpty())
                .andExpect(jsonPath("$.ausStation1").value(false));
        mvc.perform(get(t.basis + "/scheibenplan"))
                .andExpect(jsonPath("$.durchgaenge[0].warnungen", not(hasItem(containsString("zur Verfügung")))));
    }
}
