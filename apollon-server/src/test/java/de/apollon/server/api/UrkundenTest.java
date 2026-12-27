package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Urkunden (14 M14): Vorlagen, Text mit echten Ergebnissen, Titel nach SpO 0.14.1. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:urkunden;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class UrkundenTest {

    @Autowired
    MockMvc mvc;

    private TestTurnier turnier() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"LM Halle","typ":"HALLE","datum":"2027-03-06","ort":"Hamm","veranstalter":"Westfalen","distanzen":1,"durchgaenge":2,
                 "termine":[{"datum":"2027-03-06"},{"datum":"2027-03-07"}],"meisterschaft":true,"ebene":"LAND",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","durchgang":1}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;Ärmel;BSC;R;m;01.01.1980
                Bert;Becker;BSC;R;m;01.01.1980
                Carl;Conrad;BSC;R;m;01.01.1980
                """);
        mvc.perform(post(t.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"BSC I\",\"teilnehmer\":["
                + t.ids.get("Anton") + "," + t.ids.get("Bert") + "," + t.ids.get("Carl") + "]}")).andExpect(status().isCreated());
        t.ergebnis("Anton", 1, 281, 20, 8);
        t.ergebnis("Bert", 1, 270, 12, 14);
        t.ergebnis("Carl", 1, 250, 9, 9);
        return t;
    }

    @Test
    void schlichtUndVordruckMitEchtenErgebnissen() throws Exception {
        TestTurnier t = turnier();
        List<String> schlicht = seiten(t, "?bis=2");
        assertEquals(3, schlicht.size(), "zwei Schützen und eine Mannschaft");
        assertTrue(schlicht.get(0).contains("Anton Ärmel") && schlicht.get(0).contains("mit 281 Ringen") && schlicht.get(0).contains("1. Platz"), schlicht.get(0));
        // SpO 0.14.1: Herren ohne Klasse
        assertTrue(schlicht.get(0).lines().anyMatch(z -> z.trim().equals("Landesmeister")), schlicht.get(0));
        assertFalse(schlicht.get(1).contains("Landesmeister\n"), schlicht.get(1));
        assertFalse(schlicht.get(0).contains("Rekord"), "ohne Rekord keine Zeile dafür");
        String vordruck = seiten(t, "?bis=1&vorlage=VORDRUCK").get(0);
        assertTrue(vordruck.contains("Bei der vom 6. bis 7. März 2027 in Hamm ausgetragenen"), vordruck);
        assertTrue(vordruck.contains("Bogenschießen Halle"), vordruck);
    }

    @Test
    void eineUrkundeJeMitglied() throws Exception {
        List<String> s = seiten(turnier(), "?bis=1&jeMitglied=true");
        assertEquals(4, s.size(), "ein Schütze und drei Mitglieder");
        assertTrue(s.get(3).contains("Carl Conrad") && s.get(3).contains("BSC I"), s.get(3));
    }

    @Test
    void eigeneVorlageMitBildUndUnterzeichnern() throws Exception {
        long id = kopie("SCHLICHT", "Eigene");
        mvc.perform(put("/api/urkunden/" + id).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Unsere","vorlage":{"obenMm":100,"breiteMm":120,"mittig":true,"logo":false,
                         "zeilen":[{"text":"Herzlichen Glückwunsch {Name}","groesse":20,"fett":true,"abstandMm":5}],
                         "unterzeichner":[{"name":"Petra Beispiel","funktion":"Vorsitz"}]}}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Unsere"));
        ByteArrayOutputStream bild = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1240, 1754, BufferedImage.TYPE_INT_RGB), "png", bild);
        mvc.perform(multipart("/api/urkunden/" + id + "/bild/HINTERGRUND").file(new MockMultipartFile("datei", "x.png", "image/png", bild.toByteArray())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bilder", hasItem("HINTERGRUND")));
        String s = seiten(turnier(), "?bis=1&vorlage=" + id).get(0).replaceAll("\\s+", " ");
        assertTrue(s.contains("Herzlichen Glückwunsch Anton Ärmel") && s.contains("Petra Beispiel"), s);
        // Die Kopie nimmt den Hintergrund mit
        long zweite = kopie(String.valueOf(id), "Zweite");
        mvc.perform(get("/api/urkunden")).andExpect(jsonPath("$.vorlagen[?(@.schluessel=='" + zweite + "')].bilder[0]", hasItem("HINTERGRUND")));
        mvc.perform(delete("/api/urkunden/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/turnier/1/pdf/URKUNDEN?vorlage=" + id)).andExpect(status().isBadRequest());
    }

    @Test
    void falscheAngabenMitVerstaendlicherMeldung() throws Exception {
        long id = kopie("VORDRUCK", "Falsch");
        mvc.perform(put("/api/urkunden/" + id).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Falsch","vorlage":{"obenMm":100,"breiteMm":120,"mittig":true,"logo":false,
                         "zeilen":[{"text":"{Nahme}","groesse":20,"fett":true,"abstandMm":5}],"unterzeichner":[]}}
                        """)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("{Nahme} gibt es nicht")));
        mvc.perform(post("/api/urkunden").contentType(MediaType.APPLICATION_JSON).content("{\"quelle\":\"SCHLICHT\",\"name\":\"schlicht\"}"))
                .andExpect(status().isBadRequest());
    }

    /** Zu viel Text wird kleiner gesetzt, statt unten abgeschnitten zu werden. */
    @Test
    void langerTextBleibtAufDemBlatt() throws Exception {
        StringBuilder zeilen = new StringBuilder();
        for (int i = 1; i <= 38; i++) zeilen.append("{\"text\":\"Zeile ").append(i).append("\",\"groesse\":16,\"fett\":false,\"abstandMm\":4},");
        byte[] pdf = mvc.perform(post("/api/urkunden/SCHLICHT/vorschau").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"obenMm\":60,\"breiteMm\":150,\"mittig\":true,\"logo\":false,\"unterzeichner\":[],\"zeilen\":["
                                + zeilen.substring(0, zeilen.length() - 1) + "]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertEquals(1, new PdfReader(pdf).getNumberOfPages());
        assertTrue(new PdfTextExtractor(new PdfReader(pdf)).getTextFromPage(1).contains("Zeile 38"));
    }

    private long kopie(String quelle, String name) throws Exception {
        String a = mvc.perform(post("/api/urkunden").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quelle\":\"" + quelle + "\",\"name\":\"" + name + "\"}")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return Long.parseLong(JsonPath.read(a, "$.schluessel"));
    }

    private List<String> seiten(TestTurnier t, String parameter) throws Exception {
        PdfReader r = new PdfReader(mvc.perform(get(t.basis + "/pdf/URKUNDEN" + parameter)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= r.getNumberOfPages(); i++) out.add(new PdfTextExtractor(r).getTextFromPage(i));
        return out;
    }
}
