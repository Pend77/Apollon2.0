package de.apollon.server.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/** Öffnet den Standardbrowser des Laptops. Spring Boot läuft ohne Bildschirm-Bibliothek, deshalb über das Betriebssystem. */
public final class Browser {

    private static final Logger LOG = LoggerFactory.getLogger(Browser.class);

    private Browser() {
    }

    public static void oeffnen(String adresse) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String[] befehl = os.contains("win") ? new String[]{"rundll32", "url.dll,FileProtocolHandler", adresse}
                : os.contains("mac") ? new String[]{"open", adresse}
                : new String[]{"xdg-open", adresse};
        try {
            new ProcessBuilder(befehl).start();
        } catch (Exception e) {
            LOG.info("Browser ließ sich nicht öffnen. Bitte {} von Hand öffnen.", adresse);
        }
    }
}
