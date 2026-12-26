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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Wizard 1 "Turnier anlegen" über die REST-API, mit Flyway-Schema auf H2 im Speicher. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:wizard1;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class TurnierWizardControllerTest {

    @Autowired
    MockMvc mvc;

    private static final String URL = "/api/wizard/turnier";

    @Test
    void liefertAlleTurnierarten() throws Exception {
        mvc.perform(get(URL + "/typen"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].typ", hasItem("HALLE")))
                .andExpect(jsonPath("$[?(@.typ == 'HALLE')].pfeileProDistanz", hasItem(30)));
    }

    @Test
    void liefertKlassenvorschlaegeMitSpoZiffer() throws Exception {
        mvc.perform(get(URL + "/klassen/HALLE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].spoZiffer").isNotEmpty());
    }

    @Test
    void unbekannteTurnierartGibtDeutscheMeldung() throws Exception {
        mvc.perform(get(URL + "/klassen/QUATSCH"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("QUATSCH")))
                .andExpect(jsonPath("$.detail", not(containsString("enum"))));
    }

    @Test
    void legtTurnierMitVorschlaegenAnUndListetEs() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  Vereinsmeisterschaft  ","typ":"HALLE","datum":"2026-12-12","ort":"Testhausen"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Vereinsmeisterschaft"))
                .andExpect(jsonPath("$.gesamttitel").value("Vereinsmeisterschaft"))
                .andExpect(jsonPath("$.durchgaenge").value(1))
                .andExpect(jsonPath("$.distanzen").value(2))
                .andExpect(jsonPath("$.mannschaften").value(true))
                .andExpect(jsonPath("$.mannschaftsregel").value("APOLLON"))
                .andExpect(jsonPath("$.klassen.length()").value(org.hamcrest.Matchers.greaterThan(10)))
                .andExpect(jsonPath("$.klassen[0].finalgroesse").value(0))
                .andExpect(jsonPath("$.durchgangsplan.length()").value(1))
                .andExpect(jsonPath("$.wizardSchritt").value(8));

        mvc.perform(get(URL + "/liste"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("Vereinsmeisterschaft")));
    }

    @Test
    void legtMeisterschaftMitAllenSchrittenAn() throws Exception {
        String antwort = mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Kreismeisterschaft","typ":"HALLE","datum":"2027-01-17",
                                 "durchgaenge":2,"distanzen":2,
                                 "startzeiten":["2027-01-17T09:00:00","2027-01-17T14:00:00"],
                                 "meisterschaft":true,"ebene":"KREIS","finale":true,"mannschaften":true,
                                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":16},
                                            {"bogenart":"COMPOUND","altersklasse":"HERREN","geschlecht":"WEIBLICH"}],
                                 "vereinsmannschaften":true,
                                 "meisterschaftsdaten":{"startgeld":12.50,"qualiRinge":500,"qualiAnzahl":20,
                                   "einladung":"Herzlich willkommen","bankverbindung":"DE00 1234","startkarte":"Bitte mitbringen"}}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ebene").value("KREIS"))
                .andExpect(jsonPath("$.mannschaftsregel").value("SPO"))
                .andExpect(jsonPath("$.vereinsmannschaften").value(true))
                .andExpect(jsonPath("$.durchgangsplan[1].titel").value("Kreismeisterschaft, 2. Startgruppe"))
                .andExpect(jsonPath("$.durchgangsplan[1].startzeit").value("2027-01-17T14:00:00"))
                .andExpect(jsonPath("$.klassen[0].name").value("Recurve Herren"))
                .andExpect(jsonPath("$.klassen[0].finalgroesse").value(16))
                // Ohne Angabe gilt die Vorauswahl, Compound Damen 8 (11 L2)
                .andExpect(jsonPath("$.klassen[1].finalgroesse").value(8))
                .andExpect(jsonPath("$.klassen[1].qualiRinge").value(500))
                .andReturn().getResponse().getContentAsString();

        mvc.perform(get(URL + "/vorschlag/meisterschaft"))
                .andExpect(jsonPath("$.vorhanden").value(true))
                .andExpect(jsonPath("$.bankverbindung").isNotEmpty());

        String id = antwort.replaceAll("(?s).*?\"id\":(\\d+).*", "$1");
        mvc.perform(get("/api/turnier/" + id + "/ablauf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stationen.length()").value(8))
                .andExpect(jsonPath("$.stationen[0].ampel").value("GRUEN"))
                .andExpect(jsonPath("$.stationen[1].ampel").value("GRAU"))
                .andExpect(jsonPath("$.naechster.nummer").value(2))
                .andExpect(jsonPath("$.naechster.text").value("Teilnehmer erfassen"));
    }

    @Test
    void feldHatKeinFinale() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"typ\":\"FELD\",\"datum\":\"2026-12-12\",\"finale\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Bei Feld gibt es kein Finale."));
    }

    @Test
    void klasseDieEsBeimTypNichtGibtWirdAbgelehnt() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"X","typ":"FREILUFT","datum":"2026-12-12",
                                 "klassen":[{"bogenart":"LANGBOGEN","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("gibt es bei Im Freien nicht")));
    }

    @Test
    void ohneFinaleKeineFinalstation() throws Exception {
        String antwort = mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ohne Finale\",\"typ\":\"HALLE\",\"datum\":\"2026-12-12\"}"))
                .andReturn().getResponse().getContentAsString();
        String id = antwort.replaceAll("(?s).*?\"id\":(\\d+).*", "$1");
        mvc.perform(get("/api/turnier/" + id + "/ablauf"))
                .andExpect(jsonPath("$.stationen.length()").value(7))
                .andExpect(jsonPath("$.stationen[*].station", not(hasItem("FINALE"))));
    }

    @Test
    void unbekanntesTurnierGibt404() throws Exception {
        mvc.perform(get("/api/turnier/99999/ablauf"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Dieses Turnier gibt es nicht."));
    }

    @Test
    void schlaegtMannschaftsregelPassendVor() throws Exception {
        mvc.perform(get(URL + "/mannschaftsregeln?meisterschaft=true"))
                .andExpect(jsonPath("$[?(@.schluessel == 'SPO')].vorgeschlagen", hasItem(true)));
    }

    @Test
    void fehlendePflichtfelderWerdenAlsFragenGemeldet() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meldungen", hasItem("Wie soll das Turnier heißen?")))
                .andExpect(jsonPath("$.meldungen", hasItem("Welche Turnierart wird geschossen?")))
                .andExpect(jsonPath("$.meldungen", hasItem("An welchem Tag findet das Turnier statt?")));
    }

    @Test
    void zuVieleDurchgaengeWerdenAbgelehnt() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"typ\":\"HALLE\",\"datum\":\"2026-12-12\",\"durchgaenge\":99}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Startgruppen 1 bis 6"));
    }

    @Test
    void unlesbareAnfrageGibtVerstaendlicheMeldung() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"typ\":\"QUATSCH\",\"datum\":\"2026-12-12\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("nicht gelesen")));
    }

    /** SpO 0.1.5: Meisterschaft braucht eine Ebene. Folgendes Sportjahr nur unterhalb der Landesmeisterschaft. */
    @Test
    void ebenePflichtUndFolgendesSportjahrNurUnterhalbLand() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"M\",\"typ\":\"HALLE\",\"datum\":\"2026-11-15\",\"meisterschaft\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Auf welcher Ebene")));
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"LM\",\"typ\":\"HALLE\",\"datum\":\"2026-11-15\",\"meisterschaft\":true,"
                                + "\"ebene\":\"LAND\",\"folgendesSportjahr\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("unterhalb der Landesmeisterschaft")));
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"KM\",\"typ\":\"HALLE\",\"datum\":\"2026-11-15\",\"meisterschaft\":true,"
                                + "\"ebene\":\"KREIS\",\"folgendesSportjahr\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sportjahr").value(2027));
    }
    /** 11 L2: Vorauswahl der Finalklassen kommt je Klasse vom Server. Vorgabe des Anwenders, keine Regel der SpO. */
    @Test
    void klassenauswahlBringtDieVorauswahlDerFinalklassen() throws Exception {
        for (String runde : new String[]{"HALLE", "FREILUFT"}) {
            mvc.perform(get(URL + "/klassenauswahl/" + runde + "?regelwerk=DSB&runde=" + runde))
                    .andExpect(jsonPath("$.klassen[?(@.finalgroesse > 0)].bezeichnung",
                            org.hamcrest.Matchers.containsInAnyOrder("Recurve Herren", "Recurve Damen", "Compound Herren", "Compound Damen")))
                    .andExpect(jsonPath("$.klassen[?(@.bezeichnung == 'Recurve Herren')].finalgroesse", hasItem(16)))
                    .andExpect(jsonPath("$.klassen[?(@.bezeichnung == 'Compound Damen')].finalgroesse", hasItem(8)))
                    .andExpect(jsonPath("$.klassen[?(@.altersklasse == 'MASTER' && @.finalgroesse > 0)]").isEmpty());
        }
        // DBSV Parcours: Finale über alle Bogenklassen, unverändert der Vorschlag der Runde
        mvc.perform(get(URL + "/klassenauswahl/FELD?regelwerk=DBSV&runde=FELD"))
                .andExpect(jsonPath("$.klassen[?(@.finalgroesse == 0)]").isEmpty());
    }

    /** 11 L2: Ohne Klassen gilt die Vorauswahl, eine von Hand gesetzte Größe bleibt. */
    @Test
    void anlegenMitVorauswahlUndEigenerGroesse() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Finaltest","typ":"FREILUFT","datum":"2027-06-12","finale":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.klassen[?(@.finalgroesse > 0)].name",
                        org.hamcrest.Matchers.containsInAnyOrder("Recurve Herren", "Recurve Damen", "Compound Herren", "Compound Damen")))
                .andExpect(jsonPath("$.klassen[?(@.name == 'Recurve Herren')].finalgroesse", hasItem(16)))
                .andExpect(jsonPath("$.klassen[?(@.name == 'Recurve Damen')].finalgroesse", hasItem(8)));
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Schülerfinale","typ":"FREILUFT","datum":"2027-06-12","finale":true,
                                 "klassen":[{"bogenart":"RECURVE","altersklasse":"SCHUELER_A","geschlecht":"MAENNLICH","finalgroesse":8},
                                            {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":0}]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.klassen[0].finalgroesse").value(8))
                .andExpect(jsonPath("$.klassen[1].finalgroesse").value(0));
    }
    /** 11 L1: Plätze aus Scheiben und Startgruppen, Vorschlag nach Anteil, Stand mit Warnung. */
    @Test
    void plaetzeAusScheibenUndStartgruppen() throws Exception {
        mvc.perform(post(URL + "/plaetze").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scheiben":20,"schuetzenJeScheibe":4,"durchgaenge":2,
                                 "klassen":[{"schluessel":"a","gewicht":10,"plaetze":100},{"schluessel":"b","gewicht":90,"plaetze":61}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gesamt").value(160))
                .andExpect(jsonPath("$.jeStartgruppe[1]").value(80))
                .andExpect(jsonPath("$.vorschlag.a").value(16))
                .andExpect(jsonPath("$.vorschlag.b").value(144))
                .andExpect(jsonPath("$.verteilt").value(161))
                .andExpect(jsonPath("$.zuViel").value(true));
        // Ohne Scheiben und ohne Gewicht: nichts zu rechnen, keine Warnung
        mvc.perform(post(URL + "/plaetze").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klassen\":[{\"schluessel\":\"a\",\"plaetze\":5}]}"))
                .andExpect(jsonPath("$.gesamt").isEmpty())
                .andExpect(jsonPath("$.zuViel").value(false))
                .andExpect(jsonPath("$.vorschlag").isEmpty());
    }

    /** 11 L1: Mehr Scheiben, als die Runde erlaubt, gibt eine Frage. Altes Turnier ohne Angaben bleibt ohne Plätze. */
    @Test
    void scheibenHoechstensWieDieRundeErlaubt() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Zu viele","typ":"HALLE","datum":"2027-01-16","scheiben":500}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("höchstens")));
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Feld","typ":"FELD","datum":"2027-06-12","scheiben":24,"schuetzenJeScheibe":4}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scheibenwort").value("Ziele"))
                .andExpect(jsonPath("$.plaetzeGesamt").value(96))
                .andExpect(jsonPath("$.plaetzeJeKlasse").value(false));
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Wie bisher","typ":"HALLE","datum":"2027-01-16"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scheiben").isEmpty())
                .andExpect(jsonPath("$.plaetzeGesamt").isEmpty())
                .andExpect(jsonPath("$.mindestzahlKlasse").isEmpty())
                .andExpect(jsonPath("$.klassen[0].plaetze").isEmpty());
        mvc.perform(get(URL + "/typen?regelwerk=DSB"))
                .andExpect(jsonPath("$[?(@.runde == 'FELD')].scheibenwort", hasItem("Ziele")))
                .andExpect(jsonPath("$[?(@.runde == 'HALLE')].scheibenwort", hasItem("Scheiben")));
    }
}
