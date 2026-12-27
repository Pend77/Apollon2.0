package de.apollon.server.ki;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Je Anbieter gegen {@link AnbieterFake} auf localhost (11 L5 Tests): Anfrage mit PDF, Bild und Text, gute Antwort,
 * abgelehnte Antwort, falscher Schlüssel, Modellliste und Verbindungstest. Kein Test ruft das Internet.
 */
class KiAnbieterTest {

    private final ObjectMapper json = new ObjectMapper();
    private AnbieterFake api;
    private HttpKiDienstTest.Einstellungen einstellungen;

    private static final byte[] PDF = AnbieterFake.pdf("Limitzahlen 2027: Recurve Herren 560 Ringe");
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};

    @BeforeEach
    void starten() throws Exception {
        api = new AnbieterFake();
    }

    @AfterEach
    void stoppen() {
        api.close();
    }

    private HttpKiDienst ki(Anbieter a, String schluessel, String modell) {
        einstellungen = new HttpKiDienstTest.Einstellungen(new Zugang(a, schluessel, modell, null, null, null));
        return new HttpKiDienst(einstellungen, json, a == Anbieter.ANDERE ? api.adresseAndere() : api.adresse(), Duration.ofSeconds(5));
    }

    private Zielschema ziel() {
        return new Zielschema("Lies die Limitzahlen.", KiTabelle.schema(json, HttpKiDienst.TEST_FELDER));
    }

    private static final String GUT = "{\"zeilen\":[{\"klasse\":\"Recurve Herren\",\"ringe\":560,\"bogen\":\"Recurve\"}]}";

    @ParameterizedTest
    @EnumSource(value = Anbieter.class, names = {"ANTHROPIC", "OPENAI", "GEMINI", "ANDERE"})
    void guteAntwortAbgelehntUndFalscherSchluessel(Anbieter a) {
        HttpKiDienst ki = ki(a, AnbieterFake.SCHLUESSEL, "modell-test");
        api.antwort = GUT;
        assertThat(ki.lies(Dokument.aus(PDF, "limits.pdf"), ziel()).path("zeilen").get(0).path("ringe").asInt()).isEqualTo(560);
        assertThat(api.letzteAnfrage).doesNotContain(AnbieterFake.SCHLUESSEL);

        api.ablehnen = true;
        assertThatThrownBy(() -> ki.lies(Dokument.text("x", null), ziel())).isInstanceOf(KiFehler.class).hasMessageContaining("nicht aus");
        api.ablehnen = false;

        // Eine Antwort, die nicht zum Schema passt, fängt Schemapruefung bei jedem Anbieter
        api.antwort = "{\"zeilen\":[{\"klasse\":1}]}";
        assertThatThrownBy(() -> ki.lies(Dokument.text("x", null), ziel())).hasMessageContaining("passt nicht");

        HttpKiDienst falsch = ki(a, "sk-falsch-1234", "modell-test");
        assertThatThrownBy(() -> falsch.lies(Dokument.text("x", null), ziel())).hasMessageContaining("Schlüssel nicht an");
        assertThat(falsch.status().erreichbar()).isFalse();
        assertThat(falsch.status().anbieter()).isEqualTo(a);
    }

    @ParameterizedTest
    @EnumSource(value = Anbieter.class, names = {"ANTHROPIC", "OPENAI", "GEMINI", "ANDERE"})
    void verbindungstestUndModelle(Anbieter a) {
        HttpKiDienst ki = ki(a, AnbieterFake.SCHLUESSEL, "modell-test");
        api.antwort = GUT;
        Verbindungstest t = ki.verbindungTesten();
        assertThat(t.schritte()).allMatch(s -> s.ergebnis() == Verbindungstest.Ergebnis.JA);
        assertThat(t.bereit()).isTrue();
        assertThat(ki.modelle(null)).isNotEmpty().allMatch(m -> !m.startsWith("models/"));
        assertThat(ki(a, "sk-falsch-1234", "modell-test").modelle(null)).isEmpty();
    }

    /** OpenAI: Responses API mit input_file als Data-URL, input_image, input_text und strengem Schema. */
    @Test
    void openAiAnfrage() throws Exception {
        HttpKiDienst ki = ki(Anbieter.OPENAI, AnbieterFake.SCHLUESSEL, "gpt-test");
        api.antwort = GUT;
        ki.lies(Dokument.aus(PDF, "limits.pdf"), ziel());
        assertThat(api.letzterPfad).isEqualTo("/v1/responses");
        assertThat(api.letzteHeader.get("authorization")).isEqualTo("Bearer " + AnbieterFake.SCHLUESSEL);
        JsonNode a = json.readTree(api.letzteAnfrage);
        assertThat(a.path("model").asString()).isEqualTo("gpt-test");
        assertThat(a.path("store").asBoolean(true)).isFalse();
        JsonNode format = a.path("text").path("format");
        assertThat(format.path("type").asString()).isEqualTo("json_schema");
        assertThat(format.path("strict").asBoolean()).isTrue();
        JsonNode datei = a.path("input").get(0).path("content").get(0);
        assertThat(datei.path("type").asString()).isEqualTo("input_file");
        assertThat(datei.path("filename").asString()).isEqualTo("limits.pdf");
        assertThat(datei.path("file_data").asString()).isEqualTo("data:application/pdf;base64," + Base64.getEncoder().encodeToString(PDF));

        ki.lies(Dokument.aus(JPG, "foto.jpg"), ziel());
        JsonNode bild = json.readTree(api.letzteAnfrage).path("input").get(0).path("content").get(0);
        assertThat(bild.path("type").asString()).isEqualTo("input_image");
        assertThat(bild.path("image_url").asString()).startsWith("data:image/jpeg;base64,");

        ki.lies(Dokument.text("Recurve Herren 560", "mail"), ziel());
        JsonNode text = json.readTree(api.letzteAnfrage).path("input").get(0).path("content").get(0);
        assertThat(text.path("type").asString()).isEqualTo("input_text");
        assertThat(text.path("text").asString()).contains("Recurve Herren 560");
    }

    /** Gemini: generateContent mit inlineData, Schlüssel im Header (nie in der Adresse) und responseJsonSchema. */
    @Test
    void geminiAnfrage() throws Exception {
        HttpKiDienst ki = ki(Anbieter.GEMINI, AnbieterFake.SCHLUESSEL, "gemini-test");
        api.antwort = GUT;
        ki.lies(Dokument.aus(PDF, "limits.pdf"), ziel());
        assertThat(api.letzterPfad).isEqualTo("/v1beta/models/gemini-test:generateContent");
        assertThat(api.letzteHeader.get("x-goog-api-key")).isEqualTo(AnbieterFake.SCHLUESSEL);
        JsonNode a = json.readTree(api.letzteAnfrage);
        assertThat(a.path("generationConfig").path("responseMimeType").asString()).isEqualTo("application/json");
        assertThat(a.path("generationConfig").path("responseJsonSchema")).isEqualTo(ziel().schema());
        JsonNode teil = a.path("contents").get(0).path("parts").get(0).path("inlineData");
        assertThat(teil.path("mimeType").asString()).isEqualTo("application/pdf");
        assertThat(Base64.getDecoder().decode(teil.path("data").asString())).isEqualTo(PDF);
        assertThat(a.path("systemInstruction").path("parts").get(0).path("text").asString()).contains("Apollon");

        ki.lies(Dokument.aus(JPG, "foto.jpg"), ziel());
        assertThat(json.readTree(api.letzteAnfrage).path("contents").get(0).path("parts").get(0).path("inlineData")
                .path("mimeType").asString()).isEqualTo("image/jpeg");
        ki.lies(Dokument.text("Recurve Herren 560", "mail"), ziel());
        assertThat(json.readTree(api.letzteAnfrage).path("contents").get(0).path("parts").get(0).path("text").asString())
                .contains("Recurve Herren 560");
    }

    /**
     * „Andere“ (L5 Punkt 7 und 8): PDF geht als ausgelesener Text, ein Scan gar nicht. Lehnt der Anbieter
     * response_format ab, fragt Apollon mit dem Schema im Text. Ein Codeblock um das JSON stört nicht.
     */
    @Test
    void andere() throws Exception {
        HttpKiDienst ki = ki(Anbieter.ANDERE, AnbieterFake.SCHLUESSEL, "modell-test");
        api.antwort = GUT;
        assertThat(ki.lies(Dokument.aus(PDF, "limits.pdf"), ziel()).path("zeilen").size()).isEqualTo(1);
        assertThat(api.letzterPfad).isEqualTo(AnbieterFake.ANDERE + "/chat/completions");
        JsonNode a = json.readTree(api.letzteAnfrage);
        assertThat(a.path("messages").get(1).path("content").asString()).contains("Recurve Herren 560").doesNotContain("%PDF");
        assertThat(a.path("response_format").path("type").asString()).isEqualTo("json_schema");
        assertThat(a.path("response_format").path("json_schema").path("strict").asBoolean()).isTrue();

        int vorher = api.anfragen;
        assertThatThrownBy(() -> ki.lies(Dokument.aus(AnbieterFake.pdf(null), "scan.pdf"), ziel()))
                .hasMessage(AndereAnbieter.SCAN);
        assertThat(api.anfragen).isEqualTo(vorher);

        api.strukturAblehnen = true;
        assertThat(ki.lies(Dokument.text("Recurve Herren 560", null), ziel()).path("zeilen").size()).isEqualTo(1);
        JsonNode zweite = json.readTree(api.letzteAnfrage);
        assertThat(zweite.has("response_format")).isFalse();
        assertThat(zweite.path("messages").get(1).path("content").asString()).contains("JSON-Schema").contains("\"zeilen\"");
        assertThat(api.anfragen).isEqualTo(vorher + 2);
        assertThat(ki.verbindungTesten().bereit()).isTrue();
        api.strukturAblehnen = false;

        // Fotos als image_url
        ki.lies(Dokument.aus(JPG, "foto.jpg"), ziel());
        assertThat(json.readTree(api.letzteAnfrage).path("messages").get(1).path("content").get(0).path("image_url").path("url").asString())
                .startsWith("data:image/jpeg;base64,");

        // Ein Modell, das der Anbieter nicht anbietet
        assertThat(ki(Anbieter.ANDERE, AnbieterFake.SCHLUESSEL, "gibt-es-nicht").verbindungTesten().schritte())
                .anyMatch(s -> s.ergebnis() == Verbindungstest.Ergebnis.NEIN && s.text().contains("gibt-es-nicht"));
    }

    /** Auf diesem Rechner ohne Schlüssel. Läuft das Programm nicht, geht es nicht um Internet (L5 Punkt 7). */
    @Test
    void andereAufDiesemRechner() {
        api.ohneSchluessel = true;
        api.antwort = GUT;
        HttpKiDienst ki = ki(Anbieter.ANDERE, null, "modell-test");
        assertThat(ki.lies(Dokument.text("Recurve Herren 560", null), ziel()).path("zeilen").size()).isEqualTo(1);
        assertThat(api.letzteHeader).doesNotContainKey("authorization");
        assertThat(ki.status().lokal()).isTrue();
        assertThat(ki.ziel()).contains("bleibt auf diesem Rechner");

        einstellungen = new HttpKiDienstTest.Einstellungen(new Zugang(Anbieter.ANDERE, null, "m", null, null, null));
        HttpKiDienst aus = new HttpKiDienst(einstellungen, json, "http://127.0.0.1:1/v1", Duration.ofSeconds(2));
        assertThatThrownBy(() -> aus.lies(Dokument.text("x", null), ziel())).hasMessageContaining("Ollama").hasMessageNotContaining("Internet");
        assertThat(aus.status().hinweis()).contains("Ollama");
    }

    /** Grenzen je Anbieter (L5 Punkt 10): Ein Foto mit 6 MB ist für Anthropic zu groß, für OpenAI nicht. */
    @Test
    void grenzenJeAnbieter() {
        byte[] foto = new byte[6 * 1024 * 1024];
        foto[0] = (byte) 0xFF;
        foto[1] = (byte) 0xD8;
        Dokument d = Dokument.aus(foto, "foto.jpg");
        api.antwort = GUT;
        assertThatThrownBy(() -> ki(Anbieter.ANTHROPIC, AnbieterFake.SCHLUESSEL, "m").lies(d, ziel())).hasMessageContaining("5 MB");
        assertThat(ki(Anbieter.OPENAI, AnbieterFake.SCHLUESSEL, "m").lies(d, ziel()).path("zeilen").size()).isEqualTo(1);
    }

    /** Fehler, die nur bei einem Anbieter so heißen. */
    @Test
    void fehlerJeAnbieter() {
        Zugang z = new Zugang(Anbieter.OPENAI, "k", "m", "x", null, null);
        OpenAiAnbieter o = new OpenAiAnbieter(json);
        assertThat(o.art(429, new KiAnbieter.Fehlerangaben("insufficient_quota", "insufficient_quota", null), z)).isEqualTo(KiFehlerart.GUTHABEN);
        assertThat(o.art(429, new KiAnbieter.Fehlerangaben("x", "monthly_spend_limit_exceeded", null), z)).isEqualTo(KiFehlerart.AUSGABENGRENZE);
        assertThat(o.art(429, new KiAnbieter.Fehlerangaben("requests", "rate_limit_exceeded", null), z)).isEqualTo(KiFehlerart.UEBERLASTET);
        assertThat(o.art(404, new KiAnbieter.Fehlerangaben(null, "model_not_found", null), z)).isEqualTo(KiFehlerart.MODELL);
        GeminiAnbieter g = new GeminiAnbieter(json);
        assertThat(g.art(400, new KiAnbieter.Fehlerangaben("INVALID_ARGUMENT", null, "API key not valid."), z)).isEqualTo(KiFehlerart.SCHLUESSEL);
        assertThat(g.art(403, new KiAnbieter.Fehlerangaben("PERMISSION_DENIED", null, "Method doesn't allow unregistered callers"), z))
                .isEqualTo(KiFehlerart.BERECHTIGUNG);
        assertThat(g.art(400, new KiAnbieter.Fehlerangaben("FAILED_PRECONDITION", null, "enable billing"), z)).isEqualTo(KiFehlerart.GUTHABEN);
        assertThat(g.art(429, new KiAnbieter.Fehlerangaben("RESOURCE_EXHAUSTED", null, "Resource has been exhausted"), z)).isEqualTo(KiFehlerart.UEBERLASTET);
        assertThat(g.art(404, new KiAnbieter.Fehlerangaben("NOT_FOUND", null, "models/x is not found"), z)).isEqualTo(KiFehlerart.MODELL);
        assertThat(HttpKiDienst.ohneSchluessel("key AIzaSyAbcdefghijk123 ungültig")).doesNotContain("AIzaSyAbcdefghijk123");
    }

    /** Strenge Form für OpenAI: alle Felder Pflicht, was vorher frei war, darf null sein. */
    @Test
    void strengesSchema() throws Exception {
        JsonNode s = json.readTree("""
                {"type":"object","properties":{"a":{"type":"string"},"b":{"type":"integer"},
                 "c":{"type":"string","enum":["x","y"]},"d":{"type":"array","items":{"type":"object","properties":{"e":{"type":"string"}}}}},
                 "required":["a"]}""");
        JsonNode st = Schemaform.streng(s);
        assertThat(st.path("additionalProperties").asBoolean(true)).isFalse();
        assertThat(st.path("required")).hasSize(4);
        assertThat(st.path("properties").path("a").path("type").asString()).isEqualTo("string");
        assertThat(st.path("properties").path("b").path("type").toString()).isEqualTo("[\"integer\",\"null\"]");
        assertThat(st.path("properties").path("c").path("enum").toString()).isEqualTo("[\"x\",\"y\",null]");
        assertThat(st.path("properties").path("d").path("items").path("required").toString()).isEqualTo("[\"e\"]");
        assertThat(s.path("required")).hasSize(1);
    }
}
