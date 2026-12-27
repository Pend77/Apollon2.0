package de.apollon.server.ki;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Anbindung der KI über die Messages API (07 Aufgabe I1). Gegen {@link FakeApi} auf localhost, nie gegen das Internet. */
class HttpKiDienstTest {

    private final ObjectMapper json = new ObjectMapper();
    private FakeApi api;
    private Einstellungen einstellungen;
    private HttpKiDienst ki;

    /** Einstellungen ohne Datenbank, die Adresse setzt der Dienst. */
    static final class Einstellungen implements java.util.function.Supplier<Zugang> {
        Zugang wert;

        Einstellungen(Zugang wert) {
            this.wert = wert;
        }

        @Override
        public Zugang get() {
            return wert;
        }
    }

    static Zugang zugang(String schluessel, String modell, String proxy) {
        return zugang(schluessel, modell, proxy, null);
    }

    static Zugang zugang(String schluessel, String modell, String proxy, String workspace) {
        return new Zugang(Anbieter.ANTHROPIC, schluessel, modell, null, proxy, workspace);
    }

    private Zielschema ziel() throws Exception {
        return new Zielschema("Lies die Limitzahlen.", json.readTree("""
                {"type":"object","additionalProperties":false,"required":["zeilen"],
                 "properties":{"zeilen":{"type":"array","items":{"type":"object","additionalProperties":false,
                   "required":["klasse","ringe"],
                   "properties":{"klasse":{"type":"string"},"ringe":{"type":["integer","null"]}}}}}}"""));
    }

    @BeforeEach
    void starten() throws Exception {
        api = new FakeApi();
        einstellungen = new Einstellungen(HttpKiDienstTest.zugang(FakeApi.SCHLUESSEL, "claude-opus-5-5", null));
        ki = new HttpKiDienst(einstellungen, json, api.adresse(), Duration.ofSeconds(5));
    }

    @AfterEach
    void stoppen() {
        api.close();
    }

    /** PDF geht als Dokument mit, das Schema als strukturierte Ausgabe. Der Schlüssel steht nur im Header. */
    @Test
    void pdfUndSchemaGehenMit() throws Exception {
        api.antwort = FakeApi.text("{\"zeilen\":[{\"klasse\":\"Recurve Herren\",\"ringe\":560}]}");
        byte[] pdf = "%PDF-1.7 Limitliste".getBytes(StandardCharsets.US_ASCII);

        JsonNode e = ki.lies(Dokument.aus(pdf, "limits.pdf"), ziel());

        assertThat(e.path("zeilen").get(0).path("ringe").asInt()).isEqualTo(560);
        JsonNode a = json.readTree(api.letzteAnfrage);
        assertThat(a.path("model").asString()).isEqualTo("claude-opus-5-5");
        assertThat(a.path("output_config").path("format").path("type").asString()).isEqualTo("json_schema");
        assertThat(a.path("output_config").path("format").path("schema")).isEqualTo(ziel().schema());
        assertThat(a.path("fallbacks").asString()).isEqualTo("default");
        assertThat(a.has("tool_choice")).isFalse();
        JsonNode dok = a.path("messages").get(0).path("content").get(0);
        assertThat(dok.path("type").asString()).isEqualTo("document");
        assertThat(dok.path("source").path("media_type").asString()).isEqualTo("application/pdf");
        assertThat(Base64.getDecoder().decode(dok.path("source").path("data").asString())).isEqualTo(pdf);
        assertThat(api.letzteHeader.get("x-api-key")).isEqualTo(FakeApi.SCHLUESSEL);
        assertThat(api.letzteHeader.get("anthropic-version")).isEqualTo(AnthropicAnbieter.API_VERSION);
        assertThat(api.letzteHeader.get("anthropic-beta")).isEqualTo(AnthropicAnbieter.BETA_AUSWEICHEN);
        assertThat(api.letzteAnfrage).doesNotContain(FakeApi.SCHLUESSEL);
    }

    /** Fotos gehen als Bild mit, Text als Textblock. Haiku hat kein Ausweichen. */
    @Test
    void fotoUndText() throws Exception {
        api.antwort = FakeApi.text("{\"zeilen\":[]}");
        einstellungen.wert = HttpKiDienstTest.zugang(FakeApi.SCHLUESSEL, "claude-haiku-5-5", null);
        byte[] jpg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};
        ki.lies(Dokument.aus(jpg, "foto.jpg"), ziel());
        JsonNode bild = json.readTree(api.letzteAnfrage).path("messages").get(0).path("content").get(0);
        assertThat(bild.path("type").asString()).isEqualTo("image");
        assertThat(bild.path("source").path("media_type").asString()).isEqualTo("image/jpeg");
        assertThat(json.readTree(api.letzteAnfrage).has("fallbacks")).isFalse();
        assertThat(api.letzteHeader).doesNotContainKey("anthropic-beta");

        ki.lies(Dokument.text("Hallo Turnierleitung, wir melden Anna Bogen.", "mail"), ziel());
        JsonNode text = json.readTree(api.letzteAnfrage).path("messages").get(0).path("content").get(0);
        assertThat(text.path("type").asString()).isEqualTo("text");
        assertThat(text.path("text").asString()).contains("Anna Bogen");
    }

    /** Eine Antwort, die nicht zum Schema passt, wird abgewiesen (Punkt 5). */
    @Test
    void antwortWirdGegenDasSchemaGeprueft() throws Exception {
        api.antwort = FakeApi.text("{\"zeilen\":[{\"klasse\":\"Recurve Herren\",\"ringe\":\"viele\"}]}");
        assertThatThrownBy(() -> ki.lies(Dokument.text("x", null), ziel()))
                .isInstanceOf(KiFehler.class).hasMessageContaining("passt nicht").hasMessageContaining("von Hand");
        api.antwort = FakeApi.text("kein json");
        assertThatThrownBy(() -> ki.lies(Dokument.text("x", null), ziel())).isInstanceOf(KiFehler.class);
    }

    @Test
    void ablehnungUndAbgeschnitten() throws Exception {
        api.antwort = "{\"stop_reason\":\"refusal\",\"content\":[]}";
        assertThatThrownBy(() -> ki.lies(Dokument.text("x", null), ziel())).hasMessageContaining("nicht aus");
        api.antwort = "{\"stop_reason\":\"max_tokens\",\"content\":[{\"type\":\"text\",\"text\":\"{\\\"zei\"}]}";
        assertThatThrownBy(() -> ki.lies(Dokument.text("x", null), ziel())).hasMessageContaining("zu lang");
    }

    /** Nach dem Ausweichen auf ein anderes Modell zählt nur dessen Text. */
    @Test
    void nachDemAusweichenZaehltDerNeueText() throws Exception {
        api.antwort = "{\"stop_reason\":\"end_turn\",\"content\":[{\"type\":\"text\",\"text\":\"{\\\"zei\"},"
                + "{\"type\":\"fallback\"},{\"type\":\"text\",\"text\":\"{\\\"zeilen\\\":[]}\"}]}";
        assertThat(ki.lies(Dokument.text("x", null), ziel()).path("zeilen").isArray()).isTrue();
    }

    /** Falscher Schlüssel, Überlastung mit einem zweiten Versuch, kein Netz und kein Schlüssel. */
    @Test
    void verstaendlicheFehler() throws Exception {
        api.code = 401;
        assertThatThrownBy(() -> ki.lies(Dokument.text("x", null), ziel())).hasMessageContaining("Schlüssel nicht an");
        api.code = 529;
        api.anfragen = 0;
        assertThatThrownBy(() -> ki.lies(Dokument.text("x", null), ziel())).hasMessageContaining("überlastet");
        assertThat(api.anfragen).isEqualTo(2);

        HttpKiDienst ohneNetz = new HttpKiDienst(einstellungen, json, "http://127.0.0.1:1", Duration.ofSeconds(2));
        assertThatThrownBy(() -> ohneNetz.lies(Dokument.text("x", null), ziel())).hasMessage(KiFehler.KEIN_NETZ);
        assertThat(ohneNetz.status().erreichbar()).isFalse();
        assertThat(ohneNetz.status().hinweis()).isEqualTo(KiFehler.KEIN_NETZ);

        einstellungen.wert = HttpKiDienstTest.zugang(null, "claude-opus-5-5", null);
        assertThatThrownBy(() -> ki.lies(Dokument.text("x", null), ziel())).hasMessageContaining("Schlüssel");
    }

    /** Der Status fragt das Modell ab und merkt sich das Ergebnis, bis sich die Einstellung ändert. */
    @Test
    void status() {
        assertThat(ki.status().erreichbar()).isTrue();
        einstellungen.wert = HttpKiDienstTest.zugang("sk-falsch", "claude-opus-5-5", null);
        KiStatus s = ki.status();
        assertThat(s.eingerichtet()).isTrue();
        assertThat(s.erreichbar()).isFalse();
        assertThat(s.hinweis()).contains("Schlüssel");
        einstellungen.wert = HttpKiDienstTest.zugang(null, "claude-opus-5-5", null);
        assertThat(ki.status().eingerichtet()).isFalse();
    }

    /** Die Art kommt aus dem Inhalt, Excel wird zu Text. Zu große Fotos weist Apollon vorher ab. */
    @Test
    void dokumentart() {
        assertThat(Dokument.aus("%PDF-1.4".getBytes(StandardCharsets.US_ASCII), "x.dat").art()).isEqualTo(Dokument.Art.PDF);
        assertThat(Dokument.aus(new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0}, null).medienart()).isEqualTo("image/png");
        assertThat(Dokument.aus("Klasse;Limit\nRecurve;560".getBytes(StandardCharsets.UTF_8), "x.csv").text()).contains("560");
        // Die Grenze hängt vom Anbieter ab (11 L5 Punkt 10): bei Anthropic 5 MB je Foto, geprüft vor dem Senden
        byte[] gross = new byte[5 * 1024 * 1024 + 1];
        gross[0] = (byte) 0xFF;
        gross[1] = (byte) 0xD8;
        Dokument foto = Dokument.aus(gross, "x.jpg");
        api.anfragen = 0;
        assertThatThrownBy(() -> ki.lies(foto, ziel())).hasMessageContaining("5 MB");
        assertThat(api.anfragen).isZero();
        byte[] riesig = new byte[Dokument.HOECHSTENS + 1];
        riesig[0] = (byte) 0xFF;
        riesig[1] = (byte) 0xD8;
        assertThatThrownBy(() -> Dokument.aus(riesig, "x.jpg")).hasMessageContaining("50 MB");
        assertThat(HttpKiDienstTest.zugang("geheim", "m", null).toString()).doesNotContain("geheim");
    }
}
