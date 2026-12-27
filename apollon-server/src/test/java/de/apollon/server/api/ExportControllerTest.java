package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.Charset;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Export mit eigenen Spalten (14 M12). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:export;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/export"})
@AutoConfigureMockMvc
class ExportControllerTest {

    private static final Charset WINDOWS = Charset.forName("windows-1252");

    /** Der Export vor M12, Byte für Byte. Folgeprogramme verlassen sich darauf. */
    private static final String APOLLON_EINZEL = """
            Start_Nr;Name;Verein;Klasse;K_Name;k_Zif;Pass_Nr;VereinsNrV;Land;Geb_datum;Ring1;Ring2;Ring3;Ring4;GesSum;ZehnG;NeunG;Rang
            1A;Müller, Jörg;"BSC ""Weiß"", Köln";1;Recurve Herren;6.20.10;00123;;;07.03.1985;280;270;;;550;24;26;1
            1B;Groß, Bert;BSC;1;Recurve Herren;6.20.10;4711;0815;WF;01.01.1980;270;260;;;530;20;24;2
            1C;Ohne, Carl;BSC;1;Recurve Herren;6.20.10;;0815;WF;;;;;;0;0;0;
            1D;?ahin, Dora;SV;2;Recurve Damen;6.20.11;88;;;31.12.1990;290;;;;290;20;10;
            """.replace("\n", "\r\n");

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    de.apollon.server.export.ExportZeilen zeilen;

    TestTurnier t;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Exporttest","typ":"HALLE","datum":"2027-01-16","distanzen":2,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                            {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum;Passnummer
                Jörg;Müller;"BSC ""Weiß"", Köln";R;m;07.03.1985;00123
                Bert;Groß;BSC;R;m;01.01.1980;4711
                Carl;Ohne;BSC;R;m;;
                Dora;Şahin;SV;R;w;31.12.1990;88
                """);
        jdbc.update("UPDATE verein SET vereinsnummer = '0815', landesverband = 'WF' WHERE name = 'BSC'");
        t.ergebnis("Jörg", 1, 280, 14, 12);
        t.ergebnis("Jörg", 2, 270, 10, 14);
        t.ergebnis("Bert", 1, 270, 10, 14);
        t.ergebnis("Bert", 2, 260, 10, 10);
        t.ergebnis("Dora", 1, 290, 20, 10);
    }

    @Test
    void apollonEinzelBleibtBitgleich() throws Exception {
        var antwort = mvc.perform(get(t.basis + "/ergebnisse.csv")).andExpect(status().isOk()).andReturn().getResponse();
        assertEquals("text/csv;charset=windows-1252", antwort.getContentType());
        assertEquals(APOLLON_EINZEL, new String(antwort.getContentAsByteArray(), WINDOWS));
        assertArrayEquals(APOLLON_EINZEL.getBytes(WINDOWS), antwort.getContentAsByteArray());
    }

    private String vorlage(String name, String zeilen, String datei, String zeichensatz, String spalten) {
        return """
                {"name":"%s","zeilen":"%s","datei":"%s","trennzeichen":";","kopfzeile":true,"zeichensatz":"%s","spalten":[%s]}
                """.formatted(name, zeilen, datei, zeichensatz, spalten);
    }

    private org.springframework.test.web.servlet.ResultActions senden(String pfad, String json) throws Exception {
        return mvc.perform(post(pfad).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private byte[] datei(String schluessel, String art) throws Exception {
        return mvc.perform(get(t.basis + "/export/" + schluessel + "?art=" + art)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }

    @Test
    void mitgelieferteEinzelvorlageIstDieselbeDatei() throws Exception {
        assertArrayEquals(APOLLON_EINZEL.getBytes(WINDOWS), datei("apollon-einzel", "CSV"));
    }

    /** Punkt 5: Kein Feld im Katalog bleibt leer, weil es niemand füllt. */
    @Test
    void jedesFeldDesKatalogsWirdGefuellt() throws Exception {
        long a = t.ids.get("Bert");
        senden(t.basis + "/mannschaften", "{\"name\":\"BSC I\",\"teilnehmer\":[" + a + "," + t.ids.get("Carl") + "]}").andExpect(status().isCreated());
        for (var art : de.apollon.domain.export.ExportVorlage.Zeilenart.values()) {
            var schluessel = new java.util.TreeSet<String>();
            zeilen.zeilen(id(), art, true).forEach(z -> schluessel.addAll(z.keySet()));
            for (var f : de.apollon.domain.export.Feldkatalog.felder(art)) {
                // Mehr Durchgänge oder Schützen, als dieses Turnier hat
                if (f.schluessel().matches("ringe_[3-6]|m[34]_.*")) continue;
                org.junit.jupiter.api.Assertions.assertTrue(schluessel.contains(f.schluessel()), art + " " + f.schluessel());
            }
        }
    }

    private long id() {
        return Long.parseLong(t.basis.substring(t.basis.lastIndexOf('/') + 1));
    }

    @Test
    void mannschaftMitMitgliedernInDenAltenSpalten() throws Exception {
        t.ergebnis("Dora", 2, 290, 20, 10);
        t.ergebnis("Carl", 1, 250, 10, 10);
        t.ergebnis("Carl", 2, 250, 10, 10);
        senden(t.basis + "/mannschaften", "{\"name\":\"BSC I\",\"teilnehmer\":[" + t.ids.get("Bert") + "," + t.ids.get("Carl") + "]}")
                .andExpect(status().isCreated());
        String[] l = new String(datei("apollon-mannschaft", "CSV"), WINDOWS).split("\r\n");
        assertEquals(2, l.length);
        assertEquals("BSC I;1;Recurve Herren;6.20.10;0815;WF;1030;40;44;"
                + "Groß, Bert;4711;530;1;6.20.10;Ohne, Carl;;500;1;6.20.10;;;;;;;;;;;1", l[1]);
    }

    /** Eigene Vorlage: Vorschau, Speichern, Name vergeben, Ersetzen, Excel und Löschen. */
    @Test
    void eigeneVorlageVonDerVorschauBisZurDatei() throws Exception {
        jdbc.update("UPDATE schuetze SET nachname = '=1+1' WHERE vorname = 'Bert'");
        String spalten = """
                {"ueberschrift":"Nachname","feld":"nachname"},{"ueberschrift":"m/w","feld":"geschlecht"},
                {"ueberschrift":"geb.","feld":"geburtsdatum","format":"yyyy-MM-dd"},{"ueberschrift":"Pass","feld":"passnummer"},
                {"ueberschrift":"Ringe","feld":"ringe_gesamt"},{"ueberschrift":"Quelle","festwert":"Apollon"}""";
        String v = vorlage("Verband", "EINZEL", "CSV", "windows-1252", spalten);
        senden(t.basis + "/export/vorschau", v).andExpect(status().isOk())
                .andExpect(jsonPath("$.gesamt").value(4))
                .andExpect(jsonPath("$.zeilen[0]", contains("Müller", "m", "1985-03-07", "00123", "550", "Apollon")))
                .andExpect(jsonPath("$.zeilen[3][1]").value("w"))
                .andExpect(jsonPath("$.hinweise[0]", containsString("Eine Zeile enthält")));

        String antwort = senden("/api/export", v).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String schluessel = JsonPath.read(antwort, "$.schluessel");
        senden("/api/export", v).andExpect(status().isConflict()).andExpect(jsonPath("$.ersetzen").value(true));
        senden("/api/export?ersetzen=true", v.replace("windows-1252", "UTF-8")).andExpect(status().isOk())
                .andExpect(jsonPath("$.schluessel").value(schluessel));

        String csv = new String(mvc.perform(get(t.basis + "/export/" + schluessel)).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("Verband")))
                .andReturn().getResponse().getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        assertEquals("'=1+1;m;1980-01-01;4711;530;Apollon", csv.split("\r\n")[2]);
        assertEquals("Şahin", csv.split("\r\n")[4].split(";")[0]);

        try (var wb = org.apache.poi.ss.usermodel.WorkbookFactory.create(new java.io.ByteArrayInputStream(datei(schluessel, "EXCEL")))) {
            var bert = wb.getSheetAt(0).getRow(2);
            assertEquals(org.apache.poi.ss.usermodel.CellType.STRING, bert.getCell(0).getCellType());
            assertEquals("=1+1", bert.getCell(0).getStringCellValue());
            assertEquals(530, bert.getCell(4).getNumericCellValue());
            assertEquals("00123", wb.getSheetAt(0).getRow(1).getCell(3).getStringCellValue());
            assertEquals(java.time.LocalDate.of(1980, 1, 1), bert.getCell(2).getLocalDateTimeCellValue().toLocalDate());
            assertEquals("yyyy-mm-dd", bert.getCell(2).getCellStyle().getDataFormatString());
        }

        mvc.perform(delete("/api/export/" + schluessel)).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/export/" + schluessel)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Diese Export-Vorlage gibt es nicht mehr."));
        mvc.perform(delete("/api/export/apollon-einzel")).andExpect(status().isBadRequest());
        senden("/api/export", vorlage("Apollon Ergebnisse Einzel", "EINZEL", "CSV", "UTF-8", spalten)).andExpect(status().isBadRequest());
        senden("/api/export", vorlage("Falsch", "EINZEL", "CSV", "UTF-8", "{\"ueberschrift\":\"x\",\"feld\":\"m1_name\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("unbekanntes Feld")));
    }

    /** Abgemeldete fehlen in der Ergebnisliste. Fragt die Datei nach der Abmeldung, stehen sie am Ende ihrer Klasse. */
    @Test
    void abgemeldeteNurWennDieSpalteDanachFragt() throws Exception {
        mvc.perform(put(t.basis + "/teilnehmer/" + t.ids.get("Carl")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"abmeldungEinzel\":true}")).andExpect(status().isOk());
        String ohne = "{\"ueberschrift\":\"V\",\"feld\":\"vorname\"}";
        senden(t.basis + "/export/vorschau", vorlage("x", "EINZEL", "EXCEL", "UTF-8", ohne)).andExpect(jsonPath("$.gesamt").value(3));
        senden(t.basis + "/export/vorschau", vorlage("x", "EINZEL", "EXCEL", "UTF-8", ohne + ",{\"ueberschrift\":\"A\",\"feld\":\"abmeldung_einzel\"}"))
                .andExpect(jsonPath("$.zeilen[*][0]", contains("Jörg", "Bert", "Carl", "Dora")))
                .andExpect(jsonPath("$.zeilen[*][1]", contains("", "", "X", "")));
    }

    @Test
    void beispieldateiSchlaegtFelderVor() throws Exception {
        var datei = new org.springframework.mock.web.MockMultipartFile("datei", "muster.csv", "text/csv",
                "Meldung 2027\r\nNachname,Vorname,Date of Birth,Schuhgröße\r\nA,B,1.1.1980,42\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/export/beispiel?zeilen=EINZEL").file(datei)).andExpect(status().isOk())
                .andExpect(jsonPath("$.datei").value("CSV"))
                .andExpect(jsonPath("$.spalten[*].feld", contains("nachname", "vorname", "geburtsdatum", null)))
                .andExpect(jsonPath("$.spalten[2].format").value("dd.MM.yyyy"))
                .andExpect(jsonPath("$.ohneFeld", contains("Schuhgröße")));
    }

    /** Die Dateien enthalten Geburtsdaten und Passnummern, ein Tablet bekommt sie nicht. */
    @Test
    void nurAmLaptop() throws Exception {
        for (String pfad : new String[]{"/api/export", t.basis + "/export/apollon-einzel"}) {
            mvc.perform(get(pfad).with(r -> {
                r.setRemoteAddr("192.168.178.44");
                return r;
            })).andExpect(status().isForbidden());
        }
    }
}
