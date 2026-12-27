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

import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reine Mannschaftsturniere (14 M8, 07 H2). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:nurmannschaften", "apollon.datenverzeichnis=target/testdaten/nurmannschaften"})
@AutoConfigureMockMvc
class NurMannschaftenTest {

    @Autowired
    MockMvc mvc;

    TestTurnier t;

    @BeforeEach
    void vorbereiten() throws Exception {
        // Otto ist einzeln gemeldet und gehört zu keiner Mannschaft
        t = TestTurnier.mit(mvc, """
                {"name":"Mannschaftsturnier","typ":"HALLE","datum":"2027-02-06","distanzen":1,"mannschaften":true,
                 "mannschaftsregel":"APOLLON","nurMannschaften":true,"finale":true,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":8}]}
                """, "Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\nOtto;Allein;SV Z;R;m;01.01.1990\n");
    }

    private ResultActions anmelden(String verein, int anzahl) throws Exception {
        String schuetzen = IntStream.rangeClosed(1, anzahl).mapToObj(i -> "{\"vorname\":\"" + verein.charAt(3) + i
                + "\",\"nachname\":\"Meier\",\"geburtsdatum\":\"1990-01-0" + i + "\"}").collect(Collectors.joining(","));
        return mvc.perform(post(t.basis + "/mannschaften/anmelden").contentType(MediaType.APPLICATION_JSON)
                .content("{\"verein\":\"" + verein + "\",\"klasseNummer\":1,\"schuetzen\":[" + schuetzen + "]}"));
    }

    private void einteilen() throws Exception {
        mvc.perform(post(t.basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"AUSLOSEN\",\"zufallsSamen\":7}")).andExpect(status().isOk());
    }

    @Test
    void anmeldenPrueftDieZahlUndLegtBeiFehlernNiemandenAn() throws Exception {
        anmelden("SV A", 2).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("3 bis 4 Schützen, gemeldet sind 2")));
        anmelden("SV A", 5).andExpect(status().isBadRequest());
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.teilnehmer", hasSize(1)));
        anmelden("SV A", 4).andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("SV A")).andExpect(jsonPath("$.namen", hasSize(4)));
        // Der dritte Name fehlt: auch die ersten beiden dürfen nicht bleiben
        mvc.perform(post(t.basis + "/mannschaften/anmelden").contentType(MediaType.APPLICATION_JSON).content("""
                {"verein":"SV B","klasseNummer":1,"schuetzen":[{"vorname":"X","nachname":"Eins"},{"vorname":"Y","nachname":"Zwei"},{"vorname":"Z","nachname":""}]}
                """)).andExpect(status().isBadRequest());
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.teilnehmer", hasSize(5)))
                .andExpect(jsonPath("$.nurMannschaften").value(true))
                .andExpect(jsonPath("$.ohneMannschaft", contains("Otto Allein")));
    }

    @Test
    void eineMannschaftJeScheibeUndHinweisFuerSchuetzenOhneMannschaft() throws Exception {
        for (String v : List.of("SV A", "SV B", "SV C")) anmelden(v, v.equals("SV B") ? 3 : 4).andExpect(status().isCreated());
        einteilen();
        String p = t.json(t.basis + "/scheibenplan");
        List<Integer> nummern = JsonPath.read(p, "$.durchgaenge[0].scheiben[*].nummer");
        assertEquals(4, nummern.size());
        for (int i = 0; i < 4; i++) {
            List<String> teams = JsonPath.read(p, "$.durchgaenge[0].scheiben[" + i + "].plaetze[*].mannschaft");
            assertEquals(1, new HashSet<>(teams).size(), "Scheibe " + nummern.get(i));
            assertEquals(teams.contains(null) ? 1 : "SV B".equals(teams.get(0)) ? 3 : 4, teams.size());
        }
        List<String> warnungen = JsonPath.read(p, "$.durchgaenge[0].warnungen");
        assertTrue(warnungen.contains("Ohne Mannschaft und damit ohne Wertung: Otto Allein."), warnungen.toString());

        // Nachmeldung: die neue Mannschaft bekommt eine eigene Scheibe, der freie Platz bei SV B bleibt frei
        anmelden("SV D", 3).andExpect(status().isCreated());
        mvc.perform(post(t.basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON).content("{\"proScheibe\":4,\"verteilung\":\"NUR_NEUE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.durchgaenge[0].scheiben[4].plaetze[*].mannschaft", contains("SV D", "SV D", "SV D")));
        mvc.perform(get("/api/turnier/" + t.basis.substring(t.basis.lastIndexOf('/') + 1) + "/ablauf"))
                .andExpect(jsonPath("$..[?(@.station == 'TEILNEHMER')].ampel", hasItem("GELB")));
    }

    @Test
    void listenMonitorUndExportZeigenKeineEinzelplaetze() throws Exception {
        anmelden("SV A", 4).andExpect(status().isCreated());
        anmelden("SV B", 3).andExpect(status().isCreated());
        einteilen();
        List<Object> zeilen = JsonPath.read(t.json(t.basis + "/teilnehmer"), "$.teilnehmer");
        for (Object z : zeilen) t.ids.put(JsonPath.read(z, "$.vorname"), ((Number) JsonPath.read(z, "$.id")).longValue());

        t.ergebnis("A1", 1, 260, 10, 10);
        t.ergebnis("B1", 1, 250, 10, 10);
        t.ergebnis("B2", 1, 250, 10, 10);
        // Zwischenstand auf dem Monitor: SV B mit zwei Ergebnissen vorn
        mvc.perform(get(t.basis + "/monitor")).andExpect(jsonPath("$.klassen", hasSize(1)))
                .andExpect(jsonPath("$.klassen[0].zeilen[*].name", contains("SV B", "SV A")))
                .andExpect(jsonPath("$.klassen[0].zeilen[0].ringe").value(500))
                .andExpect(jsonPath("$.klassen[0].zeilen[0].verein", containsString("B1 Meier")));

        t.ergebnis("A2", 1, 260, 10, 10);
        t.ergebnis("A3", 1, 250, 10, 10);
        t.ergebnis("A4", 1, 240, 10, 10);
        t.ergebnis("B3", 1, 250, 10, 10);
        t.ergebnis("Otto", 1, 270, 10, 10);
        mvc.perform(get(t.basis + "/ergebnisse")).andExpect(jsonPath("$.nurMannschaften").value(true))
                .andExpect(jsonPath("$.klassen", hasSize(0))).andExpect(jsonPath("$.qualifikation", hasSize(0)))
                .andExpect(jsonPath("$.mannschaften", hasSize(1)))
                .andExpect(jsonPath("$.mannschaften[0].zeilen[*].name", contains("SV A", "SV B")))
                .andExpect(jsonPath("$.mannschaften[0].zeilen[0].ringe").value(770));
        // Kein Einzelfinale, obwohl die Anfrage eins nennt
        mvc.perform(get(t.basis + "/gleichstaende")).andExpect(jsonPath("$.klassen", hasSize(0)));

        String csv = new String(mvc.perform(get(t.basis + "/ergebnisse.csv")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsByteArray(), Charset.forName("windows-1252"));
        List<String> l = new ArrayList<>(csv.lines().toList());
        assertEquals("Rang;Mannschaft;Verein;K_Name;Schützen;GesSum;ZehnG;NeunG", l.get(0));
        assertTrue(l.get(1).startsWith("1;SV A;SV A;Recurve Herren;"), l.get(1));
        assertEquals(3, l.size());
        assertFalse(csv.contains("Allein"));
    }

    @Test
    void ohneMannschaftswertungGehtEsNicht() throws Exception {
        mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"X","typ":"HALLE","datum":"2027-02-06","distanzen":1,"mannschaften":false,"nurMannschaften":true}
                """)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("braucht eine Mannschaftswertung")));
    }

    /** Die Einstellung geht in das Turnier des nächsten Jahres mit (07 G1) und lässt sich vor den Ergebnissen ändern (14 M3). */
    @Test
    void einstellungGehtInDieVorlageMit() throws Exception {
        String id = t.basis.substring(t.basis.lastIndexOf('/') + 1);
        mvc.perform(get("/api/vorlagen/vorbelegung?quelle=turnier:" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.nurMannschaften").value(true));
        mvc.perform(get(t.basis + "/einstellungen")).andExpect(jsonPath("$.vorbelegung.nurMannschaften").value(true));
    }
}
