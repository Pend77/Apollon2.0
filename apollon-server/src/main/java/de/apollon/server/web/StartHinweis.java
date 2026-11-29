package de.apollon.server.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Collections;

/** Zeigt beim Start, unter welcher Adresse Tablets das Programm erreichen. */
@Component
class StartHinweis {

    private static final Logger LOG = LoggerFactory.getLogger(StartHinweis.class);

    @Value("${server.port:8080}")
    private int port;

    /** Der Installer setzt das auf true: nach dem Start öffnet sich der Browser von selbst. */
    @Value("${apollon.browser-oeffnen:false}")
    private boolean browserOeffnen;

    @EventListener(ApplicationReadyEvent.class)
    void bereit() throws SocketException {
        LOG.info("Apollon Neu bereit: http://localhost:{}", port);
        LOG.info("Dieses Fenster offen lassen. Schließen beendet Apollon Neu.");
        if (browserOeffnen) Browser.oeffnen("http://localhost:" + port);
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!ni.isUp() || ni.isLoopback()) continue;
            ni.inetAddresses().filter(a -> a instanceof Inet4Address)
                    .forEach(a -> LOG.info("Tablets im WLAN: http://{}:{}/eingabe", a.getHostAddress(), port));
        }
    }
}
