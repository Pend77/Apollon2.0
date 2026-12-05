package de.apollon.server.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Weitermeldung nur nach Ringen (07 E1, 04_Offene_Fragen Nr. 41 bis 43). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:weitermeldung;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/weitermeldung"})
@AutoConfigureMockMvc
class WeitermeldungTest {

    @Autowired
    MockMvc mvc;

    TestTurnier t;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Bezirk","typ":"HALLE","datum":"2027-01-16","distanzen":1,"meisterschaft":true,"ebene":"BEZIRK",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}],
                 "meisterschaftsdaten":{"startgeld":10,"qualiRinge":280,"qualiAnzahl":2}}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;R;m;01.01.1980
                Bert;B;BSC;R;m;01.01.1980
                Carl;C;BSC;R;m;01.01.1980
                Dora;D;SV;R;m;01.01.1980
                Emil;E;SV;R;m;01.01.1980
                """);
    }

    private ResultActions weitermeldung(String vorname, String wunsch, String grund) throws Exception {
        var anfrage = put(t.basis + "/teilnehmer/" + t.ids.get(vorname)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"klasseNummer\":1,\"durchgang\":1,\"weitermeldung\":\"" + wunsch + "\"}");
        if (grund != null) anfrage.header("X-Apollon-Grund", grund).header("X-Apollon-Bestaetigt", "true");
        return mvc.perform(anfrage);
    }

    /**
     * Limit 280: Anton verzichtet, Bert und Carl haben genau 280 und sind beide qualifiziert, obwohl nur 2 Plätze
     * angegeben sind. Dora liegt darunter, Emil hat kein Ergebnis.
     */
    @Test
    void verzichtUndGleichstandAnDerGrenze() throws Exception {
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.weitermeldungFragen").value(true));
        weitermeldung("Anton", "NEIN", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.weitermeldung").value("NEIN"))
                .andExpect(jsonPath("$.hinweise", hasItem("Möchte nicht weitergemeldet werden.")));
        t.ergebnis("Anton", 1, 295, 25, 5);
        t.ergebnis("Bert", 1, 280, 16, 8);
        t.ergebnis("Carl", 1, 280, 14, 12);
        t.ergebnis("Dora", 1, 279, 15, 9);
        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.qualifikation[0].namen", contains("Bert B", "Carl C")))
                .andExpect(jsonPath("$.qualifikation[0].meldungen[*].status",
                        contains("VERZICHTET", "QUALIFIZIERT", "QUALIFIZIERT", "UNTER_LIMIT", "OHNE_ERGEBNIS")))
                .andExpect(jsonPath("$.qualifikation[0].meldungen[0].statusText").value("verzichtet"));
    }

    /**
     * Gemeldetenliste als PDF und Meldedatei (07 E3). Die Meldedatei enthält nur, wer weitergeht, mit Vorleistung, und
     * lässt sich bei der höheren Meisterschaft direkt einlesen.
     */
    @Test
    void gemeldetenlisteUndMeldedatei() throws Exception {
        weitermeldung("Anton", "NEIN", null).andExpect(status().isOk());
        t.ergebnis("Anton", 1, 295, 25, 5);
        t.ergebnis("Bert", 1, 285, 20, 5);
        t.ergebnis("Dora", 1, 279, 15, 9);

        byte[] pdf = mvc.perform(get(t.basis + "/pdf/GEMELDETE")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        var reader = new org.openpdf.text.pdf.PdfReader(pdf);
        StringBuilder text = new StringBuilder();
        var extraktor = new org.openpdf.text.pdf.parser.PdfTextExtractor(reader);
        for (int s = 1; s <= reader.getNumberOfPages(); s++) text.append(extraktor.getTextFromPage(s));
        String alles = text.toString();
        org.junit.jupiter.api.Assertions.assertTrue(alles.contains("Gemeldetenliste"), alles);
        org.junit.jupiter.api.Assertions.assertTrue(alles.contains("Meldung zur Landesmeisterschaft"), alles);
        org.junit.jupiter.api.Assertions.assertTrue(alles.contains("Limit 280 Ringe"), alles);
        org.junit.jupiter.api.Assertions.assertTrue(alles.contains("Unter dem Limit"), alles);
        org.junit.jupiter.api.Assertions.assertTrue(alles.contains("Verzichtet"), alles);
        org.junit.jupiter.api.Assertions.assertTrue(alles.contains("Unterschrift"), alles);

        String csv = new String(mvc.perform(get(t.basis + "/meldung.csv")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertTrue(csv.contains("Bert;B;BSC;RECURVE;m;01.01.1980;"), csv);
        org.junit.jupiter.api.Assertions.assertTrue(csv.contains(";285;ja;qualifiziert"), csv);
        org.junit.jupiter.api.Assertions.assertFalse(csv.contains("Anton"), csv);
        org.junit.jupiter.api.Assertions.assertFalse(csv.contains("Dora"), csv);

        // Die Landesmeisterschaft liest die Meldedatei ein, die Ringe werden Vorleistung
        TestTurnier land = TestTurnier.mit(mvc, """
                {"name":"Land","typ":"HALLE","datum":"2027-02-20","distanzen":1,"meisterschaft":true,"ebene":"LAND",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, csv.substring(1));
        mvc.perform(get(land.basis + "/teilnehmer"))
                .andExpect(jsonPath("$.teilnehmer[0].vorname").value("Bert"))
                .andExpect(jsonPath("$.teilnehmer[0].vorleistung").value(285))
                .andExpect(jsonPath("$.teilnehmer[0].weitermeldung").value("JA"));
    }

    /** Nach dem Abschluss lässt sich der Verzicht in W8 ändern, mit Begründung und im Änderungsprotokoll. */
    @Test
    void nachAbschlussMitBegruendungUndProtokoll() throws Exception {
        t.ergebnis("Anton", 1, 295, 25, 5);
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        String w8 = t.basis + "/teilnehmer/" + t.ids.get("Anton") + "/weitermeldung";
        mvc.perform(put(w8).contentType(MediaType.APPLICATION_JSON).content("{\"weitermeldung\":\"NEIN\"}"))
                .andExpect(status().isPreconditionRequired());
        mvc.perform(put(w8).contentType(MediaType.APPLICATION_JSON).content("{\"weitermeldung\":\"NEIN\"}")
                        .header("X-Apollon-Grund", "Absage per Mail").header("X-Apollon-Bestaetigt", "true"))
                .andExpect(status().isOk());
        mvc.perform(get(t.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.qualifikation[0].meldungen[0].status").value("VERZICHTET"));
        mvc.perform(get(t.basis + "/aenderungen"))
                .andExpect(jsonPath("$.eintraege[*].neu", hasItem("verzichtet")))
                .andExpect(jsonPath("$.eintraege[*].grund", hasItem("Absage per Mail")));
    }

    /** Beim DFBV entscheidet das Limit nur über den Meistertitel, es gibt keine Weitermeldung (07 E1 Punkt 5). */
    @Test
    void ifaaOhneWeitermeldung() throws Exception {
        TestTurnier ifaa = TestTurnier.mit(mvc, """
                {"name":"DM DFBV","typ":"HALLE","regelwerk":"IFAA","runde":"HALLE","datum":"2027-01-16",
                 "meisterschaft":true,"ebene":"LAND",
                 "klassen":[{"bogenklasse":"FS_R","altersgruppe":"ERWACHSENE","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;Freestyle Limited Recurve;m;01.01.1980
                """);
        mvc.perform(get(ifaa.basis + "/teilnehmer")).andExpect(jsonPath("$.weitermeldungFragen").value(false));
        mvc.perform(get(ifaa.basis + "/ergebnisse")).andExpect(jsonPath("$.qualifikation").isEmpty());
    }
}
