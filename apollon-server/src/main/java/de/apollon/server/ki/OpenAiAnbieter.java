package de.apollon.server.ki;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * ChatGPT über die Responses API von OpenAI (11 L5). Quellen, gelesen am 26.12.2026:
 * developers.openai.com/api/reference/responses (POST /v1/responses), developers.openai.com/api/docs/guides/structured-outputs
 * ({@code text.format} mit {@code json_schema} und {@code strict}), developers.openai.com/api/docs/guides/pdf-files
 * ({@code input_file} mit {@code file_data} als Data-URL, bis 50 MB je Datei und Anfrage),
 * developers.openai.com/api/docs/guides/images-vision ({@code input_image} mit Data-URL),
 * developers.openai.com/api/docs/guides/error-codes und developers.openai.com/api/reference/models (GET /v1/models).
 * <p>
 * Anmeldung mit {@code Authorization: Bearer}. Die Antwort steht in {@code output[]} als {@code message} mit
 * {@code output_text}, eine Ablehnung als {@code refusal}. {@code status: incomplete} mit
 * {@code max_output_tokens} heißt, die Antwort wurde abgeschnitten.
 */
class OpenAiAnbieter implements KiAnbieter {

    static final int MAX_TOKENS = 32_000;

    private final ObjectMapper json;

    OpenAiAnbieter(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public Anbieter art() {
        return Anbieter.OPENAI;
    }

    @Override
    public HttpRequest.Builder lesen(Zugang z, Dokument d, Zielschema ziel) {
        return anmelden(HttpRequest.newBuilder(URI.create(z.adresse() + "/v1/responses"))
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(anfrage(z.modell(), d, ziel), StandardCharsets.UTF_8)), z);
    }

    String anfrage(String modell, Dokument dokument, Zielschema ziel) {
        ObjectNode a = json.createObjectNode();
        a.put("model", modell);
        a.put("instructions", SYSTEM);
        a.put("max_output_tokens", MAX_TOKENS);
        a.put("store", false);
        ObjectNode format = a.putObject("text").putObject("format");
        format.put("type", "json_schema");
        format.put("name", "apollon");
        format.put("strict", true);
        format.set("schema", Schemaform.streng(ziel.schema()));
        ArrayNode inhalt = a.putArray("input").addObject().put("role", "user").putArray("content");
        String daten = dokument.daten() == null ? null
                : "data:" + dokument.medienart() + ";base64," + Base64.getEncoder().encodeToString(dokument.daten());
        switch (dokument.art()) {
            case PDF -> inhalt.addObject().put("type", "input_file")
                    .put("filename", dokument.name() == null || dokument.name().isBlank() ? "dokument.pdf" : dokument.name())
                    .put("file_data", daten);
            case BILD -> inhalt.addObject().put("type", "input_image").put("image_url", daten);
            case TEXT -> inhalt.addObject().put("type", "input_text").put("text", "<dokument>\n" + dokument.text() + "\n</dokument>");
        }
        inhalt.addObject().put("type", "input_text").put("text", ziel.anweisung());
        try {
            return json.writeValueAsString(a);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static HttpRequest.Builder anmelden(HttpRequest.Builder b, Zugang z) {
        return b.header("authorization", "Bearer " + z.schluessel());
    }

    @Override
    public String ergebnis(JsonNode antwort) {
        StringBuilder text = new StringBuilder();
        for (JsonNode item : antwort.path("output")) {
            if (!"message".equals(item.path("type").asText())) continue;
            for (JsonNode teil : item.path("content")) {
                String typ = teil.path("type").asText();
                if (typ.equals("refusal")) throw new KiFehler("Die KI wertet dieses Dokument nicht aus. Bitte von Hand eingeben.");
                if (typ.equals("output_text")) text.append(teil.path("text").asText());
            }
        }
        if ("incomplete".equals(antwort.path("status").asText())) {
            String grund = antwort.path("incomplete_details").path("reason").asText("");
            if (grund.equals("content_filter")) throw new KiFehler("Die KI wertet dieses Dokument nicht aus. Bitte von Hand eingeben.");
            throw new KiFehler("Das Dokument ist zu lang für die KI. Bitte in Teilen einlesen oder von Hand eingeben.");
        }
        return text.toString();
    }

    @Override
    public HttpRequest.Builder erreichbar(Zugang z) {
        return HttpRequest.newBuilder(URI.create(z.adresse() + "/v1/models")).GET();
    }

    @Override
    public HttpRequest.Builder modellliste(Zugang z) {
        return anmelden(HttpRequest.newBuilder(URI.create(z.adresse() + "/v1/models")).GET(), z);
    }

    @Override
    public HttpRequest.Builder modell(Zugang z) {
        return anmelden(HttpRequest.newBuilder(URI.create(z.adresse() + "/v1/models/"
                + URLEncoder.encode(z.modell(), StandardCharsets.UTF_8).replace("+", "%20"))).GET(), z);
    }

    @Override
    public List<String> modelle(JsonNode liste) {
        List<String> m = new ArrayList<>();
        for (JsonNode e : liste.path("data")) if (e.hasNonNull("id")) m.add(e.get("id").asText());
        return m;
    }

    @Override
    public Fehlerangaben fehler(JsonNode antwort) {
        JsonNode f = antwort.path("error");
        return new Fehlerangaben(f.path("type").asText(null), f.path("code").asText(null),
                HttpKiDienst.ohneSchluessel(f.path("message").asText(null)));
    }

    /**
     * 429 heißt bei OpenAI entweder Ratenlimit oder Geld: {@code insufficient_quota} und
     * {@code credit_balance_exhausted} fehlendes Guthaben, {@code *_spend_limit_exceeded} eine Ausgabengrenze.
     * 403 mit {@code unsupported_country_region_territory} ist das Land.
     */
    @Override
    public KiFehlerart art(int code, Fehlerangaben f, Zugang z) {
        String c = f.fehlercode() == null ? "" : f.fehlercode();
        String t = f.typ() == null ? "" : f.typ();
        if (code == 429) {
            if (c.equals("insufficient_quota") || c.equals("credit_balance_exhausted") || t.equals("insufficient_quota")) {
                return KiFehlerart.GUTHABEN;
            }
            if (c.endsWith("_spend_limit_exceeded")) return KiFehlerart.AUSGABENGRENZE;
            return KiFehlerart.UEBERLASTET;
        }
        if (c.equals("model_not_found")) return KiFehlerart.MODELL;
        return KiFehlerart.ausAntwort(code, null);
    }

    /** 50 MB je Anfrage, Base64 macht ein Drittel mehr daraus. */
    @Override
    public long hoechstensPdf() {
        return 32L * 1024 * 1024;
    }

    @Override
    public long hoechstensBild() {
        return 20L * 1024 * 1024;
    }
}
