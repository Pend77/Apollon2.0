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
import java.util.Set;

/**
 * Gemini über {@code generateContent} der Gemini API von Google (11 L5). Quellen, gelesen am 26.12.2026:
 * ai.google.dev/api/generate-content (POST /v1beta/models/{modell}:generateContent, {@code inlineData}),
 * ai.google.dev/gemini-api/docs/structured-output ({@code responseMimeType} und {@code responseJsonSchema}),
 * ai.google.dev/gemini-api/docs/document-processing und .../image-understanding (inline bis 20 MB je Anfrage),
 * ai.google.dev/gemini-api/docs/troubleshooting (Fehlercodes) und ai.google.dev/api/models (GET /v1beta/models).
 * <p>
 * Anmeldung mit dem Header {@code x-goog-api-key}, nie in der Adresse, damit der Schlüssel in keinem Log landet.
 * Die Fehler sind uneinheitlich: Ein falscher Schlüssel kommt als 400, 401 oder 403 mit „API key not valid“.
 */
class GeminiAnbieter implements KiAnbieter {

    static final int MAX_TOKENS = 32_000;
    /** Abbruchgründe, die eine Ablehnung bedeuten. */
    private static final Set<String> ABGELEHNT = Set.of("SAFETY", "RECITATION", "BLOCKLIST", "PROHIBITED_CONTENT", "SPII",
            "IMAGE_SAFETY", "LANGUAGE");

    private final ObjectMapper json;

    GeminiAnbieter(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public Anbieter art() {
        return Anbieter.GEMINI;
    }

    /** Google nennt Modelle in Listen „models/…“, in der Adresse steht der Name ohne. */
    static String name(String modell) {
        return modell != null && modell.startsWith("models/") ? modell.substring("models/".length()) : modell;
    }

    private static String pfad(String modell) {
        return URLEncoder.encode(name(modell), StandardCharsets.UTF_8).replace("+", "%20");
    }

    @Override
    public HttpRequest.Builder lesen(Zugang z, Dokument d, Zielschema ziel) {
        return anmelden(HttpRequest.newBuilder(URI.create(z.adresse() + "/v1beta/models/" + pfad(z.modell()) + ":generateContent"))
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(anfrage(d, ziel), StandardCharsets.UTF_8)), z);
    }

    String anfrage(Dokument dokument, Zielschema ziel) {
        ObjectNode a = json.createObjectNode();
        a.putObject("systemInstruction").putArray("parts").addObject().put("text", SYSTEM);
        ArrayNode teile = a.putArray("contents").addObject().put("role", "user").putArray("parts");
        switch (dokument.art()) {
            case PDF, BILD -> teile.addObject().putObject("inlineData")
                    .put("mimeType", dokument.medienart())
                    .put("data", Base64.getEncoder().encodeToString(dokument.daten()));
            case TEXT -> teile.addObject().put("text", "<dokument>\n" + dokument.text() + "\n</dokument>");
        }
        teile.addObject().put("text", ziel.anweisung());
        ObjectNode konfig = a.putObject("generationConfig");
        konfig.put("responseMimeType", "application/json");
        konfig.set("responseJsonSchema", ziel.schema().deepCopy());
        konfig.put("maxOutputTokens", MAX_TOKENS);
        try {
            return json.writeValueAsString(a);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static HttpRequest.Builder anmelden(HttpRequest.Builder b, Zugang z) {
        return b.header("x-goog-api-key", z.schluessel());
    }

    @Override
    public String ergebnis(JsonNode antwort) {
        if (antwort.path("promptFeedback").hasNonNull("blockReason")) {
            throw new KiFehler("Die KI wertet dieses Dokument nicht aus. Bitte von Hand eingeben.");
        }
        JsonNode kandidat = antwort.path("candidates").path(0);
        String grund = kandidat.path("finishReason").asText("");
        if (ABGELEHNT.contains(grund)) throw new KiFehler("Die KI wertet dieses Dokument nicht aus. Bitte von Hand eingeben.");
        if (grund.equals("MAX_TOKENS")) {
            throw new KiFehler("Das Dokument ist zu lang für die KI. Bitte in Teilen einlesen oder von Hand eingeben.");
        }
        StringBuilder text = new StringBuilder();
        for (JsonNode teil : kandidat.path("content").path("parts")) {
            if (teil.path("thought").asBoolean(false)) continue;
            if (teil.hasNonNull("text")) text.append(teil.get("text").asText());
        }
        return text.toString();
    }

    @Override
    public HttpRequest.Builder erreichbar(Zugang z) {
        return HttpRequest.newBuilder(URI.create(z.adresse() + "/v1beta/models")).GET();
    }

    @Override
    public HttpRequest.Builder modellliste(Zugang z) {
        return anmelden(HttpRequest.newBuilder(URI.create(z.adresse() + "/v1beta/models?pageSize=1000")).GET(), z);
    }

    @Override
    public HttpRequest.Builder modell(Zugang z) {
        return anmelden(HttpRequest.newBuilder(URI.create(z.adresse() + "/v1beta/models/" + pfad(z.modell()))).GET(), z);
    }

    /** Nur Modelle, die {@code generateContent} können, ohne „models/“. */
    @Override
    public List<String> modelle(JsonNode liste) {
        List<String> m = new ArrayList<>();
        for (JsonNode e : liste.path("models")) {
            boolean kann = false;
            for (JsonNode x : e.path("supportedGenerationMethods")) kann |= x.asText().equals("generateContent");
            if (kann && e.hasNonNull("name")) m.add(name(e.get("name").asText()));
        }
        return m;
    }

    @Override
    public Fehlerangaben fehler(JsonNode antwort) {
        JsonNode f = antwort.path("error");
        return new Fehlerangaben(f.path("status").asText(null), null, HttpKiDienst.ohneSchluessel(f.path("message").asText(null)));
    }

    @Override
    public KiFehlerart art(int code, Fehlerangaben f, Zugang z) {
        String n = f.klein();
        String status = f.typ() == null ? "" : f.typ();
        if ((code == 400 || code == 401 || code == 403) && (n.contains("api key") || status.equals("UNAUTHENTICATED"))) {
            return KiFehlerart.SCHLUESSEL;
        }
        if (code == 400 && status.equals("FAILED_PRECONDITION")) return KiFehlerart.GUTHABEN;
        if (code == 429) return n.contains("billing") || n.contains("prepay") ? KiFehlerart.GUTHABEN : KiFehlerart.UEBERLASTET;
        return KiFehlerart.ausAntwort(code, null);
    }

    /** Inline höchstens 20 MB je Anfrage, Base64 macht ein Drittel mehr daraus. */
    @Override
    public long hoechstensPdf() {
        return 14L * 1024 * 1024;
    }

    @Override
    public long hoechstensBild() {
        return 14L * 1024 * 1024;
    }
}
