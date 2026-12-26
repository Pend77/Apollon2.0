package de.apollon.server.ki;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nachgebaute Schnittstellen von Anthropic, OpenAI und Google auf localhost (11 L5 Tests), damit kein Test das Internet
 * ruft. Antwortet auf Lesen mit {@link #antwort} in der Hülle des jeweiligen Anbieters und prüft den Schlüssel wie der
 * Anbieter (Header je Anbieter).
 */
public final class AnbieterFake implements AutoCloseable {

    public static final String SCHLUESSEL = "sk-test-anbieter";

    private final HttpServer server;
    /** JSON, das die KI „gelesen“ hat */
    public volatile String antwort = "{}";
    /** Die KI lehnt das Dokument ab */
    public volatile boolean ablehnen;
    public volatile String letzteAnfrage;
    public volatile String letzterPfad;
    public final Map<String, String> letzteHeader = new ConcurrentHashMap<>();
    public volatile int anfragen;
    /** „Andere“: lehnt response_format ab wie ein Anbieter ohne strukturierte Ausgabe */
    public volatile boolean strukturAblehnen;
    /** „Andere“: verlangt keinen Schlüssel, wie ein Modell auf diesem Rechner */
    public volatile boolean ohneSchluessel;

    /** Pfad, unter dem „Andere“ antwortet, die Adresse in den Einstellungen ist {@link #adresse()} plus dieser Pfad. */
    public static final String ANDERE = "/andere/v1";

    public String adresseAndere() {
        return adresse() + ANDERE;
    }

    /** Eine echte PDF-Datei mit Text, so kann „Andere“ sie auslesen. Ohne Text wie ein Scan. */
    public static byte[] pdf(String text) {
        var aus = new java.io.ByteArrayOutputStream();
        var doc = new org.openpdf.text.Document();
        var writer = org.openpdf.text.pdf.PdfWriter.getInstance(doc, aus);
        doc.open();
        if (text == null) writer.setPageEmpty(false);
        else doc.add(new org.openpdf.text.Paragraph(text));
        doc.close();
        return aus.toByteArray();
    }

    public AnbieterFake() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::bearbeite);
        server.start();
    }

    public String adresse() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private void bearbeite(HttpExchange x) throws IOException {
        String pfad = x.getRequestURI().getPath();
        String body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> h = new ConcurrentHashMap<>();
        x.getRequestHeaders().forEach((k, v) -> h.put(k.toLowerCase(), String.join(",", v)));
        boolean lesen = x.getRequestMethod().equals("POST");
        if (lesen) {
            anfragen++;
            letzteAnfrage = body;
            letzterPfad = pfad;
            letzteHeader.clear();
            letzteHeader.putAll(h);
        }
        if (pfad.startsWith(ANDERE)) {
            if (!ohneSchluessel && !("Bearer " + SCHLUESSEL).equals(h.get("authorization"))) {
                schreibe(x, 401, "{\"error\":{\"message\":\"Unauthorized\",\"type\":\"invalid_request_error\",\"code\":null}}");
            } else if (lesen && strukturAblehnen && body.contains("response_format")) {
                schreibe(x, 400, "{\"error\":{\"message\":\"response_format json_schema is not supported\",\"type\":\"invalid_request_error\"}}");
            } else if (lesen) {
                String inhalt = ablehnen ? "null" : FakeApi.quote("Hier ist das Ergebnis:\n```json\n" + antwort + "\n```");
                String abgelehnt = ablehnen ? FakeApi.quote("Das mache ich nicht.") : "null";
                schreibe(x, 200, "{\"choices\":[{\"index\":0,\"finish_reason\":\"stop\",\"message\":{\"role\":\"assistant\",\"content\":"
                        + inhalt + ",\"refusal\":" + abgelehnt + "}}]}");
            } else {
                schreibe(x, 200, "{\"object\":\"list\",\"data\":[{\"id\":\"llama-test\"},{\"id\":\"modell-test\"}]}");
            }
        } else if (pfad.startsWith("/v1beta/")) {
            if (!SCHLUESSEL.equals(h.get("x-goog-api-key"))) {
                schreibe(x, 400, "{\"error\":{\"code\":400,\"message\":\"API key not valid. Please pass a valid API key.\",\"status\":\"INVALID_ARGUMENT\"}}");
            } else if (lesen) {
                String grund = ablehnen ? "SAFETY" : "STOP";
                schreibe(x, 200, "{\"candidates\":[{\"finishReason\":\"" + grund + "\",\"content\":{\"role\":\"model\",\"parts\":"
                        + (ablehnen ? "[]" : "[{\"text\":" + FakeApi.quote(antwort) + "}]") + "}}]}");
            } else if (pfad.equals("/v1beta/models")) {
                schreibe(x, 200, "{\"models\":[{\"name\":\"models/gemini-test\",\"supportedGenerationMethods\":[\"generateContent\"]},"
                        + "{\"name\":\"models/text-embedding\",\"supportedGenerationMethods\":[\"embedContent\"]}]}");
            } else {
                schreibe(x, 200, "{\"name\":\"models/gemini-test\"}");
            }
        } else if (!h.containsKey("anthropic-version")) {
            // OpenAI, Anthropic schickt immer anthropic-version
            if (!("Bearer " + SCHLUESSEL).equals(h.get("authorization"))) {
                schreibe(x, 401, "{\"error\":{\"message\":\"Incorrect API key provided.\",\"type\":\"invalid_request_error\",\"param\":null,\"code\":\"invalid_api_key\"}}");
            } else if (lesen) {
                String teil = ablehnen ? "{\"type\":\"refusal\",\"refusal\":\"Nein.\"}"
                        : "{\"type\":\"output_text\",\"text\":" + FakeApi.quote(antwort) + "}";
                schreibe(x, 200, "{\"status\":\"completed\",\"output\":[{\"type\":\"reasoning\",\"summary\":[]},"
                        + "{\"type\":\"message\",\"role\":\"assistant\",\"content\":[" + teil + "]}]}");
            } else if (pfad.equals("/v1/models")) {
                schreibe(x, 200, "{\"object\":\"list\",\"data\":[{\"id\":\"gpt-test\"},{\"id\":\"gpt-test-mini\"}]}");
            } else {
                schreibe(x, 200, "{\"id\":\"gpt-test\"}");
            }
        } else {
            if (!SCHLUESSEL.equals(h.get("x-api-key"))) {
                schreibe(x, 401, "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\",\"message\":\"invalid x-api-key\"}}");
            } else if (lesen) {
                schreibe(x, 200, ablehnen ? "{\"stop_reason\":\"refusal\",\"content\":[]}" : FakeApi.text(antwort));
            } else if (pfad.equals("/v1/models")) {
                schreibe(x, 200, "{\"data\":[{\"id\":\"claude-test\"}]}");
            } else {
                schreibe(x, 200, "{\"id\":\"claude-test\"}");
            }
        }
    }

    private static void schreibe(HttpExchange x, int code, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().add("content-type", "application/json");
        x.sendResponseHeaders(code, b.length);
        try (OutputStream o = x.getResponseBody()) {
            o.write(b);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
