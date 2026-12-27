package de.apollon.server.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.Charset;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
}
