package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 07 Aufgabe D2: Finalzettel als PDF, ein Blatt je Match. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:finalzettel;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class FinalzettelTest {

    @Autowired
    MockMvc mvc;

    private TestTurnier halle() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Finalzettel","typ":"HALLE","datum":"2027-01-16","ort":"Großenkneten","distanzen":1,"finale":true,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":4}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Eins;Müller;BSC Köln;R;m;01.01.1980
                Zwei;R;SV Süd;R;m;01.01.1980
                Drei;R;SV Süd;R;m;01.01.1980
                Vier;Becker;SV Nord;R;m;01.01.1980
                """);
        t.ergebnis("Eins", 1, 290, 20, 10);
        t.ergebnis("Zwei", 1, 285, 15, 15);
        t.ergebnis("Drei", 1, 280, 10, 20);
        t.ergebnis("Vier", 1, 275, 5, 25);
        t.amtlich();
        return t;
    }

    private static String seite(byte[] pdf, int seite) throws Exception {
        return new PdfTextExtractor(new PdfReader(pdf)).getTextFromPage(seite);
    }

    /** 13 B5: Die geplante Uhrzeit steht auf dem Zettel und im Finalbaum und übersteht ein neues Erstellen. */
    @Test
    void geplanteUhrzeitJeRunde() throws Exception {
        TestTurnier t = halle();
        mvc.perform(put(t.basis + "/finale/1/uhrzeit").contentType(MediaType.APPLICATION_JSON).content("{\"runde\":1,\"uhrzeit\":\"14:30\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].zeiten[*].name").value(org.hamcrest.Matchers.contains("Halbfinale", "Um Platz 3", "Finale")))
                .andExpect(jsonPath("$[0].zeiten[0].uhrzeit").value("14:30"));
        // Schon auf den leeren Zetteln
        String leer = seite(pdf(t.basis + "/pdf/FINALZETTEL?klasse=1&runde=1"), 1);
        assertTrue(leer.contains("Uhrzeit: 14:30 Uhr"), leer);
        assertTrue(seite(pdf(t.basis + "/pdf/FINALZETTEL?klasse=1&runde=2"), 1).contains("Uhrzeit: ____"));
        mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isOk());
        assertTrue(seite(pdf(t.basis + "/pdf/FINALZETTEL?klasse=1&runde=1"), 1).contains("Uhrzeit: 14:30 Uhr"));
        mvc.perform(get(t.basis + "/finalbaum")).andExpect(jsonPath("$.baeume[0].runden[0].uhrzeit").value("14:30"));

        mvc.perform(put(t.basis + "/finale/1/uhrzeit").contentType(MediaType.APPLICATION_JSON).content("{\"runde\":1,\"uhrzeit\":null}"))
                .andExpect(jsonPath("$[0].zeiten[0].uhrzeit").value(org.hamcrest.Matchers.nullValue()));
        mvc.perform(put(t.basis + "/finale/1/uhrzeit").contentType(MediaType.APPLICATION_JSON).content("{\"runde\":5,\"uhrzeit\":\"15:00\"}"))
                .andExpect(status().isBadRequest());
    }

    /** Zum Anschauen des Layouts: target/testdaten/<name>. */
    private static void beispiel(String name, byte[] pdf) throws Exception {
        java.nio.file.Path p = java.nio.file.Path.of("target", "testdaten", name);
        java.nio.file.Files.createDirectories(p.getParent());
        java.nio.file.Files.write(p, pdf);
    }

    private byte[] pdf(String url) throws Exception {
        return mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
    }

    @Test
    void halbfinaleMitBeidenNamenRundeUndDreiUnterschriften() throws Exception {
        TestTurnier t = halle();
        mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isOk());

        byte[] pdf = mvc.perform(get(t.basis + "/pdf/FINALZETTEL?klasse=1&runde=1"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("Halbfinale.pdf")))
                .andReturn().getResponse().getContentAsByteArray();
        assertEquals(2, new PdfReader(pdf).getNumberOfPages(), "ein Blatt je Match");
        beispiel("finalzettel-einzel.pdf", pdf);
        String text = seite(pdf, 1);
        // Finaltabelle: 1 gegen 4
        assertTrue(text.contains("Eins Müller"), text);
        assertTrue(text.contains("Vier Becker"), text);
        assertTrue(text.contains("BSC Köln"), text);
        assertTrue(text.contains("Setzplatz 1"), text);
        assertTrue(text.contains("Halbfinale, Match 1"), text);
        assertTrue(text.contains("Recurve Herren, Einzel"), text);
        assertTrue(text.contains("16.01.2027, Großenkneten"), text);
        assertTrue(text.contains("Satzpunkte"), text);
        assertTrue(text.contains("Näher am Zentrum"), text);
        assertTrue(text.contains("Unterschrift Schütze A"), text);
        assertTrue(text.contains("Unterschrift Schütze B"), text);
        assertTrue(text.contains("Unterschrift Schreiber oder Kampfrichter"), text);
        assertFalse(text.contains("Exemplar"), "mit Tablet nur ein Exemplar: " + text);
        assertTrue(seite(pdf, 2).contains("Halbfinale, Match 2"));

        // Nur auf Papier: zwei Exemplare je Match (WA Book 3, 12.1.1)
        byte[] papier = pdf(t.basis + "/pdf/FINALZETTEL?klasse=1&runde=1&papier=true");
        assertEquals(4, new PdfReader(papier).getNumberOfPages());
        assertTrue(seite(papier, 2).contains("Exemplar 2 von 2"));
    }

    /** 07 D5: zwei QR-Codes, der Live-Finalbaum der Klasse und die Eingabe genau dieses Matches. */
    @Test
    void zweiLinksMitDerMatchId() throws Exception {
        TestTurnier t = halle();
        String u = mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        Number match = com.jayway.jsonpath.JsonPath.<java.util.List<Number>>read(u, "$[0].runden[?(@.runde == 1)].matches[0].id").get(0);
        long turnier = Long.parseLong(t.basis.replaceAll("\\D", ""));
        byte[] pdf = pdf(t.basis + "/pdf/FINALZETTEL?klasse=1&runde=1&adresse=http://192.168.178.73:8080/");
        beispiel("finalzettel-qr.pdf", pdf);
        // Die Adresse steht klein unter dem Code und darf dort umbrechen
        String text = seite(pdf, 1).replaceAll("\\s", "");
        assertTrue(text.contains("Live-Finalbaum") && text.contains("EingabeamTablet"), text);
        assertTrue(text.contains("http://192.168.178.73:8080/finale/" + turnier + "?klasse=1"), text);
        assertTrue(text.contains("http://192.168.178.73:8080/eingabe/" + turnier + "/finale/" + match), text);

        // Auch das Gold, dessen Paarung noch offen ist, führt auf den Finalbaum
        String gold = seite(pdf(t.basis + "/pdf/FINALZETTEL?klasse=1&runde=2&adresse=http://x:8080"), 1).replaceAll("\\s", "");
        assertTrue(gold.contains("http://x:8080/finale/" + turnier), gold);
    }

    @Test
    void leerzettelFuerRundenOhnePaarung() throws Exception {
        TestTurnier t = halle();
        // Finale noch nicht erstellt: die Größe steht aber fest, also gibt es leere Blätter
        byte[] alle = pdf(t.basis + "/pdf/FINALZETTEL?klasse=1");
        // Halbfinale 2, Gold 1, Bronze 1
        assertEquals(4, new PdfReader(alle).getNumberOfPages());
        String gold = seite(alle, 3);
        assertTrue(gold.contains("Gold, Match 1"), gold);
        assertFalse(gold.contains("Eins Müller"), gold);
        assertTrue(seite(alle, 4).contains("Bronze, Match 1"));

        mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isOk());
        String finale = seite(pdf(t.basis + "/pdf/FINALZETTEL?klasse=1&runde=2"), 1);
        assertTrue(finale.contains("Gold"), finale);
        assertFalse(finale.contains("Müller"), "Paarung steht noch nicht fest: " + finale);
    }

    @Test
    void falscheAngabenWerdenAbgewiesen() throws Exception {
        TestTurnier t = halle();
        mvc.perform(get(t.basis + "/pdf/FINALZETTEL"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Klasse")));
        mvc.perform(get(t.basis + "/pdf/FINALZETTEL?klasse=1&runde=5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Runde")));
        mvc.perform(get(t.basis + "/pdf/FINALZETTEL?klasse=1&wettbewerb=MANNSCHAFT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("kein Finale")));
    }

    @Test
    void mannschaftMitMitgliedernUndKuerzel() throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n");
        for (char v : "ABCD".toCharArray()) {
            for (int i = 1; i <= 3; i++) csv.append(v).append(i).append(";X;SV ").append(v).append(";R;m;01.01.1990\n");
        }
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Teamzettel","typ":"FREILUFT","datum":"2027-06-05","distanzen":2,"finale":true,"mannschaften":true,
                 "mannschaftsregel":"SPO",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":0}]}
                """, csv.toString());
        int[] ringe = {300, 290, 280, 270};
        for (int i = 0; i < 4; i++) {
            char v = "ABCD".charAt(i);
            mvc.perform(post(t.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"" + v + "\",\"teilnehmer\":[" + t.ids.get(v + "1") + "," + t.ids.get(v + "2") + ","
                            + t.ids.get(v + "3") + "]}")).andExpect(status().isCreated());
            for (int n = 1; n <= 3; n++) for (int d = 1; d <= 2; d++) t.ergebnis(v + "" + n, d, ringe[i], 10, 4);
        }
        t.amtlich();
        mvc.perform(post(t.basis + "/finale/1/erstellen?wettbewerb=MANNSCHAFT")).andExpect(status().isOk());

        byte[] pdf = pdf(t.basis + "/pdf/FINALZETTEL?klasse=1&wettbewerb=MANNSCHAFT&runde=1");
        beispiel("finalzettel-mannschaft.pdf", pdf);
        assertEquals(2, new PdfReader(pdf).getNumberOfPages());
        String text = seite(pdf, 1);
        assertTrue(text.contains("Mitglieder mit Kürzel"), text);
        assertTrue(text.contains("A1 X"), text);
        assertTrue(text.contains("Pfeil 6"), "6 Pfeile je Satz: " + text);
        assertTrue(text.contains("Kürzel"), text);
        assertTrue(text.contains("Unterschrift Mannschaftsführer A"), text);
    }
}
