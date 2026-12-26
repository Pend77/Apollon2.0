package de.apollon.server.ki;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * {@link KiDienst} über HTTP mit {@link HttpClient} aus dem JDK, ohne neue Bibliothek (07 I1, 11 L5). Was je Anbieter
 * anders ist, steht in {@link KiAnbieter}. Hier liegen einmal gemeinsam: Netz, Proxy, Zertifikate, Wiederholung bei
 * Überlastung, Log, Status und Verbindungstest. Jede Antwort läuft durch {@link Schemapruefung}.
 * <p>
 * Der Schlüssel steht nur im Header der Anfrage und nie im Log. Proxy: aus den Einstellungen, sonst die des Rechners
 * ({@code java.net.useSystemProxies}, gesetzt in {@code ApollonApplication}). Kein automatischer Wechsel zu einem
 * anderen Anbieter bei Fehlern (L5 Punkt 6).
 */
@Service
public class HttpKiDienst implements KiDienst {

    private static final Logger LOG = LoggerFactory.getLogger(HttpKiDienst.class);

    /** Wie lange der Status gilt, bevor die KI wieder gefragt wird. */
    private static final Duration STATUS_GILT = Duration.ofSeconds(60);

    private final KiEinstellungen einstellungen;
    private final ObjectMapper json;
    private final Duration zeitlimit;
    private final Map<Anbieter, KiAnbieter> anbieter = new EnumMap<>(Anbieter.class);
    /** Grundadresse je Anbieter aus application.yml, in Tests eine nachgebaute API. */
    private final Map<Anbieter, String> adressen = new EnumMap<>(Anbieter.class);
    /** Java und unter Windows zusätzlich Windows-ROOT (11 L4 Punkt 4). Paketweit änderbar für den Test. */
    javax.net.ssl.SSLContext ssl = KiZertifikate.kontext();

    private volatile KiStatus status;
    private volatile long statusZeit;
    private volatile Zugang statusFuer;

    @Autowired
    public HttpKiDienst(KiEinstellungen einstellungen, ObjectMapper json,
                        @Value("${apollon.ki.adresse:https://api.anthropic.com}") String adresse,
                        @Value("${apollon.ki.zeitlimit:180s}") Duration zeitlimit) {
        this.einstellungen = einstellungen;
        this.json = json;
        this.zeitlimit = zeitlimit;
        anbieter.put(Anbieter.ANTHROPIC, new AnthropicAnbieter(json));
        adressen.put(Anbieter.ANTHROPIC, adresse);
    }

    /** Der eingestellte Zugang mit der Grundadresse des Anbieters. */
    Zugang zugang() {
        KiEinstellungen.Einstellung e = einstellungen.lesen();
        return new Zugang(Anbieter.ANTHROPIC, e.schluessel(), e.modell(), adressen.get(Anbieter.ANTHROPIC), e.proxy(), e.workspace());
    }

    private KiAnbieter anbieter(Zugang z) {
        KiAnbieter a = anbieter.get(z.anbieter());
        if (a == null) throw new KiFehler("Dieser Anbieter ist noch nicht verfügbar. Bitte unter Einstellungen einen anderen wählen. Bitte bis dahin von Hand eingeben.");
        return a;
    }

    // ------------------------------------------------------------------ Lesen

    @Override
    public JsonNode lies(Dokument dokument, Zielschema ziel) {
        Zugang z = zugang();
        if (!z.eingerichtet()) throw new KiFehler("Für die KI fehlt der Schlüssel. Er wird unter Einstellungen eingetragen. Bitte bis dahin von Hand eingeben.");
        KiAnbieter a = anbieter(z);
        pruefeGroesse(a, dokument);
        HttpResponse<String> antwort = senden(z, a, a.lesen(z, dokument, ziel).timeout(zeitlimit).build());
        JsonNode ergebnis = auswerten(a, antwort.body(), ziel);
        LOG.info("KI hat {} gelesen ({}, {})", dokument, z.anbieter(), z.modell());
        return ergebnis;
    }

    /** Grenzen je Anbieter (11 L5 Punkt 10). */
    private static void pruefeGroesse(KiAnbieter a, Dokument d) {
        if (d.art() == Dokument.Art.PDF && d.daten().length > a.hoechstensPdf()) {
            throw new IllegalArgumentException("Die PDF-Datei ist zu groß für die KI (höchstens " + a.hoechstensPdf() / 1024 / 1024
                    + " MB). Bitte nur die nötigen Seiten speichern.");
        }
        if (d.art() == Dokument.Art.BILD && d.daten().length > a.hoechstensBild()) {
            throw new IllegalArgumentException("Das Foto ist zu groß für die KI (höchstens " + a.hoechstensBild() / 1024 / 1024
                    + " MB). Bitte mit kleinerer Auflösung speichern.");
        }
    }

    private HttpResponse<String> senden(Zugang z, KiAnbieter a, HttpRequest req) {
        HttpClient client = client(z);
        for (int versuch = 1; ; versuch++) {
            HttpResponse<String> antwort = ausfuehren(client, req, z);
            int code = antwort.statusCode();
            if (code == 200) return antwort;
            Antwortfehler f = antwortfehler(a, z, antwort);
            if (f.art() == KiFehlerart.UEBERLASTET && versuch < 2) {
                LOG.info("KI antwortet mit {}, zweiter Versuch", code);
                warte(antwort);
                continue;
            }
            f.protokolliere("Lesen");
            throw new KiFehler(f.art(), text(f.art(), z.modell()) + KiFehler.VON_HAND);
        }
    }

    private HttpResponse<String> ausfuehren(HttpClient client, HttpRequest req, Zugang z) {
        try {
            return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException ex) {
            KiFehlerart art = KiFehlerart.ausAusnahme(ex, z.mitProxy());
            LOG.warn("KI-Fehler {} beim Verbindungsaufbau ({}): {}", art, wegZurKi(z), ursachen(ex));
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

    private Antwortfehler antwortfehler(KiAnbieter a, Zugang z, HttpResponse<String> antwort) {
        KiAnbieter.Fehlerangaben f;
        try {
            f = a.fehler(json.readTree(antwort.body() == null ? "" : antwort.body()));
        } catch (IOException | RuntimeException ex) {
            f = KiAnbieter.Fehlerangaben.LEER;
        }
        int code = antwort.statusCode();
        return new Antwortfehler(code, f, a.art(code, f, z));
    }

    /**
     * Fehlerantwort der API (11 Aufgabe L4 Punkt 3): Code, Typ, genauerer Code und Meldung des Anbieters fürs Log und den
     * Verbindungstest. Die Meldung ist von allem befreit, was wie ein Schlüssel aussieht.
     */
    record Antwortfehler(int code, KiAnbieter.Fehlerangaben f, KiFehlerart art) {

        /** Für die Oberfläche: „HTTP 402 billing_error: …“. */
        String technisch() {
            StringBuilder s = new StringBuilder("HTTP ").append(code);
            if (f.typ() != null) s.append(' ').append(f.typ());
            if (f.fehlercode() != null) s.append(" (").append(f.fehlercode()).append(')');
            if (f.nachricht() != null && !f.nachricht().isBlank()) s.append(": ").append(f.nachricht());
            return s.toString();
        }

        void protokolliere(String wobei) {
            LOG.warn("KI-Fehler {} beim {}: {}", art, wobei, technisch());
        }
    }

    /**
     * Schlüssel beginnen bei Anthropic und OpenAI mit „sk-“, bei Google mit „AIza“. Sicherheitshalber nie in Log oder
     * Oberfläche.
     */
    static String ohneSchluessel(String text) {
        return text == null ? null : text.replaceAll("sk-[A-Za-z0-9_\\-]{4,}", "sk-…").replaceAll("AIza[A-Za-z0-9_\\-]{8,}", "AIza…");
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

    /** Wie die Anfrage zur KI geht, für Log und Verbindungstest. */
    private static String wegZurKi(Zugang z) {
        if (z.mitProxy()) return z.adresse() + " über den Proxy " + z.proxy();
        try {
            List<java.net.Proxy> p = ProxySelector.getDefault() == null ? List.of()
                    : ProxySelector.getDefault().select(URI.create(z.adresse()));
            if (!p.isEmpty() && p.get(0).type() != java.net.Proxy.Type.DIRECT) {
                return z.adresse() + " über den Proxy des Rechners " + p.get(0).address();
            }
        } catch (RuntimeException ex) {
            // ohne Angabe zum Proxy weiter
        }
        return z.adresse() + " direkt";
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

    /** Liest die Antwort und prüft sie gegen das Schema. */
    JsonNode auswerten(KiAnbieter a, String body, Zielschema ziel) {
        JsonNode antwort;
        try {
            antwort = json.readTree(body);
        } catch (IOException ex) {
            throw new KiFehler(KiFehler.KEINE_ANTWORT);
        }
        String text = a.ergebnis(antwort);
        JsonNode ergebnis;
        try {
            ergebnis = text == null ? null : json.readTree(text);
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
        Zugang z = zugang();
        KiStatus s = status;
        if (s != null && z.equals(statusFuer) && System.currentTimeMillis() - statusZeit < STATUS_GILT.toMillis()) return s;
        s = pruefen(z);
        status = s;
        statusFuer = z;
        statusZeit = System.currentTimeMillis();
        return s;
    }

    /** Mit {@code neu} gilt der gemerkte Status nicht, z. B. nach „Speichern und prüfen“ (11 L4, Mangel 6). */
    @Override
    public KiStatus status(boolean neu) {
        if (neu) status = null;
        return status();
    }

    private KiStatus pruefen(Zugang z) {
        if (!z.eingerichtet()) {
            return new KiStatus(false, false, z.modell(), "Für die KI fehlt der Schlüssel. Er wird unter Einstellungen eingetragen.");
        }
        KiAnbieter a = anbieter.get(z.anbieter());
        if (a == null) return new KiStatus(true, false, z.modell(), "Dieser Anbieter ist noch nicht verfügbar.");
        Abfrage ab = frage(z, a.modell(z).timeout(Duration.ofSeconds(8)).build(), "Status");
        if (ab.antwort() == null) return new KiStatus(true, false, z.modell(), ab.art().meldung() + KiFehler.VON_HAND);
        if (ab.antwort().statusCode() == 200) return new KiStatus(true, true, z.modell(), null);
        Antwortfehler f = antwortfehler(a, z, ab.antwort());
        f.protokolliere("Status");
        return new KiStatus(true, false, z.modell(), text(f.art(), z.modell()) + KiFehler.VON_HAND);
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
        Zugang z = zugang();
        List<Verbindungstest.Schritt> s = new ArrayList<>();
        try {
            KiAnbieter a = anbieter.get(z.anbieter());
            if (a == null || z.adresse() == null) return ende(s, FRAGE_ADRESSE, "Es ist noch keine Adresse für die KI eingetragen.");
            // 1. Adresse erreichbar: ohne Schlüssel, jede Antwort der API heißt, dass Netz, Proxy und Zertifikat gehen
            Abfrage ab = frage(z, a.erreichbar(z).timeout(Duration.ofSeconds(15)).build(), "Test Adresse");
            if (ab.antwort() == null) return ende(s, FRAGE_ADRESSE, ab.art().meldung() + " (" + ab.technisch() + ", " + wegZurKi(z) + ")");
            if (ab.antwort().statusCode() == 407) return ende(s, FRAGE_ADRESSE, KiFehlerart.PROXY.meldung() + " (HTTP 407)");
            s.add(ja(FRAGE_ADRESSE, "Ja, " + wegZurKi(z) + "."));

            // 2. Schlüssel gültig
            if (!z.eingerichtet()) return ende(s, FRAGE_SCHLUESSEL, "Es ist noch kein Schlüssel gespeichert.");
            ab = frage(z, a.modellliste(z).timeout(Duration.ofSeconds(15)).build(), "Test Schlüssel");
            if (!ok(ab)) return ende(s, FRAGE_SCHLUESSEL, fehlertext(a, ab, z) + hinweisZumSchluessel(a, ab, z));
            s.add(ja(FRAGE_SCHLUESSEL, "Ja."));

            // 3. Modell vorhanden
            ab = frage(z, a.modell(z).timeout(Duration.ofSeconds(15)).build(), "Test Modell");
            if (!ok(ab)) return ende(s, FRAGE_MODELL, fehlertext(a, ab, z));
            s.add(ja(FRAGE_MODELL, "Ja, " + z.modell() + "."));

            // 4. Testfrage, genau wie beim Lesen eines Dokuments
            Zielschema ziel = new Zielschema("Lies die Limitzahlen aus dem Text.", KiTabelle.schema(json, TEST_FELDER));
            ab = frage(z, a.lesen(z, Dokument.text(TEST_TEXT, "Testfrage"), ziel).timeout(zeitlimit).build(), "Test Frage");
            if (!ok(ab)) return ende(s, FRAGE_TEST, fehlertext(a, ab, z));
            try {
                auswerten(a, ab.antwort().body(), ziel);
            } catch (KiFehler ex) {
                return ende(s, FRAGE_TEST, ex.getMessage());
            }
            s.add(ja(FRAGE_TEST, "Ja, die Antwort passt zum erwarteten Aufbau."));
            LOG.info("KI-Verbindungstest bestanden ({}, {}, {})", z.anbieter(), z.modell(), wegZurKi(z));
            return new Verbindungstest(true, s);
        } finally {
            status = null;
        }
    }

    private String hinweisZumSchluessel(KiAnbieter a, Abfrage ab, Zugang z) {
        if (ab.antwort() == null) return "";
        Antwortfehler f = antwortfehler(a, z, ab.antwort());
        return a.hinweisZumSchluessel(f.code(), f.f(), z);
    }

    private static boolean ok(Abfrage a) {
        return a.antwort() != null && a.antwort().statusCode() == 200;
    }

    private String fehlertext(KiAnbieter a, Abfrage ab, Zugang z) {
        if (ab.antwort() == null) return ab.art().meldung() + " (" + ab.technisch() + ")";
        Antwortfehler f = antwortfehler(a, z, ab.antwort());
        f.protokolliere("Verbindungstest");
        return text(f.art(), z.modell()) + " (" + f.technisch() + ")";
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

    /** Eine Anfrage ohne Wiederholung. Fehler beim Verbindungsaufbau landen mit Ursache im Log (11 L4 Punkt 3). */
    private Abfrage frage(Zugang z, HttpRequest req, String wobei) {
        try {
            return new Abfrage(client(z).send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)), null, null);
        } catch (IOException ex) {
            KiFehlerart art = KiFehlerart.ausAusnahme(ex, z.mitProxy());
            String technisch = ursachen(ex);
            LOG.warn("KI-Fehler {} beim {} ({}): {}", art, wobei, wegZurKi(z), technisch);
            return new Abfrage(null, art, technisch);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new Abfrage(null, KiFehlerart.UNBEKANNT, "unterbrochen");
        }
    }

    private HttpClient client(Zugang z) {
        HttpClient.Builder b = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).sslContext(ssl)
                .followRedirects(HttpClient.Redirect.NORMAL);
        if (z.mitProxy()) {
            int i = z.proxy().lastIndexOf(':');
            b.proxy(ProxySelector.of(new InetSocketAddress(z.proxy().substring(0, i), Integer.parseInt(z.proxy().substring(i + 1)))));
        } else if (ProxySelector.getDefault() != null) {
            b.proxy(ProxySelector.getDefault());
        }
        return b.build();
    }
}
