package de.apollon.server.api;

import de.apollon.server.ki.AnbieterFake;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.io.UncheckedIOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Die vier Anwendungsfälle aus 07 I2 mit jedem Anbieter, durch den echten Server und die echten Einstellungen gegen
 * {@link AnbieterFake} auf localhost (11 L5 Tests). Dazu: Nach einem Wechsel des Anbieters ohne neue Zustimmung geht
 * nichts hinaus.
 */
@SpringBootTest
@AutoConfigureMockMvc
class KiAnbieterAnwendungTest {

    static final AnbieterFake API;

    static {
        try {
            API = new AnbieterFake();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void einstellungen(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> "jdbc:h2:mem:kianbieter;DB_CLOSE_DELAY=-1");
        r.add("apollon.datenverzeichnis", () -> "target/testdaten/kianbieter");
        r.add("apollon.ki.adresse", API::adresse);
        r.add("apollon.ki.openai.adresse", API::adresse);
        r.add("apollon.ki.gemini.adresse", API::adresse);
    }

    @AfterAll
    static void stoppen() {
        API.close();
    }

    @Autowired
    MockMvc mvc;

    TestTurnier t;

    private static final byte[] PDF = AnbieterFake.pdf("Liste aus einer PDF-Datei");

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Bezirk","typ":"HALLE","datum":"2027-01-16","distanzen":1,"meisterschaft":true,"ebene":"BEZIRK",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                            {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;R;m;01.01.1980
                """);
    }

    private void waehle(String anbieter) throws Exception {
        mvc.perform(put("/api/ki/einstellung").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anbieter\":\"" + anbieter + "\",\"schluessel\":\"" + AnbieterFake.SCHLUESSEL
                                + "\",\"modell\":\"modell-test\",\"adresse\":\"" + API.adresseAndere() + "\"}"))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ANTHROPIC", "OPENAI", "GEMINI", "ANDERE"})
    void alleVierAnwendungsfaelle(String anbieter) throws Exception {
        waehle(anbieter);

        API.antwort = """
                {"zeilen":[{"klasse":"Recurve Herren","kuerzel":null,"ringe":280,"plaetze":40}]}""";
        mvc.perform(multipart(t.basis + "/ki/limitzahlen").file(new MockMultipartFile("datei", "limits.pdf", null, PDF)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vorschau.zeilen[0].ringe").value(280));

        API.antwort = """
                {"zeilen":[{"ebene":null,"gebiet":null,"runde":null,"klasse":"Recurve Herren","bogen":null,
                  "altersklasse":null,"geschlecht":null,"mannschaft":"Einzel","ringe":590,"inhaber":"Anna Alt",
                  "verein":"BSC","ort":"Celle","datum":"2025-01-12"}]}""";
        mvc.perform(multipart("/api/ki/rekorde").file(new MockMultipartFile("datei", "rekorde.pdf", null, PDF))
                        .param("regelwerk", "DSB").param("runde", "HALLE").param("distanzen", "2").param("ebene", "LAND")
                        .param("gebiet", "Westfalen").param("zustimmung", "true").param("anbieter", anbieter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vorschau.zeilen[0].eintrag.inhaber").value("Anna Alt"));

        API.antwort = """
                {"zeilen":[{"vorname":"Berta","nachname":"Bogen","verein":"BSC","bogen":"Recurve","geschlecht":"w",
                            "geburtsdatum":"1990-05-17","pass":null,"startgruppe":null}]}""";
        mvc.perform(multipart(t.basis + "/ki/meldung").param("text", "Wir melden Berta Bogen.")
                        .param("zustimmung", "true").param("anbieter", anbieter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vorschau[0].klasse").value("Recurve Damen"));

        API.antwort = """
                {"name":"Kreismeisterschaft Halle 2027","datum":"2027-01-16","ort":"Hamm","veranstalter":"BSC Hamm",
                 "regelwerk":"DSB","runde":"HALLE","meisterschaft":true,"ebene":"KREIS","finale":false,
                 "mannschaften":true,"startgeld":12.5,
                 "startgruppen":[{"datum":"2027-01-16","uhrzeit":"09:00"}],
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"HERREN","geschlecht":"MAENNLICH"}]}""";
        mvc.perform(multipart("/api/ki/ausschreibung").file(new MockMultipartFile("datei", "ausschreibung.pdf", null, PDF))
                        .param("zustimmung", "true").param("anbieter", anbieter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Kreismeisterschaft Halle 2027"))
                .andExpect(jsonPath("$.klassen", hasSize(1)));
    }

    /** Zugestimmt wurde für Anthropic, eingestellt ist inzwischen OpenAI: Es geht nichts hinaus (L5 Punkt 5 und 6). */
    @Test
    void nachDemWechselOhneNeueZustimmungGehtNichtsHinaus() throws Exception {
        waehle("ANTHROPIC");
        waehle("OPENAI");
        int vorher = API.anfragen;
        mvc.perform(multipart(t.basis + "/ki/meldung").param("text", "Wir melden Berta Bogen.")
                        .param("zustimmung", "true").param("anbieter", "ANTHROPIC"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("ChatGPT (OpenAI)")));
        assertThat(API.anfragen).isEqualTo(vorher);
        // Ohne Zustimmung nennt die Frage den eingestellten Anbieter
        mvc.perform(multipart(t.basis + "/ki/meldung").param("text", "Wir melden Berta Bogen."))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("an OpenAI")));
        assertThat(API.anfragen).isEqualTo(vorher);
        waehle("ANTHROPIC");
    }
}
