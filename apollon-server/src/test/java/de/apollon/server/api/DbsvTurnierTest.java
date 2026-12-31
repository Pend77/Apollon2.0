package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe B5: Turniere nach der DBSV-Wettkampfordnung über die echte API. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:dbsvturnier;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/dbsvturnier"})
@AutoConfigureMockMvc
class DbsvTurnierTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

    /** FeWa (WKO Teil 9): erst Feldziele mit Pfeilwerten, dann Waldziele mit Treffer nach Pfeil. */
    @Test
    void fewaHatJeDurchgangEigeneEingabe() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DBSV FeWa","typ":"FELD","regelwerk":"DBSV","runde":"FEWA","datum":"2026-08-01",
                 "klassen":[{"bogenklasse":"RC","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Fritz;F;Rc;m;01.01.1990
                """);
        String scheibe = t.json(t.basis + "/eingabe/1/1");
        assertEquals("PFEILWERTE", JsonPath.read(scheibe, "$.schuetzen[0].jeDistanz[0].eingabeart"));
        assertEquals("TREFFER_NACH_PFEIL", JsonPath.read(scheibe, "$.schuetzen[0].jeDistanz[1].eingabeart"));
        assertNotNull(JsonPath.read(scheibe, "$.schuetzen[0].jeDistanz[1].zonen"));
        int feldPfeile = JsonPath.read(scheibe, "$.schuetzen[0].jeDistanz[0].pfeile");
        assertEquals(36, feldPfeile);

        // Durchgang 1 mit Pfeilwerten der Feldauflage: 36 mal 5 sind 180 und der Durchgang ist fertig
        long id = t.ids.get("Fritz");
        String pfeile = String.join(",", Collections.nCopies(feldPfeile, "\"5\""));
        mvc.perform(put(t.basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + id + ",\"pfeile\":[" + pfeile + "],\"version\":null}]}"))
                .andExpect(status().isOk());
        String danach = t.json(t.basis + "/eingabe/1/1");
        assertEquals(180, (int) JsonPath.read(danach, "$.schuetzen[0].ergebnisse[0].ringe"));
        // Eine 6 gibt es nur auf den Feldzielen, nicht im Waldteil
        mvc.perform(put(t.basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":2,\"eintraege\":[{\"teilnehmerId\":" + id + ",\"pfeile\":[\"6\"],\"version\":null}]}"))
                .andExpect(status().isBadRequest());
    }

    /** WKO 1.11.2: Rc Damen mit einer Meldung starten nach Bestätigung bei den Herren. */
    @Test
    void klasseMitZuWenigMeldungenWirdZusammengelegt() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DBSV LM","typ":"FREILUFT","regelwerk":"DBSV","runde":"R720","datum":"2026-06-20",
                 "meisterschaft":true,"ebene":"LAND",
                 "klassen":[{"bogenklasse":"RC","altersgruppe":"ALLGEMEIN","geschlecht":"WEIBLICH"},
                            {"bogenklasse":"RC","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Dora;D;Rc;w;01.01.1990
                H1;H;Rc;m;01.01.1990
                H2;H;Rc;m;01.01.1990
                H3;H;Rc;m;01.01.1990
                H4;H;Rc;m;01.01.1990
                H5;H;Rc;m;01.01.1990
                """);
        String e = t.json(t.basis + "/eroeffnung");
        assertTrue(JsonPath.<Boolean>read(e, "$.aktiv"));
        assertEquals(5, (int) JsonPath.read(e, "$.mindestens"));
        assertEquals(1, (int) JsonPath.read(e, "$.vorschlaege.length()"));
        assertEquals("ANDERES_GESCHLECHT", JsonPath.read(e, "$.vorschlaege[0].art"));
        assertTrue(JsonPath.<Boolean>read(e, "$.vorschlaege[0].zusammenlegen"));
        int klasse = JsonPath.read(e, "$.vorschlaege[0].klasseNummer");

        mvc.perform(post(t.basis + "/eroeffnung/bestaetigen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasseNummer\":" + klasse + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vorschlaege.length()").value(0));
        String liste = t.json(t.basis + "/teilnehmer");
        String herren = JsonPath.<List<String>>read(liste, "$.teilnehmer[?(@.vorname == 'H1')].klasse").get(0);
        assertEquals(List.of(herren), JsonPath.read(liste, "$.teilnehmer[?(@.vorname == 'Dora')].klasse"));

        // Eigene Mindestzahl des Landesverbands: ab 7 hat auch die Herrenklasse zu wenige
        mvc.perform(put(t.basis + "/eroeffnung/mindestzahlen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mindestens\":7,\"mindestensJugend\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mindestens").value(7))
                .andExpect(jsonPath("$.mindestensJugend").value(3))
                .andExpect(jsonPath("$.vorschlaege[0].art").value("KEIN_ZIEL"));
    }

    /** 13 B4, WKO 1.11.2: Die zwei Besten einer nicht eröffneten Klasse dürfen mit Wildcard in die höhere Klasse. */
    @Test
    void wildcardFuerDieZweiBesten() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DBSV Wildcard","typ":"FREILUFT","regelwerk":"DBSV","runde":"R720","datum":"2026-06-20",
                 "meisterschaft":true,"ebene":"LAND",
                 "klassen":[{"bogenklasse":"RC","altersgruppe":"U15","geschlecht":"MAENNLICH"},
                            {"bogenklasse":"RC","altersgruppe":"U21","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Eins;E;Rc;m;01.06.2012
                Zwei;Z;Rc;m;01.06.2012
                Drei;D;Rc;m;01.06.2012
                Alt1;A;Rc;m;01.06.2006
                Alt2;A;Rc;m;01.06.2006
                Alt3;A;Rc;m;01.06.2006
                Alt4;A;Rc;m;01.06.2006
                """);
        jdbc.update("UPDATE teilnehmer SET vorleistung = 500 WHERE id = ?", t.ids.get("Eins"));
        jdbc.update("UPDATE teilnehmer SET vorleistung = 450 WHERE id = ?", t.ids.get("Zwei"));
        jdbc.update("UPDATE teilnehmer SET vorleistung = 400 WHERE id = ?", t.ids.get("Drei"));
        String e = mvc.perform(put(t.basis + "/eroeffnung/mindestzahlen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mindestens\":null,\"mindestensJugend\":4}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.vorschlaege[0].wildcard").value(true))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(List.of(500, 450), JsonPath.read(e, "$.vorschlaege[0].wildcards[*].vorleistung"));
        int klasse = JsonPath.read(e, "$.vorschlaege[0].klasseNummer");
        String frage = "{\"klasseNummer\":" + klasse + ",\"teilnehmer\":%s}";

        mvc.perform(post(t.basis + "/eroeffnung/wildcard").contentType(MediaType.APPLICATION_JSON).content(frage.formatted(t.ids.get("Drei"))))
                .andExpect(status().isBadRequest());
        // Zwei wünscht es, Eins bleibt übrig, Drei rückt nicht nach
        mvc.perform(post(t.basis + "/eroeffnung/wildcard").contentType(MediaType.APPLICATION_JSON).content(frage.formatted(t.ids.get("Zwei"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vorschlaege[0].wildcards[*].vorleistung").value(org.hamcrest.Matchers.contains(500)));
        String liste = t.json(t.basis + "/teilnehmer");
        assertEquals(JsonPath.<List<String>>read(liste, "$.teilnehmer[?(@.vorname == 'Alt1')].klasse"),
                JsonPath.<List<String>>read(liste, "$.teilnehmer[?(@.vorname == 'Zwei')].klasse"));
        mvc.perform(post(t.basis + "/eroeffnung/wildcard").contentType(MediaType.APPLICATION_JSON).content(frage.formatted(t.ids.get("Eins"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.vorschlaege[0].wildcards.length()").value(0));
    }

    /** 13 B2, WKO 1.13: Schießen Damen und Herren zusammen, nennt die Ergebnisliste beide. */
    @Test
    void mannschaftswertungNenntAlleKlassen() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DBSV Mannschaft","typ":"FREILUFT","regelwerk":"DBSV","runde":"R720","datum":"2026-06-21","mannschaften":true,
                 "klassen":[{"bogenklasse":"RC","altersgruppe":"ALLGEMEIN","geschlecht":"WEIBLICH"},
                            {"bogenklasse":"RC","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Dora;D;SV Nord;Rc;w;01.01.1990
                Hans;H;SV Nord;Rc;m;01.01.1990
                Heiko;H;SV Nord;Rc;m;01.01.1990
                """);
        mvc.perform(post(t.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"SV Nord 1\",\"teilnehmer\":["
                + t.ids.get("Dora") + "," + t.ids.get("Hans") + "," + t.ids.get("Heiko") + "]}")).andExpect(status().isCreated());
        for (String n : List.of("Dora", "Hans", "Heiko")) t.ergebnis(n, 1, 250, 5, 1);
        assertEquals(List.of("Recurve Damen und Herren"),
                JsonPath.read(t.json(t.basis + "/ergebnisse"), "$.mannschaften[*].titel"));
    }

    /** WKO 7.5: Finale im Feld über alle Bogenklassen, gesetzt nach Bogenfaktor, Frauen mal 1,1. */
    @Test
    void feldFinaleUeberAlleBogenklassen() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DBSV Feld","typ":"FELD","regelwerk":"DBSV","runde":"FELD","datum":"2026-07-11","finale":true,
                 "klassen":[{"bogenklasse":"RC","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"},
                            {"bogenklasse":"CU","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"},
                            {"bogenklasse":"BB","altersgruppe":"ALLGEMEIN","geschlecht":"WEIBLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Rolf;R;Rc;m;01.01.1990
                Rudi;R;Rc;m;01.01.1990
                Carl;C;Cu;m;01.01.1990
                Bea;B;Bb;w;01.01.1990
                """);
        // Gesamt: Rolf 300 (mal 0,70 = 210), Rudi 280 (196), Carl 310 (mal 0,67 = 207,7), Bea 260 (mal 0,75 mal 1,1 = 214,5)
        int[][] ringe = {{150, 150}, {140, 140}, {155, 155}, {130, 130}};
        String[] namen = {"Rolf", "Rudi", "Carl", "Bea"};
        for (int i = 0; i < namen.length; i++) {
            for (int d = 1; d <= 2; d++) t.ergebnis(namen[i], d, ringe[i][d - 1], 10, 5);
        }
        t.amtlich();
        String gs = t.json(t.basis + "/gleichstaende");
        assertEquals(1, (int) JsonPath.read(gs, "$.klassen.length()"));
        assertEquals("GESAMT", JsonPath.read(gs, "$.klassen[0].wettbewerb"));
        assertEquals(4, (int) JsonPath.read(gs, "$.klassen[0].finalgroesse"));
        int anker = JsonPath.read(gs, "$.klassen[0].nummer");

        String finale = mvc.perform(post(t.basis + "/finale/" + anker + "/erstellen?wettbewerb=GESAMT"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals("GESAMT", JsonPath.read(finale, "$[0].wettbewerb"));
        assertTrue(JsonPath.<Boolean>read(finale, "$[0].parcours"));
        // Halbfinale 1 gegen 4: Bea gegen Rudi, 2 gegen 3: Rolf gegen Carl. Je Match 4 Pfeile, einer je Stand
        List<String> setz1 = JsonPath.read(finale, "$[0].runden[0].matches[?(@.a.setz == 1)].a.name");
        assertTrue(setz1.get(0).contains("Bea"));
        List<String> gegner1 = JsonPath.read(finale, "$[0].runden[0].matches[?(@.a.setz == 1)].b.name");
        assertTrue(gegner1.get(0).contains("Rudi"));
        assertEquals(4, (int) JsonPath.read(finale, "$[0].runden[0].matches[0].maxPassen"));
    }

    /** 13 B3, 04 Nr. 92: völlig Gleiche an der Finalgrenze stechen, danach lost W6 die Setzposition. */
    @Test
    void gleichstandImGesamtfinale() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DBSV Feld gleich","typ":"FELD","regelwerk":"DBSV","runde":"FELD","datum":"2026-07-11","finale":true,
                 "klassen":[{"bogenklasse":"RC","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Eins;E;Rc;m;01.01.1990
                Zwei;Z;Rc;m;01.01.1990
                Drei;D;Rc;m;01.01.1990
                Vier;V;Rc;m;01.01.1990
                Fuenf;F;Rc;m;01.01.1990
                """);
        int[] ringe = {150, 145, 140, 140, 140};
        String[] namen = {"Eins", "Zwei", "Drei", "Vier", "Fuenf"};
        for (int i = 0; i < namen.length; i++) for (int d = 1; d <= 2; d++) t.ergebnis(namen[i], d, ringe[i], 10, 5);
        t.amtlich();
        String gs = t.json(t.basis + "/gleichstaende");
        assertEquals(List.of("STECHEN"), JsonPath.read(gs, "$.klassen[0].faelle[*].art"));
        assertEquals(2, (int) JsonPath.read(gs, "$.klassen[0].faelle[0].plaetze"));
        int anker = JsonPath.read(gs, "$.klassen[0].nummer");
        // Ohne Entscheidung kein Finale
        mvc.perform(post(t.basis + "/finale/" + anker + "/erstellen?wettbewerb=GESAMT")).andExpect(status().isBadRequest());

        gs = mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON).content("{\"klasse\":" + anker
                        + ",\"wettbewerb\":\"GESAMT\",\"weiter\":[" + t.ids.get("Vier") + "," + t.ids.get("Fuenf") + "]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(List.of("STECHEN", "LOS"), JsonPath.read(gs, "$.klassen[0].faelle[*].art"));
        assertEquals(List.of(true, false), JsonPath.read(gs, "$.klassen[0].faelle[*].erledigt"));
        gs = mvc.perform(post(t.basis + "/gleichstaende/losen?klasse=" + anker + "&wettbewerb=GESAMT"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(List.of(true, true), JsonPath.read(gs, "$.klassen[0].faelle[*].erledigt"));
        assertEquals(1, (int) JsonPath.read(gs, "$.klassen[0].auslosungen.length()"));

        // In der Klasse teilen sich alle drei weiter den dritten Platz (WKO 7.4.5)
        assertEquals(List.of(1, 2, 3, 3, 3), JsonPath.read(t.json(t.basis + "/ergebnisse"), "$.klassen[0].zeilen[*].platz"));
        String finale = mvc.perform(post(t.basis + "/finale/" + anker + "/erstellen?wettbewerb=GESAMT"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(finale.contains("Drei"));
        assertTrue(finale.contains("Fuenf") && finale.contains("Vier"));
    }

    /** WKO 1.10.4: Ende der Einspruchsfrist steht auf der Ergebnisliste, sobald sie ausgehängt ist. */
    @Test
    void einspruchsfristNachDemAushang() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"DBSV Halle","typ":"HALLE","regelwerk":"DBSV","runde":"HALLE_18","datum":"2026-12-12",
                 "klassen":[{"bogenklasse":"RC","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Hans;H;Rc;m;01.01.1990
                """);
        String vorher = t.json(t.basis + "/ergebnisse");
        assertEquals(15, (int) JsonPath.read(vorher, "$.einspruchMinuten"));
        assertNull(JsonPath.read(vorher, "$.einspruchBis"));
        mvc.perform(post(t.basis + "/aushang")).andExpect(status().is2xxSuccessful());
        String nachher = t.json(t.basis + "/ergebnisse");
        assertNotNull(JsonPath.read(nachher, "$.einspruchBis"));
    }
}
