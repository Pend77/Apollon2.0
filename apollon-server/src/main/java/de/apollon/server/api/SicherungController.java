package de.apollon.server.api;

import de.apollon.server.sicherung.Tausch;
import de.apollon.server.sicherung.ZurueckspielService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Seite Sicherung (14 M1). Auch ohne Turnier erreichbar, denn ein neuer Laptop hat keines. Nur am Laptop, wie alles
 * außerhalb der Liste WLAN im {@code Zugriffsschutz}.
 */
@RestController
@RequestMapping("/api/sicherung")
class SicherungController {

    private final ZurueckspielService dienst;
    private final Path daten;

    SicherungController(ZurueckspielService dienst, @Value("${apollon.datenverzeichnis}") String datenverzeichnis) {
        this.dienst = dienst;
        this.daten = Path.of(datenverzeichnis).toAbsolutePath();
    }

    /** Die ganze Datenbank als ZIP, alle Turniere und der Schützenstamm. */
    @GetMapping
    ResponseEntity<Resource> herunterladen() throws IOException {
        var datei = dienst.sicherungZumHerunterladen();
        datei.toFile().deleteOnExit();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("apollon-sicherung-" + LocalDate.now() + ".zip").build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new FileSystemResource(datei));
    }

    @PostMapping("/pruefen")
    ZurueckspielService.Pruefung pruefen(@RequestParam("datei") MultipartFile datei) throws IOException {
        try (InputStream ein = datei.getInputStream()) {
            return dienst.pruefen(ein);
        }
    }

    record Wahl(String kennung) {
    }

    @PostMapping("/zurueckspielen")
    ZurueckspielService.Antwort zurueckspielen(@RequestBody Wahl wahl) throws IOException {
        return dienst.zurueckspielen(wahl.kennung());
    }

    /**
     * Was beim letzten Start passiert ist. Die Seite fragt das nach dem Neustart ab.
     *
     * @param zurueckgespielt Zeitpunkt des Tauschs in diesem Programmlauf, null ohne
     * @param alteDatei       Name der Datei mit dem vorigen Stand im Datenordner
     */
    record Status(boolean vorgemerkt, Instant zurueckgespielt, String alteDatei, String fehler, String datenordner) {
    }

    @GetMapping("/status")
    Status status() {
        var e = Tausch.letztes().orElse(null);
        return new Status(Tausch.vorgemerkt(daten),
                e == null || e.fehler() != null ? null : e.zeit(),
                e == null || e.alteDatei() == null ? null : e.alteDatei().getFileName().toString(),
                e == null ? null : e.fehler(),
                daten.toString());
    }
}
