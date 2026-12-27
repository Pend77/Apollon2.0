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
 * Nachgebaute Messages API auf localhost, damit kein Test das Internet ruft (07 I1 Tests). Merkt sich die letzte
 * Anfrage und antwortet mit dem, was der Test vorgibt.
 */
final class FakeApi implements AutoCloseable {

    static final String SCHLUESSEL = "sk-ant-test";

    private final HttpServer server;
    volatile int code = 200;
    volatile String antwort = "{}";
    volatile String letzteAnfrage;
    final Map<String, String> letzteHeader = new ConcurrentHashMap<>();
    final Map<String, String> letzterModellHeader = new ConcurrentHashMap<>();
    volatile int anfragen;
    /** Code für /v1/models und /v1/models/{id} bei richtigem Schlüssel */
    volatile int modellCode = 200;
    volatile String modellAntwort = "{\"id\":\"claude-opus-5-5\"}";
    volatile int modellAnfragen;
    /** Verbindung ohne Antwort schließen */
    volatile boolean abbrechen;
    /** so viele Millisekunden warten, bevor die Nachricht beantwortet wird */
    volatile long verzoegerung;

    FakeApi() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/models", this::modell);
        server.createContext("/v1/messages", this::nachricht);
        server.start();
    }

    String adresse() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Antwort der API mit einem Textblock, so wie bei strukturierter Ausgabe. */
    static String text(String json) {
        return "{\"type\":\"message\",\"role\":\"assistant\",\"stop_reason\":\"end_turn\",\"content\":[{\"type\":\"text\",\"text\":"
                + quote(json) + "}]}";
    }

    static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    private void modell(HttpExchange x) throws IOException {
        modellAnfragen++;
        letzterModellHeader.clear();
        x.getRequestHeaders().forEach((k, v) -> letzterModellHeader.put(k.toLowerCase(), String.join(",", v)));
        boolean ok = SCHLUESSEL.equals(x.getRequestHeaders().getFirst("x-api-key"));
        if (!ok) {
            schreibe(x, 401, "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\",\"message\":\"invalid x-api-key\"}}");
        } else {
            schreibe(x, modellCode, modellAntwort);
        }
    }

    private void nachricht(HttpExchange x) throws IOException {
        anfragen++;
        letzteAnfrage = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        letzteHeader.clear();
        x.getRequestHeaders().forEach((k, v) -> letzteHeader.put(k.toLowerCase(), String.join(",", v)));
        if (abbrechen) {
            x.close();
            return;
        }
        if (verzoegerung > 0) {
            try {
                Thread.sleep(verzoegerung);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        schreibe(x, code, antwort);
    }

    private static void schreibe(HttpExchange x, int code, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().add("content-type", "application/json");
        x.getResponseHeaders().add("retry-after", "1");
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
