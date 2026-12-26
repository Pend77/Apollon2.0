package de.apollon.server.ki;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Ursachen getrennt melden, Fehler ins Log ohne Schlüssel und Dokument, „Verbindung testen“ (11 Aufgabe L4). Alles gegen
 * {@link FakeApi} oder einen eigenen HTTPS-Server auf localhost, nie gegen das Internet.
 */
@ExtendWith(OutputCaptureExtension.class)
class KiVerbindungTest {

    private final ObjectMapper json = new ObjectMapper();
    private FakeApi api;
    private ClaudeKiDienstTest.Einstellungen einstellungen;
    private ClaudeKiDienst ki;

    private Zielschema ziel() {
        return new Zielschema("Lies die Limitzahlen.", KiTabelle.schema(json, ClaudeKiDienst.TEST_FELDER));
    }

    private static String fehler(String typ, String nachricht) {
        return "{\"type\":\"error\",\"error\":{\"type\":\"" + typ + "\",\"message\":\"" + nachricht + "\"}}";
    }

    @BeforeEach
    void starten() throws Exception {
        api = new FakeApi();
        einstellungen = new ClaudeKiDienstTest.Einstellungen(new KiEinstellungen.Einstellung(FakeApi.SCHLUESSEL, "claude-opus-5-5", null));
        ki = new ClaudeKiDienst(einstellungen, json, api.adresse(), Duration.ofSeconds(5));
    }

    @AfterEach
    void stoppen() {
        api.close();
    }

    /** 400, 401, 402, 403, 404, 413, 429 (auch Ausgabengrenze) und 529 haben je eine eigene Meldung. */
    @Test
    void jedeUrsacheEigeneMeldung() {
        Map<Integer, KiFehlerart> erwartet = Map.of(400, KiFehlerart.ABGELEHNT, 401, KiFehlerart.SCHLUESSEL,
                402, KiFehlerart.GUTHABEN, 403, KiFehlerart.BERECHTIGUNG, 404, KiFehlerart.MODELL,
                413, KiFehlerart.ZU_GROSS, 429, KiFehlerart.UEBERLASTET, 529, KiFehlerart.UEBERLASTET);
        Set<String> meldungen = new HashSet<>();
        for (var e : erwartet.entrySet()) {
            api.code = e.getKey();
            api.antwort = fehler("x", "y");
            KiFehler f = catchThrowableOfType(() -> ki.lies(Dokument.text("x", null), ziel()), KiFehler.class);
            assertThat(f.art()).as("HTTP %d", e.getKey()).isEqualTo(e.getValue());
            assertThat(f.getMessage()).endsWith("Bitte von Hand eingeben.");
            meldungen.add(f.getMessage());
        }
        assertThat(meldungen).hasSize(7);
        assertThat(ClaudeKiDienst.text(KiFehlerart.MODELL, "claude-xyz")).contains("claude-xyz");

        // Monatliche Ausgabengrenze: 429 mit Fehlercode, ohne zweiten Versuch
        api.code = 429;
        api.anfragen = 0;
        api.antwort = "{\"type\":\"error\",\"error\":{\"type\":\"rate_limit_error\",\"message\":\"m\","
                + "\"details\":{\"error_code\":\"enforced_spend_limit_reached\"}}}";
        KiFehler f = catchThrowableOfType(() -> ki.lies(Dokument.text("x", null), ziel()), KiFehler.class);
        assertThat(f.art()).isEqualTo(KiFehlerart.AUSGABENGRENZE);
        assertThat(api.anfragen).isEqualTo(1);
    }

    /** Bricht die Verbindung ab oder kommt die Antwort zu spät, ist das kein „überlastet“ und kein Schlüsselfehler. */
    @Test
    void abbruchUndZeitlimit() throws Exception {
        api.abbrechen = true;
        KiFehler f = catchThrowableOfType(() -> ki.lies(Dokument.text("x", null), ziel()), KiFehler.class);
        assertThat(f.art()).isEqualTo(KiFehlerart.KEIN_NETZ);

        api.abbrechen = false;
        api.verzoegerung = 3000;
        ClaudeKiDienst ungeduldig = new ClaudeKiDienst(einstellungen, json, api.adresse(), Duration.ofSeconds(1));
        f = catchThrowableOfType(() -> ungeduldig.lies(Dokument.text("x", null), ziel()), KiFehler.class);
        assertThat(f.art()).isEqualTo(KiFehlerart.ZEITLIMIT);
    }

    /** Zuordnung der Ausnahmen aus dem HttpClient, auch wenn die Ursache tief in der Kette steckt. */
    @Test
    void ausnahmenWerdenZugeordnet() {
        ConnectException name = new ConnectException();
        name.initCause(new UnresolvedAddressException());
        assertThat(KiFehlerart.ausAusnahme(name, false)).isEqualTo(KiFehlerart.NAME_NICHT_GEFUNDEN);
        assertThat(KiFehlerart.ausAusnahme(name, true)).isEqualTo(KiFehlerart.PROXY);
        assertThat(KiFehlerart.ausAusnahme(new ConnectException(), false)).isEqualTo(KiFehlerart.KEIN_NETZ);
        assertThat(KiFehlerart.ausAusnahme(new HttpConnectTimeoutException("x"), true)).isEqualTo(KiFehlerart.PROXY);
        assertThat(KiFehlerart.ausAusnahme(new HttpTimeoutException("x"), false)).isEqualTo(KiFehlerart.ZEITLIMIT);
        assertThat(KiFehlerart.ausAusnahme(new IOException("Unable to tunnel through proxy. Proxy returns \"HTTP/1.1 407\""), true))
                .isEqualTo(KiFehlerart.PROXY);
        IOException zertifikat = new IOException(new javax.net.ssl.SSLHandshakeException("PKIX path building failed"));
        assertThat(KiFehlerart.ausAusnahme(zertifikat, false)).isEqualTo(KiFehlerart.ZERTIFIKAT);
    }

    /** Ein HTTPS-Server mit eigenem Zertifikat ergibt die Zertifikatsmeldung, nicht „Braucht Internet“. */
    @Test
    void fremdesZertifikat(@TempDir Path ordner) throws Exception {
        HttpsServer https = httpsMitEigenemZertifikat(ordner).server();
        try {
            ClaudeKiDienst sicher = new ClaudeKiDienst(einstellungen, json,
                    "https://localhost:" + https.getAddress().getPort(), Duration.ofSeconds(5));
            KiFehler f = catchThrowableOfType(() -> sicher.lies(Dokument.text("x", null), ziel()), KiFehler.class);
            assertThat(f.art()).isEqualTo(KiFehlerart.ZERTIFIKAT);
            assertThat(f.getMessage()).doesNotContain("Internet");
            assertThat(sicher.status().hinweis()).startsWith(KiFehlerart.ZERTIFIKAT.meldung());
            Verbindungstest t = sicher.verbindungTesten();
            assertThat(t.schritte().get(0).ergebnis()).isEqualTo(Verbindungstest.Ergebnis.NEIN);
            assertThat(t.schritte().get(0).text()).contains("SSLHandshakeException");
        } finally {
            https.stop(0);
        }
    }

    /** Ins Log kommen Fehlerart, HTTP-Code und Meldung des Anbieters, nie Schlüssel und nie Dokumentinhalt. */
    @Test
    void logOhneSchluesselUndDokument(CapturedOutput log) {
        api.code = 400;
        api.antwort = fehler("invalid_request_error", "output_config.format.schema: ungueltig, Schluessel sk-ant-test");
        assertThatThrownBy(() -> ki.lies(Dokument.text("Max Mustermann geheim 12.03.2012", null), ziel()));
        api.code = 200;
        api.modellCode = 402;
        api.modellAntwort = fehler("billing_error", "Your credit balance is too low");
        ki.status(true);
        ki.verbindungTesten();

        assertThat(log.getAll()).contains("KI-Fehler ABGELEHNT", "HTTP 400 invalid_request_error", "output_config.format.schema")
                .contains("KI-Fehler GUTHABEN", "HTTP 402 billing_error")
                .doesNotContain(FakeApi.SCHLUESSEL)
                .doesNotContain("Mustermann");
    }

    /** Alle vier Schritte gelingen, die Testfrage geht wie eine echte Auswertung mit Schema an die KI. */
    @Test
    void verbindungstestBestanden() throws Exception {
        api.antwort = FakeApi.text("{\"zeilen\":[{\"klasse\":\"Recurve Herren\",\"ringe\":560,\"bogen\":\"Recurve\"}]}");
        Verbindungstest t = ki.verbindungTesten();
        assertThat(t.bereit()).isTrue();
        assertThat(t.schritte()).extracting(Verbindungstest.Schritt::frage).containsExactly(ClaudeKiDienst.FRAGE_ADRESSE,
                ClaudeKiDienst.FRAGE_SCHLUESSEL, ClaudeKiDienst.FRAGE_MODELL, ClaudeKiDienst.FRAGE_TEST);
        assertThat(t.schritte()).extracting(Verbindungstest.Schritt::ergebnis).containsOnly(Verbindungstest.Ergebnis.JA);
        assertThat(t.schritte().get(0).text()).contains("direkt");
        assertThat(json.readTree(api.letzteAnfrage).path("output_config").path("format").path("schema").toString())
                .contains("Recurve");
    }

    /** Nach dem ersten Fehler sind die übrigen Schritte ausgelassen. Der Fehler nennt Code und Meldung des Anbieters. */
    @Test
    void verbindungstestZeigtDenSchritt() {
        einstellungen.wert = new KiEinstellungen.Einstellung("sk-falsch", "claude-opus-5-5", null);
        Verbindungstest t = ki.verbindungTesten();
        assertThat(t.bereit()).isFalse();
        assertThat(t.schritte()).extracting(Verbindungstest.Schritt::ergebnis).containsExactly(Verbindungstest.Ergebnis.JA,
                Verbindungstest.Ergebnis.NEIN, Verbindungstest.Ergebnis.AUSGELASSEN, Verbindungstest.Ergebnis.AUSGELASSEN);
        assertThat(t.schritte().get(1).text()).contains("Schlüssel nicht an", "HTTP 401");

        einstellungen.wert = new KiEinstellungen.Einstellung(FakeApi.SCHLUESSEL, "claude-opus-5-5", null);
        api.code = 400;
        api.antwort = fehler("invalid_request_error", "output_config.format.schema: enum mit null");
        t = ki.verbindungTesten();
        assertThat(t.schritte().get(3).ergebnis()).isEqualTo(Verbindungstest.Ergebnis.NEIN);
        assertThat(t.schritte().get(3).text()).contains("HTTP 400 invalid_request_error: output_config.format.schema: enum mit null");

        ClaudeKiDienst ohneNetz = new ClaudeKiDienst(einstellungen, json, "http://127.0.0.1:1", Duration.ofSeconds(2));
        t = ohneNetz.verbindungTesten();
        assertThat(t.schritte().get(0).text()).startsWith(KiFehlerart.KEIN_NETZ.meldung());

        einstellungen.wert = new KiEinstellungen.Einstellung(null, "claude-opus-5-5", null);
        t = ki.verbindungTesten();
        assertThat(t.schritte().get(1).text()).contains("kein Schlüssel");
    }

    /** Der Test fragt neu, auch innerhalb der 60 Sekunden, und danach fragt auch der Status neu. */
    @Test
    void testUndNeuePruefungUmgehenDenGemerktenStatus() {
        assertThat(ki.status().erreichbar()).isTrue();
        api.modellCode = 404;
        api.modellAntwort = fehler("not_found_error", "model: claude-opus-5-5");
        assertThat(ki.status().erreichbar()).as("gemerkt").isTrue();

        int vorher = api.modellAnfragen;
        Verbindungstest t = ki.verbindungTesten();
        assertThat(api.modellAnfragen).isGreaterThan(vorher);
        assertThat(t.schritte().get(1).ergebnis()).isEqualTo(Verbindungstest.Ergebnis.NEIN);
        assertThat(ki.status().erreichbar()).isFalse();

        api.modellCode = 200;
        assertThat(ki.status().erreichbar()).as("gemerkt").isFalse();
        assertThat(ki.status(true).erreichbar()).isTrue();
    }

    /**
     * Zweiter Zertifikatsspeicher (unter Windows Windows-ROOT): Kennt nur er das Zertifikat, geht die Verbindung. Der
     * Rechnername wird weiter geprüft, über 127.0.0.1 statt localhost wird abgelehnt (11 L4 Punkt 4).
     */
    @Test
    void zweiterSpeicherOhneAbschaltenDerPruefung(@TempDir Path ordner) throws Exception {
        Https https = httpsMitEigenemZertifikat(ordner);
        try {
            KeyStore nurDieser = KeyStore.getInstance("PKCS12");
            nurDieser.load(null, null);
            nurDieser.setCertificateEntry("eigen", https.speicher().getCertificate("test"));
            javax.net.ssl.SSLContext zwei = KiZertifikate.kontext(List.of(KiZertifikate.pruefer(null), KiZertifikate.pruefer(nurDieser)));
            int port = https.server().getAddress().getPort();

            ClaudeKiDienst mitZweitem = new ClaudeKiDienst(einstellungen, json, "https://localhost:" + port, Duration.ofSeconds(5));
            mitZweitem.ssl = zwei;
            assertThat(mitZweitem.status().erreichbar()).isTrue();

            ClaudeKiDienst falscherName = new ClaudeKiDienst(einstellungen, json, "https://127.0.0.1:" + port, Duration.ofSeconds(5));
            falscherName.ssl = zwei;
            assertThat(falscherName.status().hinweis()).startsWith(KiFehlerart.ZERTIFIKAT.meldung());

            ClaudeKiDienst nurJava = new ClaudeKiDienst(einstellungen, json, "https://localhost:" + port, Duration.ofSeconds(5));
            nurJava.ssl = KiZertifikate.kontext(List.of(KiZertifikate.pruefer(null)));
            assertThat(nurJava.status().hinweis()).startsWith(KiFehlerart.ZERTIFIKAT.meldung());
        } finally {
            https.server().stop(0);
        }
        assertThat(KiZertifikate.kontext()).isNotNull();
    }

    /** Mit eingetragenem Workspace geht der Header bei jeder Anfrage mit Schlüssel mit, ohne nicht (11 L4 Punkt 7). */
    @Test
    void workspaceHeader() throws Exception {
        api.antwort = FakeApi.text("{\"zeilen\":[]}");
        ki.lies(Dokument.text("x", null), ziel());
        assertThat(api.letzteHeader).doesNotContainKey("anthropic-workspace-id");
        assertThat(api.letzterModellHeader).doesNotContainKey("anthropic-workspace-id");

        einstellungen.wert = new KiEinstellungen.Einstellung(FakeApi.SCHLUESSEL, "claude-opus-5-5", null, "wrkspc_01Abc");
        ki.lies(Dokument.text("x", null), ziel());
        assertThat(api.letzteHeader).containsEntry("anthropic-workspace-id", "wrkspc_01Abc");
        ki.verbindungTesten();
        assertThat(api.letzterModellHeader).containsEntry("anthropic-workspace-id", "wrkspc_01Abc");
        assertThat(einstellungen.wert.toString()).doesNotContain(FakeApi.SCHLUESSEL);
    }

    /**
     * Verlangt der Anbieter einen Workspace und ist keiner eingetragen, sagt die Meldung genau das. Bei einem anderen 400
     * ohne Workspace steht nur ein Hinweis darunter. Ein Ausgabenlimit eines Workspace bleibt „abgelehnt“.
     */
    @Test
    void fehlenderWorkspace() {
        api.modellCode = 400;
        api.modellAntwort = fehler("invalid_request_error", "anthropic-workspace-id header is required for this API key");
        assertThat(ki.status(true).hinweis()).startsWith(KiFehlerart.WORKSPACE.meldung());
        Verbindungstest t = ki.verbindungTesten();
        assertThat(t.schritte().get(1).text()).startsWith(KiFehlerart.WORKSPACE.meldung()).contains("HTTP 400");

        api.modellAntwort = fehler("invalid_request_error", "something else");
        t = ki.verbindungTesten();
        assertThat(t.schritte().get(1).text()).startsWith(KiFehlerart.ABGELEHNT.meldung()).contains("Workspace-ID");

        assertThat(KiFehlerart.ausAntwort(400, null, "Workspace spend limit reached", false)).isEqualTo(KiFehlerart.ABGELEHNT);
        assertThat(KiFehlerart.ausAntwort(400, null, "workspace", true)).isEqualTo(KiFehlerart.ABGELEHNT);
    }

    // ------------------------------------------------------------------ Hilfen

    record Https(HttpsServer server, KeyStore speicher) {
    }

    /** HTTPS-Server mit selbst ausgestelltem Zertifikat für localhost, erzeugt mit keytool aus dem laufenden JDK. */
    private static Https httpsMitEigenemZertifikat(Path ordner) throws Exception {
        Path datei = ordner.resolve("eigen.p12");
        String keytool = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").startsWith("Windows") ? "keytool.exe" : "keytool").toString();
        Process p = new ProcessBuilder(List.of(keytool, "-genkeypair", "-alias", "test", "-keyalg", "RSA", "-keysize", "2048",
                "-dname", "CN=localhost", "-ext", "SAN=dns:localhost", "-validity", "2", "-storetype", "PKCS12", "-keystore", datei.toString(),
                "-storepass", "geheim1", "-keypass", "geheim1")).redirectErrorStream(true).start();
        p.getInputStream().readAllBytes();
        assertThat(p.waitFor(60, TimeUnit.SECONDS)).isTrue();
        assertThat(p.exitValue()).isZero();

        KeyStore ks = KeyStore.getInstance("PKCS12");
        try (FileInputStream in = new FileInputStream(datei.toFile())) {
            ks.load(in, "geheim1".toCharArray());
        }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(ks, "geheim1".toCharArray());
        SSLContext ssl = SSLContext.getInstance("TLS");
        ssl.init(kmf.getKeyManagers(), null, null);

        HttpsServer s = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.setHttpsConfigurator(new HttpsConfigurator(ssl));
        s.createContext("/", x -> {
            x.sendResponseHeaders(200, -1);
            x.close();
        });
        s.start();
        return new Https(s, ks);
    }
}
