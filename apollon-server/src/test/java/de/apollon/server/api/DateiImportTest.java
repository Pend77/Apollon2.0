package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Teilnehmer aus Excel und CSV ohne KI (14 M5). */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:dateiimport;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/dateiimport"})
@AutoConfigureMockMvc
class DateiImportTest {

    private static final List<String> KOPF = List.of("Name", "Vorname", "Verein", "Bogen", "Geschlecht", "Geburtsdatum");

    @Autowired
    MockMvc mvc;
    private String basis;

    @BeforeEach
    void turnier() throws Exception {
        String t = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Dateiimport","typ":"HALLE","datum":"2027-01-16","durchgaenge":2,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}],"mannschaftsregel":"SPO"}
                """)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(UTF_8);
        basis = "/api/turnier/" + JsonPath.read(t, "$.id");
    }

    @Test
    void xlsxXlsUndCsvErgebenDasselbe() throws Exception {
        String csv = pruefen("m.csv", "Name;Vorname;Verein;Bogen;Geschlecht;Geburtsdatum\nMüller;Jörg;SV Ost;Recurve;m;04.03.1980\n"
                .getBytes(Charset.forName("windows-1252")));
        assertEquals("Jörg Müller", JsonPath.read(csv, "$.zeilen[0].name"));
        assertEquals("OK", JsonPath.read(csv, "$.zeilen[0].status"));
        assertEquals(csv, pruefen("m.xlsx", mappe(new XSSFWorkbook(), KOPF)));
        assertEquals(csv, pruefen("m.xls", mappe(new HSSFWorkbook(), KOPF)));
    }

    /** Titelzeilen und Leerzeilen über der Tabelle stören nicht, die Zeilennummern bleiben die der Datei. */
    @Test
    void titelzeilenDarueberStoerenNicht() throws Exception {
        String e = pruefen("m.csv", """
                Meldung zum Winterturnier, Halle

                Verein: SV Ost
                Name;Vorname;Verein;Bogen;Geschlecht;Geburtsdatum
                Müller;Jörg;SV Ost;Recurve;m;04.03.1980
                """.getBytes(UTF_8));
        assertEquals(4, (int) JsonPath.read(e, "$.kopfzeile"));
        assertEquals(5, (int) JsonPath.read(e, "$.zeilen[0].zeile"));
        assertEquals("OK", JsonPath.read(e, "$.zeilen[0].status"));
    }

    /** Amerikanisch formatierte Datumszelle: der 4. März bleibt der 4. März. */
    @Test
    void datumszelleImAmerikanischenFormat() throws Exception {
        String e = laden("m.xlsx", mappe(new XSSFWorkbook(), KOPF), "nurPruefen", "false");
        assertEquals("OK", JsonPath.read(e, "$.zeilen[0].status"));
        String liste = mvc.perform(get(basis + "/teilnehmer")).andReturn().getResponse().getContentAsString(UTF_8);
        assertEquals(List.of("1980-03-04"), JsonPath.read(liste, "$.teilnehmer[*].geburtsdatum"));
    }

    /** Als Text ist 3/4/1980 zweideutig, darum fragt Apollon. */
    @Test
    void datumMitSchraegstrichWirdNichtGeraten() throws Exception {
        String e = pruefen("m.csv", "Name;Vorname;Bogen;Geschlecht;Geburtsdatum\nA;B;Recurve;m;3/4/1980\n".getBytes(UTF_8));
        assertTrue(((String) JsonPath.read(e, "$.zeilen[0].meldung")).startsWith("Welcher Tag ist mit „3/4/1980“ gemeint?"));
    }

    @Test
    void zweistelligeJahreNurMitRueckfrage() throws Exception {
        byte[] csv = "Name;Vorname;Bogen;Geschlecht;Geburtsdatum\nA;B;Recurve;m;04.03.80\nC;D;Recurve;m;04.03.01\n".getBytes(UTF_8);
        String e = pruefen("m.csv", csv);
        assertEquals("04.03.80 wird 04.03.1980", JsonPath.read(e, "$.zweistellig"));
        assertEquals("FEHLER", JsonPath.read(e, "$.zeilen[0].status"));
        laden("m.csv", csv, "nurPruefen", "false", "zweistellig", "true");
        String liste = mvc.perform(get(basis + "/teilnehmer")).andReturn().getResponse().getContentAsString(UTF_8);
        assertEquals(List.of("1980-03-04", "2001-03-04"),
                ((List<?>) JsonPath.read(liste, "$.teilnehmer[*].geburtsdatum")).stream().map(Object::toString).sorted().toList());
    }

    /** Unbekannte Spalten fragt Apollon ab, danach gilt die Wahl von Hand. */
    @Test
    void spaltenVonHandZuordnen() throws Exception {
        byte[] datei = mappe(new XSSFWorkbook(), List.of("Schütze", "Rufname", "Verein", "Gerät", "Geschlecht", "Geburtsdatum"));
        String e = pruefen("m.xlsx", datei);
        assertEquals("In welcher Spalte steht der Vorname und in welcher der Nachname?", JsonPath.read(e, "$.fehlt"));
        assertEquals(List.of(), JsonPath.read(e, "$.zeilen"));
        e = laden("m.xlsx", datei, "nachname", "0", "vorname", "1", "verein", "2", "bogen", "3", "geschlecht", "4", "geburtsdatum", "5");
        assertEquals("Jörg Müller", JsonPath.read(e, "$.zeilen[0].name"));
        assertEquals("OK", JsonPath.read(e, "$.zeilen[0].status"));
    }

    /** Die leere Meldeliste für Vereine lässt sich ausgefüllt ohne Zuordnung einlesen. */
    @Test
    void meldelisteAusfuellenUndEinlesen() throws Exception {
        byte[] leer = mvc.perform(get(basis + "/meldeliste.xlsx")).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(leer)); ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            Sheet s = wb.getSheetAt(0);
            assertTrue(s.getDataValidations().size() >= 3);
            Row r = s.createRow(1);
            String[] w = {"Jörg", "Müller", "SV Ost", wb.getSheetAt(1).getRow(0).getCell(0).getStringCellValue(), "m"};
            for (int i = 0; i < w.length; i++) r.createCell(i).setCellValue(w[i]);
            Cell c = r.createCell(5);
            c.setCellValue(LocalDate.of(1980, 3, 4));
            c.setCellStyle(s.getColumnStyle(5));
            wb.write(aus);
            String e = pruefen("Meldeliste.xlsx", aus.toByteArray());
            assertEquals("OK", JsonPath.read(e, "$.zeilen[0].status"), e);
            assertEquals(1, ((List<?>) JsonPath.read(e, "$.zeilen")).size());
        }
    }

    private static byte[] mappe(Workbook wb, List<String> kopf) throws Exception {
        try (wb; ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            Sheet s = wb.createSheet();
            Row k = s.createRow(0);
            for (int i = 0; i < kopf.size(); i++) k.createCell(i).setCellValue(kopf.get(i));
            Row r = s.createRow(1);
            String[] w = {"Müller", "Jörg", "SV Ost", "Recurve", "m"};
            for (int i = 0; i < w.length; i++) r.createCell(i).setCellValue(w[i]);
            CellStyle st = wb.createCellStyle();
            st.setDataFormat(wb.createDataFormat().getFormat("m/d/yy"));
            Cell c = r.createCell(5);
            c.setCellValue(LocalDate.of(1980, 3, 4));
            c.setCellStyle(st);
            wb.write(aus);
            return aus.toByteArray();
        }
    }

    private String pruefen(String name, byte[] daten) throws Exception {
        return laden(name, daten);
    }

    private String laden(String name, byte[] daten, String... parameter) throws Exception {
        var a = multipart(basis + "/teilnehmer/import/datei").file(new MockMultipartFile("datei", name, null, daten));
        for (int i = 0; i < parameter.length; i += 2) a.param(parameter[i], parameter[i + 1]);
        return mvc.perform(a).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(UTF_8);
    }
}
