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
 * Claude über die Anthropic Messages API (07 Aufgabe I1 Punkt 1). PDF geht als Dokument, Fotos als Bild, Text als Text
 * mit. Die Struktur kommt über die strukturierte Ausgabe ({@code output_config.format}).
 * <p>
 * Abweichung von 07 I1: Dort steht Tool Use für die Struktur. Die aktuellen Modelle lehnen ein erzwungenes Werkzeug
 * ({@code tool_choice} „tool“) mit 400 ab, die strukturierte Ausgabe hält das Schema genauso sicher ein.
 * <p>
 * Fehler nach platform.claude.com/docs/en/api/errors (gelesen am 26.12.2026): 400 auch bei einem selbst gesetzten
 * Ausgabenlimit, 402 Abrechnung, 403 keine Berechtigung, 404 Modell unbekannt, 413 zu groß, 429 Ratenlimit oder mit
 * {@code enforced_spend_limit_reached} die monatliche Ausgabengrenze, 529 überlastet.
 */
class AnthropicAnbieter implements KiAnbieter {

    static final String API_VERSION = "2026-10-21";
    /** Bei einer Ablehnung aus Sicherheitsgründen rechnet die API mit einem anderen Modell weiter. */
    static final String BETA_AUSWEICHEN = "server-side-fallback-2026-07-01";
    static final int MAX_TOKENS = 32_000;

    private final ObjectMapper json;

    AnthropicAnbieter(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public Anbieter art() {
        return Anbieter.ANTHROPIC;
    }

    @Override
    public HttpRequest.Builder lesen(Zugang z, Dokument d, Zielschema ziel) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(z.adresse() + "/v1/messages"))
                .header("content-type", "application/json")
                .header("anthropic-version", API_VERSION)
                .POST(HttpRequest.BodyPublishers.ofString(anfrage(z.modell(), d, ziel), StandardCharsets.UTF_8));
        if (mitAusweichen(z.modell())) b.header("anthropic-beta", BETA_AUSWEICHEN);
        return anmelden(b, z);
    }

    /** Baut den Körper der Anfrage. Paketweit sichtbar für den Test. */
    String anfrage(String modell, Dokument dokument, Zielschema ziel) {
        ObjectNode a = json.createObjectNode();
        a.put("model", modell);
        a.put("max_tokens", MAX_TOKENS);
        a.put("system", SYSTEM);
        ObjectNode output = a.putObject("output_config");
        output.put("effort", "medium");
        ObjectNode format = output.putObject("format");
        format.put("type", "json_schema");
        format.set("schema", ziel.schema());
        if (mitAusweichen(modell)) a.put("fallbacks", "default");
        ArrayNode inhalt = a.putArray("messages").addObject().put("role", "user").putArray("content");
        switch (dokument.art()) {
            case PDF -> inhalt.addObject().put("type", "document").set("source", quelle(dokument));
            case BILD -> inhalt.addObject().put("type", "image").set("source", quelle(dokument));
            case TEXT -> inhalt.addObject().put("type", "text").put("text", "<dokument>\n" + dokument.text() + "\n</dokument>");
        }
        inhalt.addObject().put("type", "text").put("text", ziel.anweisung());
        try {
            return json.writeValueAsString(a);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private ObjectNode quelle(Dokument d) {
        ObjectNode q = json.createObjectNode();
        q.put("type", "base64");
        q.put("media_type", d.medienart());
        q.put("data", Base64.getEncoder().encodeToString(d.daten()));
        return q;
    }

    /** Ausweichen bei Ablehnung gibt es nur bei den neuen großen Modellen. */
    static boolean mitAusweichen(String modell) {
        return modell.startsWith("claude-opus-5") || modell.startsWith("claude-sonnet-5-5") || modell.startsWith("claude-fable-5");
    }

    /**
     * Schlüssel und, wenn eingetragen, Workspace. Schlüssel für die ganze Organisation brauchen den Header
     * {@code anthropic-workspace-id} bei jeder Anfrage (platform.claude.com/docs/en/manage-claude/api-keys, Select a
     * workspace, gelesen am 26.12.2026, 11 L4 Mangel 9).
     */
    private static HttpRequest.Builder anmelden(HttpRequest.Builder b, Zugang z) {
        b.header("x-api-key", z.schluessel());
        if (z.mitWorkspace()) b.header("anthropic-workspace-id", z.workspace().trim());
        return b;
    }

    @Override
    public String ergebnis(JsonNode antwort) {
        String grund = antwort.path("stop_reason").asText("");
        if (grund.equals("refusal")) throw new KiFehler("Die KI wertet dieses Dokument nicht aus. Bitte von Hand eingeben.");
        if (grund.equals("max_tokens")) {
            throw new KiFehler("Das Dokument ist zu lang für die KI. Bitte in Teilen einlesen oder von Hand eingeben.");
        }
        // Nach einem Ausweichen auf ein anderes Modell zählt nur, was danach kommt
        StringBuilder text = new StringBuilder();
        for (JsonNode block : antwort.path("content")) {
            String typ = block.path("type").asText();
            if (typ.equals("fallback")) text.setLength(0);
            if (typ.equals("text")) text.append(block.path("text").asText());
        }
        return text.toString();
    }

    @Override
    public HttpRequest.Builder erreichbar(Zugang z) {
        return HttpRequest.newBuilder(URI.create(z.adresse() + "/v1/models")).header("anthropic-version", API_VERSION).GET();
    }

    @Override
    public HttpRequest.Builder modellliste(Zugang z) {
        return anmelden(HttpRequest.newBuilder(URI.create(z.adresse() + "/v1/models?limit=100"))
                .header("anthropic-version", API_VERSION).GET(), z);
    }

    @Override
    public HttpRequest.Builder modell(Zugang z) {
        return anmelden(HttpRequest.newBuilder(URI.create(z.adresse() + "/v1/models/" + URLEncoder.encode(z.modell(), StandardCharsets.UTF_8)))
                .header("anthropic-version", API_VERSION).GET(), z);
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
        return new Fehlerangaben(f.path("type").asText(null), f.path("details").path("error_code").asText(null),
                HttpKiDienst.ohneSchluessel(f.path("message").asText(null)));
    }

    /**
     * Erkennt zusätzlich den fehlenden Workspace (11 L4 Mangel 9): ohne eingetragenen Workspace und mit 400, 401 oder 403,
     * deren Meldung den Workspace nennt. Die Doku nennt den genauen Text nicht (gelesen am 26.12.2026), deshalb nur das
     * Stichwort. Ein Ausgabenlimit eines Workspace („spend“) bleibt ABGELEHNT.
     */
    @Override
    public KiFehlerart art(int code, Fehlerangaben f, Zugang z) {
        String n = f.klein();
        if (!z.mitWorkspace() && (code == 400 || code == 401 || code == 403) && n.contains("workspace") && !n.contains("spend")) {
            return KiFehlerart.WORKSPACE;
        }
        return KiFehlerart.ausAntwort(code, f.fehlercode());
    }

    /** Die API nimmt höchstens 32 MB je Anfrage, Base64 macht ein Drittel mehr daraus. */
    @Override
    public long hoechstensPdf() {
        return 20L * 1024 * 1024;
    }

    /** Grenze der API für ein einzelnes Bild. */
    @Override
    public long hoechstensBild() {
        return 5L * 1024 * 1024;
    }

    /**
     * Lehnt die KI den Schlüssel mit 400, 401 oder 403 ab und ist kein Workspace eingetragen, kann es ein Schlüssel für die
     * ganze Organisation sein. Den genauen Fehlertext dafür nennt die Doku nicht, deshalb nur als Hinweis.
     */
    @Override
    public String hinweisZumSchluessel(int code, Fehlerangaben f, Zugang z) {
        if (z.mitWorkspace() || (code != 400 && code != 401 && code != 403)) return "";
        if (art(code, f, z) == KiFehlerart.WORKSPACE) return "";
        return " Gilt der Schlüssel für die ganze Organisation, braucht Apollon die Workspace-ID. Sie wird unter Einstellungen eingetragen.";
    }
}
