package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Wizard 2 über die REST-API. Jeder Test legt ein eigenes Turnier an. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:wizard2;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class TeilnehmerControllerTest {

    @Autowired
    MockMvc mvc;

    String basis;

    @BeforeEach
    void turnier() throws Exception {
        basis = "/api/turnier/" + turnierAnlegen("""
                {"name":"Teilnehmertest","typ":"HALLE","datum":"2027-01-16","durchgaenge":2,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                            {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH"},
                            {"bogenart":"RECURVE","altersklasse":"JUNIOREN","geschlecht":"WEIBLICH"},
                            {"bogenart":"COMPOUND","altersklasse":"HERREN","geschlecht":"MAENNLICH"}],
                 "mannschaftsregel":"SPO"}
                """);
    }

    private long turnierAnlegen(String json) throws Exception {
        String antwort = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(antwort, "$.id")).longValue();
    }

    private ResultActions anlegen(String json, boolean trotz) throws Exception {
        return mvc.perform(post(basis + "/teilnehmer" + (trotz ? "?trotzDublette=true" : ""))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long id(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    /** Sportjahr 2027 beginnt im Oktober 2026: Jahrgang 2010 ist 17, also Jugend. Jugend wird nicht angeboten. */
    @Test
    void schlaegtNaechsthoehereKlasseVor() throws Exception {
        mvc.perform(get(basis + "/klassenvorschlag?bogen=RECURVE&geschlecht=WEIBLICH&geburtsdatum=2010-03-01"))
                .andExpect(jsonPath("$.ermittelt").value("Recurve Jugend weiblich"))
                .andExpect(jsonPath("$.klasseName").value("Recurve Junioren weiblich"))
                .andExpect(jsonPath("$.hinweis", containsString("wird nicht angeboten")));
    }

    @Test
    void legtAnErkenntDublettenUndLoescht() throws Exception {
        String anna = """
                {"vorname":"Anna","nachname":"Becker","verein":"BSC Nord","bogen":"RECURVE","geschlecht":"WEIBLICH",
                 "geburtsdatum":"1995-04-02","durchgang":2}
                """;
        long id = id(anlegen(anna, false).andExpect(status().isCreated())
                .andExpect(jsonPath("$.klasse").value("Recurve Damen"))
                .andExpect(jsonPath("$.durchgang").value(2)));

        anlegen(anna.replace("Anna", "anna "), false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.dublette").value(true))
                .andExpect(jsonPath("$.detail", containsString("in der Klasse Recurve Damen schon gemeldet")));

        // derselbe Schütze aus dem Stamm wird wiederverwendet
        mvc.perform(get("/api/stamm/schuetzen?suche=becker nord"))
                .andExpect(jsonPath("$[0].vorname").value("Anna"))
                .andExpect(jsonPath("$[0].bogen").value("RECURVE"));

        mvc.perform(put(basis + "/teilnehmer/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasseNummer\":4,\"abmeldungEinzel\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.klasse").value("Compound Herren"))
                .andExpect(jsonPath("$.hinweise", hasItem("Abgemeldet.")));

        mvc.perform(delete(basis + "/teilnehmer/" + id)).andExpect(status().isNoContent());
        mvc.perform(get(basis + "/teilnehmer")).andExpect(jsonPath("$.teilnehmer.length()").value(0));
    }

    @Test
    void zuHoherDurchgangWirdAbgelehnt() throws Exception {
        anlegen("{\"vorname\":\"A\",\"nachname\":\"B\",\"bogen\":\"RECURVE\",\"geschlecht\":\"MAENNLICH\",\"durchgang\":3}", false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Das Turnier hat 2 Startgruppen."));
    }

    @Test
    void importPrueftErstUndLegtDannAn() throws Exception {
        String csv = """
                Nachname;Vorname;Verein;Bogen;Geschlecht;Geburtsdatum
                Klein;Karl;SV Ost;R;m;01.02.1980
                Klein;Karl;SV Ost;R;m;01.02.1980
                Groß;Greta;SV Ost;Compound;w;
                Fehler;Fritz;SV Ost;Armbrust;m;
                """;
        mvc.perform(post(basis + "/teilnehmer/import?nurPruefen=true").contentType(MediaType.TEXT_PLAIN).content(csv))
                .andExpect(jsonPath("$[0].status").value("OK"))
                .andExpect(jsonPath("$[0].klasse").value("Recurve Herren"))
                .andExpect(jsonPath("$[1].status").value("DUBLETTE"))
                .andExpect(jsonPath("$[2].status").value("FEHLER"))
                .andExpect(jsonPath("$[2].meldung", containsString("Compound Damen wird nicht angeboten")))
                .andExpect(jsonPath("$[3].meldung", containsString("Armbrust")));
        mvc.perform(get(basis + "/teilnehmer")).andExpect(jsonPath("$.teilnehmer.length()").value(0));

        mvc.perform(post(basis + "/teilnehmer/import?nurPruefen=false").contentType(MediaType.TEXT_PLAIN).content(csv))
                .andExpect(status().isOk());
        mvc.perform(get(basis + "/teilnehmer"))
                .andExpect(jsonPath("$.teilnehmer.length()").value(1))
                .andExpect(jsonPath("$.ohneStartplatz").value(1))
                .andExpect(jsonPath("$.klassen[0].anzahl").value(1));
    }

    /** 14 M22 Fund P8: Die Vorschau nennt den Bogen mit Namen, nicht mit dem Schlüssel aus der Datenbank. */
    @Test
    void importNenntDenBogenMitNamen() throws Exception {
        String freiluft = "/api/turnier/" + turnierAnlegen("""
                {"name":"Freiluft","typ":"FREILUFT","datum":"2027-06-12",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """);
        mvc.perform(post(freiluft + "/teilnehmer/import?nurPruefen=true").contentType(MediaType.TEXT_PLAIN).content("""
                        Nachname;Vorname;Verein;Bogen;Geschlecht;Geburtsdatum
                        Lang;Lea;SV Ost;Langbogen;w;01.02.1980
                        """))
                .andExpect(jsonPath("$[0].status").value("FEHLER"))
                .andExpect(jsonPath("$[0].meldung").value("Den Bogen Langbogen gibt es bei der Turnierart „Im Freien“ nicht."));
    }

    /** SpO 0.7.2.2: drei Schützen desselben Vereins und derselben Klasse. */
    @Test
    void mannschaftNachSportordnung() throws Exception {
        long a = id(anlegen("{\"vorname\":\"A\",\"nachname\":\"Eins\",\"verein\":\"BSC\",\"bogen\":\"RECURVE\",\"geschlecht\":\"MAENNLICH\"}", false));
        long b = id(anlegen("{\"vorname\":\"B\",\"nachname\":\"Zwei\",\"verein\":\"BSC\",\"bogen\":\"RECURVE\",\"geschlecht\":\"MAENNLICH\"}", false));
        long c = id(anlegen("{\"vorname\":\"C\",\"nachname\":\"Drei\",\"verein\":\"BSC\",\"bogen\":\"RECURVE\",\"geschlecht\":\"MAENNLICH\"}", false));
        long d = id(anlegen("{\"vorname\":\"D\",\"nachname\":\"Vier\",\"verein\":\"Andere\",\"bogen\":\"RECURVE\",\"geschlecht\":\"MAENNLICH\"}", false));

        mvc.perform(post(basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"BSC\",\"teilnehmer\":[" + a + "," + b + "," + d + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("demselben Verein")));

        mvc.perform(post(basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"BSC\",\"teilnehmer\":[" + a + "," + b + "," + c + "]}"))
                .andExpect(status().isCreated());

        mvc.perform(get(basis + "/teilnehmer"))
                .andExpect(jsonPath("$.mannschaften[0].namen.length()").value(3))
                .andExpect(jsonPath("$.teilnehmer[?(@.nachname == 'Eins')].mannschaft", hasItem("BSC")));

        // Löschen eines Mitglieds entfernt es aus der Mannschaft
        mvc.perform(delete(basis + "/teilnehmer/" + a)).andExpect(status().isNoContent());
        mvc.perform(get(basis + "/teilnehmer")).andExpect(jsonPath("$.mannschaften[0].namen.length()").value(2));

        String ablauf = basis + "/ablauf";
        mvc.perform(get(ablauf)).andExpect(jsonPath("$.stationen[1].ampel").value("GRUEN"));
    }

    @Test
    void meisterschaftBrauchtGeburtsdatum() throws Exception {
        basis = "/api/turnier/" + turnierAnlegen("{\"name\":\"M\",\"typ\":\"HALLE\",\"datum\":\"2027-01-16\",\"meisterschaft\":true,\"ebene\":\"KREIS\"}");
        anlegen("{\"vorname\":\"A\",\"nachname\":\"B\",\"bogen\":\"RECURVE\",\"geschlecht\":\"MAENNLICH\"}", false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Bei Meisterschaften wird das Geburtsdatum gebraucht."));
    }
}
