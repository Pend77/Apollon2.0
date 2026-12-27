package de.apollon.server.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Limitrechner der höheren Meisterschaft (04_Offene_Fragen Nr. 42, 45, 46). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:limitrechner;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/limitrechner"})
@AutoConfigureMockMvc
class LimitrechnerTest {

    @Autowired
    MockMvc mvc;

    TestTurnier t;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Landesmeisterschaft","typ":"HALLE","datum":"2027-02-20","distanzen":1,"meisterschaft":true,
                 "ebene":"LAND","klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum;Vorleistung
                Anton;A;BSC;R;m;01.01.1980;300
                Bert;B;BSC;R;m;01.01.1980;290
                Carl;C;BSC;R;m;01.01.1980;285
                Dora;D;SV;R;m;01.01.1980;280
                Emil;E;SV;R;m;01.01.1980;280
                Fritz;F;SV;R;m;01.01.1980;270
                """);
    }

    private void bestaetigen(Integer ringe) throws Exception {
        mvc.perform(post(t.basis + "/limit/bestaetigen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"klasseNummer\":1,\"ringe\":" + ringe + "}")).andExpect(status().isOk());
    }

    /** 1 Scheibe mit 4 Plätzen: Der 4. hat 280 Ringe, der 5. auch. Ab 280 starten 5, ab 281 nur 3. */
    @Test
    void grenzfallUndAbmeldenUnterDemLimit() throws Exception {
        mvc.perform(get(t.basis + "/limit"))
                .andExpect(jsonPath("$.aktiv").value(true))
                .andExpect(jsonPath("$.klassen[0].meldungen").value(6))
                .andExpect(jsonPath("$.klassen[0].ringe").isEmpty());
        mvc.perform(put(t.basis + "/limit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheiben\":1,\"jeScheibe\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[0].scheiben").value(1))
                .andExpect(jsonPath("$.klassen[0].plaetze").value(4))
                .andExpect(jsonPath("$.klassen[0].ringe").value(280))
                .andExpect(jsonPath("$.klassen[0].zugelassen").value(5))
                .andExpect(jsonPath("$.klassen[0].grenzfall").value(true))
                .andExpect(jsonPath("$.klassen[0].ringeHoeher").value(281))
                .andExpect(jsonPath("$.klassen[0].zugelassenHoeher").value(3))
                .andExpect(jsonPath("$.klassen[0].text", containsString("Gibt es eine Scheibe mehr")));

        // Das höhere Limit: Dora, Emil und Fritz werden abgemeldet
        bestaetigen(281);
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Dora')].abmeldungEinzel").value(hasItem(true)))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Dora')].unterLimit").value(hasItem(true)))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Dora')].startplatz").value(hasItem((Object) null)))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Carl')].abmeldungEinzel").value(hasItem(false)))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Fritz')].hinweise[*]",
                        hasItem("Abgemeldet, weil die Vorleistung von 270 Ringen unter dem Limit von 281 Ringen liegt.")));
        // Die Abgemeldeten zählen im Rechner weiter mit
        mvc.perform(get(t.basis + "/limit"))
                .andExpect(jsonPath("$.klassen[0].meldungen").value(6))
                .andExpect(jsonPath("$.klassen[0].abgemeldet").value(3))
                .andExpect(jsonPath("$.klassen[0].bestaetigt").value(281));

        // Eine Scheibe mehr: Limit 280, Dora und Emil rücken nach, Fritz bleibt abgemeldet
        bestaetigen(280);
        mvc.perform(get(t.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Dora')].abmeldungEinzel").value(hasItem(false)))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Emil')].unterLimit").value(hasItem(false)))
                .andExpect(jsonPath("$.teilnehmer[?(@.vorname == 'Fritz')].abmeldungEinzel").value(hasItem(true)));
    }

    /** Eigene Scheibenzahl je Klasse überschreibt den Vorschlag, ohne Grenzfall gibt es nur ein Limit. */
    @Test
    void eigeneScheibenJeKlasse() throws Exception {
        mvc.perform(put(t.basis + "/limit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheiben\":1,\"jeScheibe\":3,\"klassen\":{\"1\":1}}"))
                .andExpect(jsonPath("$.klassen[0].scheibenVorschlag").value(false))
                .andExpect(jsonPath("$.klassen[0].plaetze").value(3))
                .andExpect(jsonPath("$.klassen[0].ringe").value(285))
                .andExpect(jsonPath("$.klassen[0].grenzfall").value(false));
    }

    /** Nach dem ersten Ergebnis lässt sich das Limit nicht mehr ändern. */
    @Test
    void nichtNachDemErstenErgebnis() throws Exception {
        t.ergebnis("Anton", 1, 280, 14, 12);
        mvc.perform(post(t.basis + "/limit/bestaetigen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasseNummer\":1,\"ringe\":281}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("schon Ergebnisse")));
    }

    /** 14 M23: Die Vorleistung lässt sich leeren, der Rechner zählt den Schützen dann als „ohne Vorleistung“. */
    @Test
    void vorleistungLeeren() throws Exception {
        mvc.perform(get(t.basis + "/limit")).andExpect(jsonPath("$.klassen[0].ohneVorleistung").value(0));
        String fritz = t.basis + "/teilnehmer/" + t.ids.get("Fritz");
        // Ohne Angabe bleibt sie
        mvc.perform(put(fritz).contentType(MediaType.APPLICATION_JSON).content("{\"gaststarter\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.vorleistung").value(270));
        mvc.perform(put(fritz).contentType(MediaType.APPLICATION_JSON).content("{\"vorleistungLeeren\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.vorleistung").isEmpty());
        mvc.perform(get(t.basis + "/limit")).andExpect(jsonPath("$.klassen[0].ohneVorleistung").value(1))
                .andExpect(jsonPath("$.klassen[0].meldungen").value(6));
    }
}
