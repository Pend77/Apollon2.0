package de.apollon.server.api;

import de.apollon.server.pdf.PdfDokument;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Aufgabe A1: Ergebnisliste als PDF aus dem Server. Der Text wird mit OpenPDF wieder ausgelesen. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pdf;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class PdfControllerTest {

    private static final String HALLE = """
            {"name":"%s","typ":"HALLE","datum":"2027-01-16","ort":"Großenkneten","distanzen":2,
             "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
            """;

    @Autowired
    MockMvc mvc;

    @Test
    void ergebnislisteMitNamenUndSummenAufEinerSeite() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, HALLE.formatted("Kreismeisterschaft Halle"), """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Jürgen;Müller;BSC Köln;R;m;01.01.1980
                Bert;Becker;SV Süd;R;m;01.01.1980
                """);
        t.ergebnis("Jürgen", 1, 281, 20, 8);
        t.ergebnis("Jürgen", 2, 279, 18, 10);
        t.ergebnis("Bert", 1, 270, 12, 14);
        t.ergebnis("Bert", 2, 272, 12, 16);

        byte[] pdf = mvc.perform(get(t.basis + "/pdf/ERGEBNISLISTE"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString("inline")))
                .andExpect(header().string("Content-Disposition", containsString("Ergebnisliste%20Kreismeisterschaft%20Halle.pdf")))
                .andReturn().getResponse().getContentAsByteArray();

        PdfReader reader = new PdfReader(pdf);
        assertEquals(1, reader.getNumberOfPages());
        String text = new PdfTextExtractor(reader).getTextFromPage(1);
        assertTrue(text.contains("Ergebnisliste, Halle, 16.01.2027, Großenkneten"), text);
        assertTrue(text.contains("Recurve Herren"), text);
        // Umlaute kommen aus der eingebetteten Schrift
        assertTrue(text.contains("Müller, Jürgen"), text);
        assertTrue(text.contains("BSC Köln"), text);
        assertTrue(text.contains("281 / 279"), text);
        assertTrue(text.contains("560"), text);
        assertTrue(text.contains("542"), text);
        assertTrue(text.indexOf("Müller") < text.indexOf("Becker"), "Platz 1 steht vor Platz 2: " + text);
        assertTrue(text.contains("Seite 1 von 1"), text);
    }

    /** Lange Listen gehen über mehrere Seiten. Jede Seite kennt die Gesamtzahl, Klasse und Spaltenköpfe wiederholen sich. */
    @Test
    void langeListeHatDieRichtigeSeitenzahl() throws Exception {
        String turnier = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON)
                        .content(HALLE.formatted("Großes Turnier")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String basis = "/api/turnier/" + com.jayway.jsonpath.JsonPath.read(turnier, "$.id");
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n");
        for (int i = 1; i <= 150; i++) csv.append("Paul;Schuetze").append(String.format("%03d", i)).append(";BSC;R;m;01.01.1980\n");
        mvc.perform(post(basis + "/teilnehmer/import?nurPruefen=false").contentType(MediaType.TEXT_PLAIN).content(csv.toString()))
                .andExpect(status().isOk());

        byte[] pdf = mvc.perform(get(basis + "/pdf/ERGEBNISLISTE")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        PdfReader reader = new PdfReader(pdf);
        int seiten = reader.getNumberOfPages();
        assertTrue(seiten >= 3, "150 Zeilen passen nicht auf zwei Seiten, es sind " + seiten);
        PdfTextExtractor extraktor = new PdfTextExtractor(reader);
        StringBuilder alles = new StringBuilder();
        for (int s = 1; s <= seiten; s++) {
            String text = extraktor.getTextFromPage(s);
            assertTrue(text.contains("Seite " + s + " von " + seiten), "Seite " + s + ": " + text);
            assertTrue(text.contains("Recurve Herren") && text.contains("Verein"), "Kopf fehlt auf Seite " + s);
            alles.append(text);
        }
        for (int i = 1; i <= 150; i++) {
            String name = "Schuetze" + String.format("%03d", i);
            assertTrue(alles.indexOf(name) >= 0, name + " fehlt");
        }
        assertTrue(extraktor.getTextFromPage(1).contains("Zwischenstand"), "ohne Ergebnisse ist es ein Zwischenstand");
    }

    @Test
    void ergebnislisteEinerStartgruppe() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, HALLE.formatted("Vereinsturnier"), """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anna;Abel;BSC;R;m;01.01.1980
                """);
        mvc.perform(get(t.basis + "/pdf/ERGEBNISLISTE?durchgang=1"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("Vereinsturnier%201.%20Startgruppe.pdf")));
    }

    @Test
    void andereDrucksachenGibtEsNochNichtAlsPdf() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, HALLE.formatted("Ohne PDF"), """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anna;Abel;BSC;R;m;01.01.1980
                """);
        mvc.perform(get(t.basis + "/pdf/STARTNUMMERN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Diese Drucksache gibt es noch nicht als PDF."));
    }

    /** Baustein für spätere Drucksachen (Schießzettel, Matchzettel): QR-Code als Vektor, Kopf mit Logo. */
    @Test
    void qrCodeUndLogoImPdf() throws Exception {
        byte[] logo = java.util.Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");
        byte[] pdf = PdfDokument.erzeuge(new PdfDokument.Kopf("QR-Test", "Untertitel", logo, LocalDateTime.of(2027, 1, 16, 9, 30)),
                d -> d.qr("http://192.168.178.73:8080/eingabe/1/1/7", 30));
        PdfReader reader = new PdfReader(pdf);
        assertEquals(1, reader.getNumberOfPages());
        String text = new PdfTextExtractor(reader).getTextFromPage(1);
        assertTrue(text.contains("Stand 16.01.2027 09:30 Uhr"), text);
        assertTrue(text.contains("Untertitel"), text);
    }
}
