package de.apollon.server.api;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Adressen, unter denen Tablets im WLAN den Laptop erreichen (für den QR-Code auf der Turniertag-Seite). */
@RestController
@RequestMapping("/api/system")
class SystemController {

    @Value("${server.port:8080}")
    private int port;
    @Value("${apollon.version}")
    private String version;
    @Value("${apollon.datenverzeichnis}")
    private String datenverzeichnis;
    private final org.flywaydb.core.Flyway flyway;

    SystemController(org.flywaydb.core.Flyway flyway) {
        this.flyway = flyway;
    }

    /** Ist dieses Gerät der Laptop der Turnierleitung? Die Oberfläche zeigt sonst nur Eingabe und Monitor. */
    record Zugriff(boolean laptop) {
    }

    @GetMapping("/zugriff")
    Zugriff zugriff(jakarta.servlet.http.HttpServletRequest req) {
        return new Zugriff(de.apollon.server.web.Zugriffsschutz.laptop(req.getRemoteAddr()));
    }

    /** Angaben für „Über Apollon“ (07 J1), nur am Laptop. */
    record Programm(String version, String datenverzeichnis, String sicherungen, String java, String datenbankstand) {
    }

    @GetMapping("/programm")
    Programm programm() {
        java.nio.file.Path daten = java.nio.file.Path.of(datenverzeichnis).toAbsolutePath().normalize();
        var stand = flyway.info().current();
        return new Programm(version.replace("-SNAPSHOT", ""), daten.toString(), daten.resolve("sicherungen").toString(),
                Runtime.version().toString(), stand == null ? "" : stand.getVersion().toString());
    }

    @GetMapping("/adressen")
    List<String> adressen() {
        return de.apollon.server.web.Netzadressen.alle(port);
    }
}
