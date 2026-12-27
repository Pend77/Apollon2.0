package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ländervergleich in Station 8 (14 M16). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:laender;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class LaendervergleichControllerTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void besteJeKlasseUndLandesverband() throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Vergleich","typ":"HALLE","datum":"2027-03-06","distanzen":1,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;Adler;Nord;R;m;01.01.1980
                Bert;Becker;Sued;R;m;01.01.1980
                Carl;Conrad;Sued;R;m;01.01.1980
                Dirk;Dahl;Ohne;R;m;01.01.1980
                """);
        var kuerzel = jdbc.queryForList("SELECT kuerzel FROM landesverband ORDER BY kuerzel LIMIT 2", String.class);
        jdbc.update("UPDATE verein SET landesverband = ? WHERE name = 'Nord'", kuerzel.get(0));
        jdbc.update("UPDATE verein SET landesverband = ? WHERE name = 'Sued'", kuerzel.get(1));
        t.ergebnis("Anton", 1, 280, 20, 7);
        t.ergebnis("Bert", 1, 270, 12, 14);
        t.ergebnis("Carl", 1, 250, 9, 9);
        t.ergebnis("Dirk", 1, 285, 20, 7);

        // Vorschlag: Nord hat nur einen, also zählt einer
        mvc.perform(get(t.basis + "/laendervergleich")).andExpect(status().isOk())
                .andExpect(jsonPath("$.klassen[0].gezaehlt").value(1)).andExpect(jsonPath("$.hoechstens").value(2))
                .andExpect(jsonPath("$.klassen[0].zeilen[0].verband").value(kuerzel.get(0)))
                .andExpect(jsonPath("$.klassen[0].zeilen[0].platz").value(1))
                .andExpect(jsonPath("$.ohneVerband[0]").value("Ohne"));
        // Alle wie im alten Apollon: Süd gewinnt mit zwei Schützen
        mvc.perform(get(t.basis + "/laendervergleich?anzahl=0")).andExpect(jsonPath("$.klassen[0].zeilen[0].ringe").value(520));
        // Zwei zählen: Nord ohne Platz am Ende
        mvc.perform(get(t.basis + "/laendervergleich?anzahl=2")).andExpect(jsonPath("$.klassen[0].zeilen[1].platz").doesNotExist());
        PdfReader r = new PdfReader(mvc.perform(get(t.basis + "/pdf/LAENDERVERGLEICH")).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        assertThat(new PdfTextExtractor(r).getTextFromPage(1)).contains("der beste Schütze zählt", "280", "Landesverband fehlt: Ohne");
    }
}
