package de.apollon.server.ki;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

/**
 * {@link KiDienst} über die Anthropic Messages API (07 Aufgabe I1 Punkt 1) mit {@link HttpClient} aus dem JDK, ohne
 * neue Bibliothek. PDF geht als Dokument, Fotos als Bild, Text als Text mit. Die Antwort kommt als strukturierte
 * Ausgabe ({@code output_config.format} mit dem JSON-Schema des {@link Zielschema}).
 * <p>
 * Abweichung von 07 I1: Dort steht Tool Use für die Struktur. Die aktuellen Modelle lehnen ein erzwungenes Werkzeug
 * ({@code tool_choice} „tool“) mit 400 ab, die strukturierte Ausgabe hält das Schema genauso sicher ein.
 * <p>
 * Der Schlüssel steht nur im Header der Anfrage und nie im Log. Proxy: aus den Einstellungen, sonst die des Rechners
 * ({@code java.net.useSystemProxies}, gesetzt in {@code ApollonApplication}).
 */
@Service
public class ClaudeKiDienst implements KiDienst {

    private static final Logger LOG = LoggerFactory.getLogger(ClaudeKiDienst.class);

    static final String API_VERSION = "2026-10-21";
    /** Bei einer Ablehnung aus Sicherheitsgründen rechnet die API mit einem anderen Modell weiter. */
    static final String BETA_AUSWEICHEN = "server-side-fallback-2026-07-01";
    static final int MAX_TOKENS = 32_000;
    /** Wie lange der Status gilt, bevor die KI wieder gefragt wird. */
    private static final Duration STATUS_GILT = Duration.ofSeconds(60);

    static final String SYSTEM = """
            Du liest Dokumente für Apollon, ein Programm zur Auswertung von Bogenturnieren in Deutschland.
            Übertrage nur, was im Dokument steht, und erfinde nichts. Fehlt ein Wert, setze null.
            Schreibe Namen, Vereine und Klassen genau so, wie sie im Dokument stehen.
            Zahlen schreibst du ohne Tausenderpunkt. Ein Datum schreibst du als JJJJ-MM-TT.""";

    private final KiEinstellungen einstellungen;
    private final ObjectMapper json;
    private final String adresse;
    private final Duration zeitlimit;

    private volatile KiStatus status;
    private volatile long statusZeit;
    private volatile KiEinstellungen.Einstellung statusFuer;

    public ClaudeKiDienst(KiEinstellungen einstellungen, ObjectMapper json,
                          @Value("${apollon.ki.adresse:https://api.anthropic.com}") String adresse,
                          @Value("${apollon.ki.zeitlimit:180s}") Duration zeitlimit) {
        this.einstellungen = einstellungen;
        this.json = json;
        this.adresse = adresse.endsWith("/") ? adresse.substring(0, adresse.length() - 1) : adresse;
        this.zeitlimit = zeitlimit;
    }

    // ------------------------------------------------------------------ Lesen

    @Override
    public JsonNode lies(Dokument dokument, Zielschema ziel) {
        KiEinstellungen.Einstellung e = einstellungen.lesen();
        if (!e.eingerichtet()) throw new KiFehler("Für die KI fehlt der Schlüssel. Er wird unter Einstellungen eingetragen. Bitte bis dahin von Hand eingeben.");
        String anfrage = anfrage(e.modell(), dokument, ziel);
        HttpResponse<String> antwort = senden(e, anfrage);
        JsonNode ergebnis = auswerten(antwort.body(), ziel);
        LOG.info("KI hat {} gelesen ({})", dokument, e.modell());
        return ergebnis;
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

    private HttpResponse<String> senden(KiEinstellungen.Einstellung e, String anfrage) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(adresse + "/v1/messages"))
                .timeout(zeitlimit)
                .header("content-type", "application/json")
                .header("x-api-key", e.schluessel())
                .header("anthropic-version", API_VERSION)
                .POST(HttpRequest.BodyPublishers.ofString(anfrage, StandardCharsets.UTF_8));
        if (mitAusweichen(e.modell())) b.header("anthropic-beta", BETA_AUSWEICHEN);
        HttpRequest req = b.build();
        HttpClient client = client(e);
        for (int versuch = 1; ; versuch++) {
            HttpResponse<String> antwort = ausfuehren(client, req);
            int code = antwort.statusCode();
            if (code == 200) return antwort;
            boolean nochmal = code == 429 || code == 500 || code == 502 || code == 503 || code == 529;
            if (nochmal && versuch < 2) {
                LOG.info("KI antwortet mit {}, zweiter Versuch", code);
                warte(antwort);
                continue;
            }
            LOG.warn("KI antwortet mit {}: {}", code, fehlerart(antwort.body()));
            throw new KiFehler(meldung(code, e.modell()));
        }
    }

    private HttpResponse<String> ausfuehren(HttpClient client, HttpRequest req) {
        try {
            return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException ex) {
            throw new KiFehler(KiFehler.KEINE_ANTWORT);
        } catch (IOException ex) {
            LOG.info("KI nicht erreichbar: {}", ex.getClass().getSimpleName());
            throw new KiFehler(KiFehler.KEIN_NETZ);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new KiFehler(KiFehler.KEINE_ANTWORT);
        }
    }

    /** Wartet die von der API genannte Zeit, höchstens 10 Sekunden. */
    private static void warte(HttpResponse<String> antwort) {
        long sekunden = antwort.headers().firstValue("retry-after").map(s -> {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException ex) {
                return 2L;
            }
        }).orElse(2L);
        try {
            Thread.sleep(Math.min(10, Math.max(1, sekunden)) * 1000);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    static String meldung(int code, String modell) {
        return switch (code) {
            case 401, 403 -> "Die KI nimmt den Schlüssel nicht an. Bitte unter Einstellungen prüfen und bis dahin von Hand eingeben.";
            case 404 -> "Das Modell „" + modell + "“ kennt die KI nicht. Bitte unter Einstellungen ein anderes wählen.";
            case 413 -> "Das Dokument ist zu groß für die KI. Bitte nur die nötigen Seiten einlesen oder von Hand eingeben.";
            case 429, 529 -> "Die KI ist gerade überlastet. Bitte später noch einmal versuchen oder von Hand eingeben.";
            case 400 -> "Die KI kann dieses Dokument nicht lesen. Bitte von Hand eingeben.";
            default -> KiFehler.KEINE_ANTWORT;
        };
    }

    /** Nur Typ und Code des Fehlers fürs Log, nie die Anfrage. */
    private String fehlerart(String body) {
        try {
            JsonNode f = json.readTree(body).path("error");
            return f.path("type").asText("?") + " " + f.path("message").asText("");
        } catch (IOException | RuntimeException ex) {
            return "ohne Fehlertext";
        }
    }

    /** Liest die Antwort und prüft sie gegen das Schema. Paketweit sichtbar für den Test. */
    JsonNode auswerten(String body, Zielschema ziel) {
        JsonNode antwort;
        try {
            antwort = json.readTree(body);
        } catch (IOException ex) {
            throw new KiFehler(KiFehler.KEINE_ANTWORT);
        }
        String grund = antwort.path("stop_reason").asText("");
        if (grund.equals("refusal")) {
            throw new KiFehler("Die KI wertet dieses Dokument nicht aus. Bitte von Hand eingeben.");
        }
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
        JsonNode ergebnis;
        try {
            ergebnis = json.readTree(text.toString());
        } catch (IOException ex) {
            ergebnis = null;
        }
        if (ergebnis == null || ergebnis.isMissingNode()) {
            LOG.warn("KI-Antwort ist kein JSON");
            throw new KiFehler("Die Antwort der KI lässt sich nicht lesen. Bitte von Hand eingeben.");
        }
        List<String> fehler = Schemapruefung.pruefe(ziel.schema(), ergebnis);
        if (!fehler.isEmpty()) {
            LOG.warn("KI-Antwort passt nicht zum Schema: {}", fehler.subList(0, Math.min(5, fehler.size())));
            throw new KiFehler("Die Antwort der KI passt nicht zum erwarteten Aufbau. Bitte von Hand eingeben.");
        }
        return ergebnis;
    }

    // ------------------------------------------------------------------ Status

    /** Fragt die KI nach dem eingestellten Modell, höchstens einmal je Minute (07 I1 Punkt 3). */
    @Override
    public KiStatus status() {
        KiEinstellungen.Einstellung e = einstellungen.lesen();
        KiStatus s = status;
        if (s != null && e.equals(statusFuer) && System.currentTimeMillis() - statusZeit < STATUS_GILT.toMillis()) return s;
        s = pruefen(e);
        status = s;
        statusFuer = e;
        statusZeit = System.currentTimeMillis();
        return s;
    }

    private KiStatus pruefen(KiEinstellungen.Einstellung e) {
        if (!e.eingerichtet()) {
            return new KiStatus(false, false, e.modell(), "Für die KI fehlt der Schlüssel. Er wird unter Einstellungen eingetragen.");
        }
        HttpRequest req = HttpRequest.newBuilder(URI.create(adresse + "/v1/models/"
                        + URLEncoder.encode(e.modell(), StandardCharsets.UTF_8)))
                .timeout(Duration.ofSeconds(8))
                .header("x-api-key", e.schluessel())
                .header("anthropic-version", API_VERSION)
                .GET().build();
        try {
            HttpResponse<String> a = client(e).send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (a.statusCode() == 200) return new KiStatus(true, true, e.modell(), null);
            return new KiStatus(true, false, e.modell(), meldung(a.statusCode(), e.modell()));
        } catch (IOException ex) {
            return new KiStatus(true, false, e.modell(), KiFehler.KEIN_NETZ);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new KiStatus(true, false, e.modell(), KiFehler.KEIN_NETZ);
        }
    }

    private static HttpClient client(KiEinstellungen.Einstellung e) {
        HttpClient.Builder b = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL);
        if (e.proxy() != null && !e.proxy().isBlank()) {
            int i = e.proxy().lastIndexOf(':');
            b.proxy(ProxySelector.of(new InetSocketAddress(e.proxy().substring(0, i), Integer.parseInt(e.proxy().substring(i + 1)))));
        } else if (ProxySelector.getDefault() != null) {
            b.proxy(ProxySelector.getDefault());
        }
        return b.build();
    }
}
