package de.apollon.server;

import de.apollon.server.web.Browser;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Arrays;

@SpringBootApplication
public class ApollonApplication {

    public static void main(String[] args) {
        // Zweiter Doppelklick auf das Programm: Apollon läuft schon, dann nur den Browser öffnen
        if (browserGewuenscht(args) && laeuftSchon(port(args))) {
            Browser.oeffnen("http://localhost:" + port(args));
            return;
        }
        SpringApplication.run(ApollonApplication.class, args);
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
