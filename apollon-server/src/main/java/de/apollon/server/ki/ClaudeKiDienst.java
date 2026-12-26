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
    /** Java und unter Windows zusätzlich Windows-ROOT (11 L4 Punkt 4). Paketweit änderbar für den Test. */
    javax.net.ssl.SSLContext ssl = KiZertifikate.kontext();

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

    private HttpRequest nachricht(KiEinstellungen.Einstellung e, String anfrage) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(adresse + "/v1/messages"))
                .timeout(zeitlimit)
                .header("content-type", "application/json")
                .header("anthropic-version", API_VERSION)
                .POST(HttpRequest.BodyPublishers.ofString(anfrage, StandardCharsets.UTF_8));
        if (mitAusweichen(e.modell())) b.header("anthropic-beta", BETA_AUSWEICHEN);
        return anmelden(b, e).build();
    }

    /**
     * Schlüssel und, wenn eingetragen, Workspace. Schlüssel für die ganze Organisation brauchen den Header
     * {@code anthropic-workspace-id} bei jeder Anfrage (platform.claude.com/docs/en/manage-claude/api-keys, Select a
     * workspace, gelesen am 26.12.2026, 11 L4 Mangel 9).
     */
    private static HttpRequest.Builder anmelden(HttpRequest.Builder b, KiEinstellungen.Einstellung e) {
        b.header("x-api-key", e.schluessel());
        if (e.mitWorkspace()) b.header("anthropic-workspace-id", e.workspace().trim());
        return b;
    }

    private HttpResponse<String> senden(KiEinstellungen.Einstellung e, String anfrage) {
        HttpRequest req = nachricht(e, anfrage);
        HttpClient client = client(e);
        for (int versuch = 1; ; versuch++) {
            HttpResponse<String> antwort = ausfuehren(client, req, e);
            int code = antwort.statusCode();
            if (code == 200) return antwort;
            Antwortfehler f = Antwortfehler.aus(json, code, antwort.body(), e.mitWorkspace());
            boolean nochmal = f.art() == KiFehlerart.UEBERLASTET;
            if (nochmal && versuch < 2) {
                LOG.info("KI antwortet mit {}, zweiter Versuch", code);
                warte(antwort);
                continue;
            }
            f.protokolliere("Lesen");
            throw new KiFehler(f.art(), text(f.art(), e.modell()) + KiFehler.VON_HAND);
        }
    }

    private HttpResponse<String> ausfuehren(HttpClient client, HttpRequest req, KiEinstellungen.Einstellung e) {
        try {
            return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException ex) {
            KiFehlerart art = KiFehlerart.ausAusnahme(ex, mitProxy(e));
            LOG.warn("KI-Fehler {} beim Verbindungsaufbau ({}): {}", art, wegZurKi(e), ursachen(ex));
            throw new KiFehler(art);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new KiFehler(KiFehler.KEINE_ANTWORT);
        }
    }

    /** Satz zur Fehlerart, beim Modell mit seinem Namen. */
    static String text(KiFehlerart art, String modell) {
        if (art == KiFehlerart.MODELL) {
            return "Das Modell „" + modell + "“ kennt die KI nicht. Bitte unter Einstellungen ein anderes wählen.";
        }
        return art.meldung();
    }

    /**
     * Fehlerantwort der API (11 Aufgabe L4 Punkt 3): Code, Typ, {@code error.details.error_code} und Meldung des
     * Anbieters fürs Log und den Verbindungstest. Die Meldung wird von allem befreit, was wie ein Schlüssel aussieht.
     */
    record Antwortfehler(int code, String typ, String fehlercode, String nachricht, boolean mitWorkspace) {

        static Antwortfehler aus(ObjectMapper json, int code, String body, boolean mitWorkspace) {
            try {
                JsonNode f = json.readTree(body == null ? "" : body).path("error");
                String fc = f.path("details").path("error_code").asText(null);
                return new Antwortfehler(code, f.path("type").asText(null), fc, ohneSchluessel(f.path("message").asText(null)), mitWorkspace);
            } catch (IOException | RuntimeException ex) {
                return new Antwortfehler(code, null, null, null, mitWorkspace);
            }
        }

        KiFehlerart art() {
            return KiFehlerart.ausAntwort(code, fehlercode, nachricht, mitWorkspace);
        }

        /** Für die Oberfläche: „HTTP 402 billing_error: …“. */
        String technisch() {
            StringBuilder s = new StringBuilder("HTTP ").append(code);
            if (typ != null) s.append(' ').append(typ);
            if (fehlercode != null) s.append(" (").append(fehlercode).append(')');
            if (nachricht != null && !nachricht.isBlank()) s.append(": ").append(nachricht);
            return s.toString();
        }

        void protokolliere(String wobei) {
            LOG.warn("KI-Fehler {} beim {}: {}", art(), wobei, technisch());
        }
    }

    /** Schlüssel von Anthropic beginnen mit „sk-“. Sicherheitshalber nie in Log oder Oberfläche. */
    static String ohneSchluessel(String text) {
        return text == null ? null : text.replaceAll("sk-[A-Za-z0-9_\\-]{4,}", "sk-…");
    }

    /** Klasse und Meldung jeder Ursache in der Kette, fürs Log. Enthält Rechnernamen, nie Schlüssel. */
    static String ursachen(Throwable ex) {
        StringBuilder s = new StringBuilder();
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (!s.isEmpty()) s.append(" <- ");
            s.append(t.getClass().getSimpleName());
            if (t.getMessage() != null) s.append(' ').append(ohneSchluessel(t.getMessage()));
        }
        return s.toString();
    }

    private static boolean mitProxy(KiEinstellungen.Einstellung e) {
        return e.proxy() != null && !e.proxy().isBlank();
    }

    /** Wie die Anfrage zur KI geht, für Log und Verbindungstest. */
    private String wegZurKi(KiEinstellungen.Einstellung e) {
        if (mitProxy(e)) return adresse + " über den Proxy " + e.proxy();
        try {
            List<java.net.Proxy> p = ProxySelector.getDefault() == null ? List.of()
                    : ProxySelector.getDefault().select(URI.create(adresse));
            if (!p.isEmpty() && p.get(0).type() != java.net.Proxy.Type.DIRECT) {
                return adresse + " über den Proxy des Rechners " + p.get(0).address();
            }
        } catch (RuntimeException ex) {
            // ohne Angabe zum Proxy weiter
        }
        return adresse + " direkt";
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

    /** Mit {@code neu} gilt der gemerkte Status nicht, z. B. nach „Speichern und prüfen“ (11 L4, Mangel 6). */
    @Override
    public KiStatus status(boolean neu) {
        if (neu) status = null;
        return status();
    }

    private KiStatus pruefen(KiEinstellungen.Einstellung e) {
        if (!e.eingerichtet()) {
            return new KiStatus(false, false, e.modell(), "Für die KI fehlt der Schlüssel. Er wird unter Einstellungen eingetragen.");
        }
        Abfrage a = frage(e, modellAbfrage(e, true), "Status");
        if (a.antwort() == null) return new KiStatus(true, false, e.modell(), a.art().meldung() + KiFehler.VON_HAND);
        if (a.antwort().statusCode() == 200) return new KiStatus(true, true, e.modell(), null);
        Antwortfehler f = Antwortfehler.aus(json, a.antwort().statusCode(), a.antwort().body(), e.mitWorkspace());
        f.protokolliere("Status");
        return new KiStatus(true, false, e.modell(), text(f.art(), e.modell()) + KiFehler.VON_HAND);
    }

    // ------------------------------------------------------------------ Verbindungstest

    static final String FRAGE_ADRESSE = "Ist die Adresse der KI erreichbar?";
    static final String FRAGE_SCHLUESSEL = "Nimmt die KI den Schlüssel an?";
    static final String FRAGE_MODELL = "Kennt die KI das eingestellte Modell?";
    static final String FRAGE_TEST = "Beantwortet die KI eine kleine Testfrage?";

    /** Kleine Testfrage mit demselben Aufbau wie die Limitliste, auch mit einer Auswahl, die null sein darf. */
    static final String TEST_TEXT = "Limitzahlen 2027: Recurve Herren 560 Ringe, Compound Damen 600 Ringe.";
    static final List<KiTabelle.Feld> TEST_FELDER = List.of(
            KiTabelle.Feld.text("klasse", "Klasse", "Name der Klasse"),
            KiTabelle.Feld.zahl("ringe", "Ringe", "Limitzahl in Ringen"),
            new KiTabelle.Feld("bogen", "Bogen", "Bogenart", false, List.of("Recurve", "Compound", "Blankbogen")));

    /**
     * Vier Schritte mit eigenem Ergebnis (11 Aufgabe L4 Punkt 5). Fragt immer neu und setzt danach den gemerkten
     * Status zurück. Der vierte Schritt schickt dieselbe Anfrage wie eine echte Auswertung, nur mit einem kurzen Text.
     */
    @Override
    public Verbindungstest verbindungTesten() {
        KiEinstellungen.Einstellung e = einstellungen.lesen();
        List<Verbindungstest.Schritt> s = new java.util.ArrayList<>();
        try {
            // 1. Adresse erreichbar: ohne Schlüssel, jede Antwort der API heißt, dass Netz, Proxy und Zertifikat gehen
            Abfrage a = frage(e, HttpRequest.newBuilder(URI.create(adresse + "/v1/models"))
                    .timeout(Duration.ofSeconds(15)).header("anthropic-version", API_VERSION).GET().build(), "Test Adresse");
            if (a.antwort() == null) return ende(s, FRAGE_ADRESSE, a.art().meldung() + " (" + a.technisch() + ", " + wegZurKi(e) + ")");
            if (a.antwort().statusCode() == 407) return ende(s, FRAGE_ADRESSE, KiFehlerart.PROXY.meldung() + " (HTTP 407)");
            s.add(ja(FRAGE_ADRESSE, "Ja, " + wegZurKi(e) + "."));

            // 2. Schlüssel gültig
            if (!e.eingerichtet()) return ende(s, FRAGE_SCHLUESSEL, "Es ist noch kein Schlüssel gespeichert.");
            a = frage(e, anmelden(HttpRequest.newBuilder(URI.create(adresse + "/v1/models?limit=1"))
                    .timeout(Duration.ofSeconds(15)).header("anthropic-version", API_VERSION).GET(), e).build(), "Test Schlüssel");
            if (!ok(a)) return ende(s, FRAGE_SCHLUESSEL, fehlertext(a, e) + workspaceHinweis(a, e));
            s.add(ja(FRAGE_SCHLUESSEL, "Ja."));

            // 3. Modell vorhanden
            a = frage(e, modellAbfrage(e, true), "Test Modell");
            if (!ok(a)) return ende(s, FRAGE_MODELL, fehlertext(a, e));
            s.add(ja(FRAGE_MODELL, "Ja, " + e.modell() + "."));

            // 4. Testfrage, genau wie beim Lesen eines Dokuments
            Zielschema ziel = new Zielschema("Lies die Limitzahlen aus dem Text.", KiTabelle.schema(json, TEST_FELDER));
            a = frage(e, nachricht(e, anfrage(e.modell(), Dokument.text(TEST_TEXT, "Testfrage"), ziel)), "Test Frage");
            if (!ok(a)) return ende(s, FRAGE_TEST, fehlertext(a, e));
            try {
                auswerten(a.antwort().body(), ziel);
            } catch (KiFehler ex) {
                return ende(s, FRAGE_TEST, ex.getMessage());
            }
            s.add(ja(FRAGE_TEST, "Ja, die Antwort passt zum erwarteten Aufbau."));
            LOG.info("KI-Verbindungstest bestanden ({}, {})", e.modell(), wegZurKi(e));
            return new Verbindungstest(true, s);
        } finally {
            status = null;
        }
    }

    /**
     * Lehnt die KI den Schlüssel mit 400, 401 oder 403 ab und ist kein Workspace eingetragen, kann es ein Schlüssel für die
     * ganze Organisation sein. Den genauen Fehlertext dafür nennt die Doku nicht, deshalb nur als Hinweis.
     */
    private String workspaceHinweis(Abfrage a, KiEinstellungen.Einstellung e) {
        if (a.antwort() == null || e.mitWorkspace()) return "";
        int c = a.antwort().statusCode();
        if (c != 400 && c != 401 && c != 403) return "";
        if (Antwortfehler.aus(json, c, a.antwort().body(), false).art() == KiFehlerart.WORKSPACE) return "";
        return " Gilt der Schlüssel für die ganze Organisation, braucht Apollon die Workspace-ID. Sie wird unter Einstellungen eingetragen.";
    }

    private static boolean ok(Abfrage a) {
        return a.antwort() != null && a.antwort().statusCode() == 200;
    }

    private String fehlertext(Abfrage a, KiEinstellungen.Einstellung e) {
        if (a.antwort() == null) return a.art().meldung() + " (" + a.technisch() + ")";
        Antwortfehler f = Antwortfehler.aus(json, a.antwort().statusCode(), a.antwort().body(), e.mitWorkspace());
        f.protokolliere("Verbindungstest");
        return text(f.art(), e.modell()) + " (" + f.technisch() + ")";
    }

    private static Verbindungstest.Schritt ja(String frage, String text) {
        return new Verbindungstest.Schritt(frage, Verbindungstest.Ergebnis.JA, text);
    }

    /** Hängt den fehlgeschlagenen Schritt an und lässt die übrigen aus. */
    private static Verbindungstest ende(List<Verbindungstest.Schritt> s, String frage, String text) {
        s.add(new Verbindungstest.Schritt(frage, Verbindungstest.Ergebnis.NEIN, text));
        for (String f : List.of(FRAGE_ADRESSE, FRAGE_SCHLUESSEL, FRAGE_MODELL, FRAGE_TEST)) {
            if (s.stream().noneMatch(x -> x.frage().equals(f))) {
                s.add(new Verbindungstest.Schritt(f, Verbindungstest.Ergebnis.AUSGELASSEN, null));
            }
        }
        return new Verbindungstest(false, s);
    }

    // ------------------------------------------------------------------ Netz

    /** Antwort der API, oder ohne Antwort die Fehlerart mit technischer Angabe. */
    private record Abfrage(HttpResponse<String> antwort, KiFehlerart art, String technisch) {
    }

    private HttpRequest modellAbfrage(KiEinstellungen.Einstellung e, boolean mitSchluessel) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(adresse + "/v1/models/"
                        + URLEncoder.encode(e.modell(), StandardCharsets.UTF_8)))
                .timeout(Duration.ofSeconds(8))
                .header("anthropic-version", API_VERSION);
        if (mitSchluessel) anmelden(b, e);
        return b.GET().build();
    }

    /** Eine Anfrage ohne Wiederholung. Fehler beim Verbindungsaufbau landen mit Ursache im Log (11 L4 Punkt 3). */
    private Abfrage frage(KiEinstellungen.Einstellung e, HttpRequest req, String wobei) {
        try {
            return new Abfrage(client(e).send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)), null, null);
        } catch (IOException ex) {
            KiFehlerart art = KiFehlerart.ausAusnahme(ex, mitProxy(e));
            String technisch = ursachen(ex);
            LOG.warn("KI-Fehler {} beim {} ({}): {}", art, wobei, wegZurKi(e), technisch);
            return new Abfrage(null, art, technisch);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new Abfrage(null, KiFehlerart.UNBEKANNT, "unterbrochen");
        }
    }

    private HttpClient client(KiEinstellungen.Einstellung e) {
        HttpClient.Builder b = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).sslContext(ssl)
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
