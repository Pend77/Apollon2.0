package de.apollon.server.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.apollon.server.ki.Dokument;
import de.apollon.server.ki.KiDienst;
import de.apollon.server.ki.KiFehler;
import de.apollon.server.ki.KiStatus;
import de.apollon.server.ki.Schemapruefung;
import de.apollon.server.ki.Zielschema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Anwendungsfälle der KI (07 Aufgabe I2) mit einem Fake-{@link KiDienst} (07 I1 Tests). Kein Test ruft das Internet.
 * Die KI liest nur, gespeichert wird nichts.
 */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:kianwendung;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/kianwendung"})
@AutoConfigureMockMvc
class KiAnwendungTest {

    /** Antwortet mit dem, was der Test vorgibt, und prüft die Antwort gegen das Schema wie der echte Dienst. */
    static class FakeKi implements KiDienst {
        String antwort = "{}";
        KiFehler fehler;
        Dokument dokument;
        Zielschema ziel;
        int aufrufe;

        @Override
        public JsonNode lies(Dokument d, Zielschema z) {
            aufrufe++;
            dokument = d;
            ziel = z;
            if (fehler != null) throw fehler;
            try {
                JsonNode a = new ObjectMapper().readTree(antwort);
                assertThat(Schemapruefung.pruefe(z.schema(), a)).isEmpty();
                return a;
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public KiStatus status() {
            return new KiStatus(true, true, "fake", null);
        }
    }

    @TestConfiguration
    static class Konfiguration {
        @Bean
        @Primary
        FakeKi fakeKi() {
            return new FakeKi();
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    FakeKi ki;

    TestTurnier t;

    private static final byte[] PDF = "%PDF-1.7 Liste".getBytes(StandardCharsets.US_ASCII);

    @BeforeEach
    void vorbereiten() throws Exception {
        ki.antwort = "{}";
        ki.fehler = null;
        ki.aufrufe = 0;
        t = TestTurnier.mit(mvc, """
                {"name":"Bezirk","typ":"HALLE","datum":"2027-01-16","distanzen":1,"meisterschaft":true,"ebene":"BEZIRK",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                            {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;R;m;01.01.1980
                """);
    }

    /**
     * Limitliste als PDF: Die Zeilen laufen durch die Zuordnung von E2. Eine Limitzahl über dem Höchstwert (Halle,
     * 30 Pfeile, höchstens 300) ist ein Fehler der Zeile. Ohne Namen braucht es keine Zustimmung.
     */
    @Test
    void limitzahlenAusPdf() throws Exception {
        ki.antwort = """
                {"zeilen":[{"klasse":"Recurve Herren","kuerzel":null,"ringe":280,"plaetze":40},
                           {"klasse":"Recurve Damen","kuerzel":null,"ringe":2700,"plaetze":null}]}""";
        mvc.perform(multipart(t.basis + "/ki/limitzahlen").file(new MockMultipartFile("datei", "limits.pdf", null, PDF)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vorschau.zeilen[0].klasse").value(1))
                .andExpect(jsonPath("$.vorschau.zeilen[0].ringe").value(280))
                .andExpect(jsonPath("$.vorschau.zeilen[0].fehler").isEmpty())
                .andExpect(jsonPath("$.vorschau.zeilen[1].klasse").value(2))
                .andExpect(jsonPath("$.vorschau.zeilen[1].fehler").value("Die Limitzahl 2700 ist höher als möglich (höchstens 300)."))
                .andExpect(jsonPath("$.csv").value(containsString("Recurve Herren;;280;40")));
        assertThat(ki.dokument.art()).isEqualTo(Dokument.Art.PDF);
        mvc.perform(get(t.basis + "/limitzahlen")).andExpect(jsonPath("$[0].ringe").isEmpty());

        // Die CSV aus der Antwort nimmt die gewohnte Vorschau an, die KI wird nicht noch einmal gefragt
        mvc.perform(multipart(t.basis + "/limitzahlen/vorschau").file(new MockMultipartFile("datei", "ki.csv", null,
                        "Klasse;Kürzel;Limitzahl;Plätze\nRecurve Herren;;280;40\n".getBytes(StandardCharsets.UTF_8))))
                .andExpect(jsonPath("$.zeilen[0].klasse").value(1));
        assertThat(ki.aufrufe).isEqualTo(1);
    }

    /** Rekordliste mit Namen: ohne Zustimmung geht nichts an die KI. */
    @Test
    void rekordeNurMitZustimmung() throws Exception {
        ki.antwort = """
                {"zeilen":[{"ebene":null,"gebiet":null,"runde":null,"klasse":"Recurve Herren","bogen":null,
                  "altersklasse":null,"geschlecht":null,"mannschaft":"Einzel","ringe":590,"inhaber":"Anna Alt",
                  "verein":"BSC","ort":"Celle","datum":"2025-01-12"}]}""";
        java.util.function.Supplier<org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder> anfrage =
                () -> multipart("/api/ki/rekorde").file(new MockMultipartFile("datei", "rekorde.pdf", null, PDF))
                        .param("regelwerk", "DSB").param("runde", "HALLE").param("distanzen", "2").param("ebene", "LAND")
                        .param("gebiet", "Westfalen");
        mvc.perform(anfrage.get()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("Zustimmung")));
        assertThat(ki.aufrufe).isZero();

        // Die Zustimmung galt einem anderen Anbieter oder nennt keinen: nichts geht hinaus (11 L5 Punkt 5 und 6)
        mvc.perform(anfrage.get().param("zustimmung", "true").param("anbieter", "OPENAI"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("noch einmal bestätigen")));
        mvc.perform(anfrage.get().param("zustimmung", "true"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("noch einmal bestätigen")));
        assertThat(ki.aufrufe).isZero();
        var ohne = anfrage.get();

        mvc.perform(ohne.param("zustimmung", "true").param("anbieter", "ANTHROPIC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vorschau.lesbar").value(1))
                .andExpect(jsonPath("$.vorschau.zeilen[0].eintrag.ringe").value(590))
                .andExpect(jsonPath("$.vorschau.zeilen[0].eintrag.inhaber").value("Anna Alt"))
                .andExpect(jsonPath("$.vorschau.zeilen[0].eintrag.ebene").value("LAND"))
                .andExpect(jsonPath("$.vorschau.zeilen[0].eintrag.datum").value("2025-01-12"));
        mvc.perform(get("/api/rekorde")).andExpect(jsonPath("$", hasSize(0)));
    }

    /**
     * Meldung per E-Mail: Vorschau wie beim Import, wer im Schützenstamm steht, ist markiert. Gespeichert wird erst
     * mit dem Import der CSV aus der Antwort.
     */
    @Test
    void meldungAusEmail() throws Exception {
        ki.antwort = """
                {"zeilen":[{"vorname":"Anton","nachname":"A","verein":"BSC","bogen":"Recurve","geschlecht":"m",
                            "geburtsdatum":"1980-01-01","pass":null,"startgruppe":null},
                           {"vorname":"Berta","nachname":"Bogen","verein":"BSC","bogen":"Recurve","geschlecht":"w",
                            "geburtsdatum":"1990-05-17","pass":null,"startgruppe":null}]}""";
        mvc.perform(multipart(t.basis + "/ki/meldung").param("text", "Hallo, wir melden Anton A und Berta Bogen.")
                        .param("zustimmung", "true").param("anbieter", "ANTHROPIC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vorschau[0].status").value("DUBLETTE"))
                .andExpect(jsonPath("$.vorschau[0].stamm").value(true))
                .andExpect(jsonPath("$.vorschau[1].status").value("OK"))
                .andExpect(jsonPath("$.vorschau[1].klasse").value("Recurve Damen"))
                .andExpect(jsonPath("$.vorschau[1].stamm").value(false));
        assertThat(ki.dokument.art()).isEqualTo(Dokument.Art.TEXT);
        mvc.perform(get(t.basis + "/teilnehmer")).andExpect(jsonPath("$.teilnehmer", hasSize(1)));

        mvc.perform(multipart(t.basis + "/ki/meldung").param("text", "x"))
                .andExpect(status().isBadRequest());
    }

    /** Ausschreibung: Vorbelegung für W1. Eine Klasse, die es in der Runde nicht gibt, fällt mit Hinweis weg. */
    @Test
    void ausschreibung() throws Exception {
        ki.antwort = """
                {"name":"Kreismeisterschaft Halle 2027","datum":"2027-01-16","ort":"Hamm","veranstalter":"BSC Hamm",
                 "regelwerk":"DSB","runde":"HALLE","meisterschaft":true,"ebene":"KREIS","finale":false,
                 "mannschaften":true,"startgeld":12.5,
                 "startgruppen":[{"datum":"2027-01-16","uhrzeit":"09:00"},{"datum":"2027-01-17","uhrzeit":"13:30"}],
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"HERREN","geschlecht":"MAENNLICH"},
                            {"bogenklasse":"ARMBRUST","altersgruppe":"HERREN","geschlecht":"MAENNLICH"}]}""";
        mvc.perform(multipart("/api/ki/ausschreibung").file(new MockMultipartFile("datei", "ausschreibung.pdf", null, PDF))
                        .param("zustimmung", "true").param("anbieter", "ANTHROPIC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regelwerk").value("DSB"))
                .andExpect(jsonPath("$.runde").value("HALLE"))
                .andExpect(jsonPath("$.name").value("Kreismeisterschaft Halle 2027"))
                .andExpect(jsonPath("$.datum").value("2027-01-16"))
                .andExpect(jsonPath("$.ebene").value("KREIS"))
                .andExpect(jsonPath("$.durchgaenge").value(2))
                .andExpect(jsonPath("$.termine[1].datum").value("2027-01-17"))
                .andExpect(jsonPath("$.termine[1].uhrzeit").value("13:30:00"))
                .andExpect(jsonPath("$.klassen", hasSize(1)))
                .andExpect(jsonPath("$.klassen[0].bogenklasse").value("RECURVE"))
                .andExpect(jsonPath("$.startgeld").value(12.5))
                .andExpect(jsonPath("$.hinweise", hasItem(containsString("ARMBRUST"))))
                .andExpect(jsonPath("$.vorlage").isEmpty());
        // Die Anweisung nennt die Schlüssel aller Regelwerke
        assertThat(ki.ziel.anweisung()).contains("Regelwerk IFAA").contains("RECURVE = Recurve");
    }

    /** 11 L2: Mit Finale bekommt nur die Vorauswahl eine Finalgröße, die anderen Klassen kein Finale. */
    @Test
    void ausschreibungMitFinaleNimmtDieVorauswahl() throws Exception {
        ki.antwort = """
                {"name":"Vereinsturnier","datum":"2027-06-12","ort":null,"veranstalter":null,"regelwerk":"DSB","runde":"FREILUFT",
                 "meisterschaft":false,"ebene":null,"finale":true,"mannschaften":false,"startgeld":null,"startgruppen":[],
                 "scheiben":18,
                 "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"HERREN","geschlecht":"WEIBLICH","plaetze":24},
                            {"bogenklasse":"RECURVE","altersgruppe":"SCHUELER_A","geschlecht":"MAENNLICH"}]}""";
        mvc.perform(multipart("/api/ki/ausschreibung").file(new MockMultipartFile("datei", "ausschreibung.pdf", null, PDF))
                        .param("zustimmung", "true").param("anbieter", "ANTHROPIC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finale").value(true))
                .andExpect(jsonPath("$.klassen[0].finalgroesse").value(8))
                .andExpect(jsonPath("$.klassen[1].finalgroesse").value(0))
                // 11 L1 Punkt 9: Scheiben und Plätze, wenn die Ausschreibung sie nennt
                .andExpect(jsonPath("$.plaetze.scheiben").value(18))
                .andExpect(jsonPath("$.plaetze.plaetzeJeKlasse").value(true))
                .andExpect(jsonPath("$.klassen[0].plaetze").value(24))
                .andExpect(jsonPath("$.klassen[1].plaetze").isEmpty());
    }

    /** Ohne Netz kommt ein verständlicher Fehler, es geht von Hand weiter. */
    @Test
    void ohneNetz() throws Exception {
        ki.fehler = new KiFehler(KiFehler.KEIN_NETZ);
        mvc.perform(multipart(t.basis + "/ki/limitzahlen").file(new MockMultipartFile("datei", "limits.pdf", null, PDF)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value(KiFehler.KEIN_NETZ));
        mvc.perform(post("/api/ki/ausschreibung")).andExpect(status().isBadRequest());
    }
}
