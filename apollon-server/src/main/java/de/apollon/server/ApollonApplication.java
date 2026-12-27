package de.apollon.server;

import de.apollon.server.sicherung.Tausch;
import de.apollon.server.sicherung.TauschBeimStart;
import de.apollon.server.web.Browser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Stream;

@SpringBootApplication
public class ApollonApplication {

    private static final Logger LOG = LoggerFactory.getLogger(ApollonApplication.class);

    /** Argumente des Starts über {@link #main}, null in Tests. Der Neustart nimmt dieselben. */
    private static volatile String[] startArgumente;
    private static volatile ConfigurableApplicationContext kontext;

    public static void main(String[] args) {
        // Zweiter Doppelklick auf das Programm: Apollon läuft schon, dann nur den Browser öffnen
        if (browserGewuenscht(args) && laeuftSchon(port(args))) {
            Browser.oeffnen("http://localhost:" + port(args));
            return;
        }
        // Die KI (07 I1) geht über den Proxy des Rechners, wenn in den Einstellungen keiner steht.
        // Muss vor dem ersten Netzzugriff gesetzt sein.
        if (System.getProperty("java.net.useSystemProxies") == null) System.setProperty("java.net.useSystemProxies", "true");
        startArgumente = args;
        kontext = starte(args);
    }

    /**
     * Startet Apollon. Vor dem Öffnen der Datenbank tauscht {@link TauschBeimStart} eine vorgemerkte Sicherung (14 M1).
     * Startet Apollon mit der getauschten Datenbank nicht, kommt der vorige Stand zurück und Apollon startet damit.
     */
    static ConfigurableApplicationContext starte(String[] args) {
        TauschBeimStart tausch = new TauschBeimStart();
        SpringApplication app = new SpringApplication(ApollonApplication.class);
        app.addListeners(tausch);
        try {
            return app.run(args);
        } catch (RuntimeException e) {
            Optional<Path> alt = tausch.alteDatei();
            if (alt.isEmpty()) throw e;
            LOG.error("Mit der zurückgespielten Sicherung startet Apollon nicht. Der vorige Stand kommt zurück.", e);
            try {
                Tausch.rueckgaengig(tausch.datenverzeichnis(), alt.get());
            } catch (IOException io) {
                LOG.error("Vorigen Stand nicht zurückgeholt: {}", io.toString());
                throw e;
            }
            SpringApplication nochmal = new SpringApplication(ApollonApplication.class);
            return nochmal.run(args);
        }
    }

    /**
     * Neustart im selben Programm (14 M1): Kern mit Datenbank schließen, beim Start tauschen, wieder starten. Fenster,
     * Konsole und Port bleiben. Läuft in einem eigenen Thread, damit die Antwort an die Oberfläche noch rausgeht.
     *
     * @return false, wenn Apollon nicht über {@link #main} läuft (Tests)
     */
    public static boolean neuStarten() {
        String[] args = startArgumente;
        if (args == null || kontext == null) return false;
        String[] ohneBrowser = Stream.concat(Arrays.stream(args).filter(a -> !a.startsWith("--apollon.browser-oeffnen=")),
                Stream.of("--apollon.browser-oeffnen=false")).toArray(String[]::new);
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(1000);
                LOG.info("Apollon startet neu.");
                SpringApplication.exit(kontext);
                kontext = starte(ohneBrowser);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException e) {
                LOG.error("Neustart fehlgeschlagen. Bitte Apollon von Hand neu starten.", e);
            }
        }, "apollon-neustart");
        t.setDaemon(false);
        t.start();
        return true;
    }

    /** Der Installer startet mit -Dapollon.browser-oeffnen=true, ein Argument --apollon.browser-oeffnen=false geht vor. */
    static boolean browserGewuenscht(String[] args) {
        return Arrays.stream(args).filter(a -> a.startsWith("--apollon.browser-oeffnen="))
                .map(a -> a.substring(a.indexOf('=') + 1)).findFirst()
                .map(Boolean::parseBoolean)
                .orElse(Boolean.getBoolean("apollon.browser-oeffnen"));
    }

    static int port(String[] args) {
        return Arrays.stream(args).filter(a -> a.startsWith("--server.port="))
                .map(a -> Integer.parseInt(a.substring(a.indexOf('=') + 1))).findFirst()
                .orElse(Integer.getInteger("server.port", 8080));
    }

    private static boolean laeuftSchon(int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("localhost", port), 500);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
