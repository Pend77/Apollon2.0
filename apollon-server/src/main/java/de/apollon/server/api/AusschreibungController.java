package de.apollon.server.api;

import de.apollon.server.ausschreibung.AusschreibungAngaben;
import de.apollon.server.ausschreibung.AusschreibungService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/** Ausschreibung ansehen, ausfüllen und herunterladen (11 L3). Nur am Laptop. */
@RestController
@RequestMapping("/api/turnier/{turnierId}")
class AusschreibungController {

    private static final MediaType DOCX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private final AusschreibungService ausschreibung;

    AusschreibungController(AusschreibungService ausschreibung) {
        this.ausschreibung = ausschreibung;
    }

    @GetMapping("/ausschreibung")
    AusschreibungService.Seite seite(@PathVariable long turnierId) {
        return ausschreibung.seite(turnierId);
    }

    @PutMapping("/ausschreibung")
    AusschreibungService.Seite speichern(@PathVariable long turnierId, @RequestBody AusschreibungAngaben angaben) {
        return ausschreibung.speichern(turnierId, angaben);
    }

    @GetMapping("/ausschreibung.txt")
    ResponseEntity<byte[]> text(@PathVariable long turnierId) {
        return datei(ausschreibung.text(turnierId), ausschreibung.dateiname(turnierId, ".txt"),
                new MediaType("text", "plain", StandardCharsets.UTF_8));
    }

    @GetMapping("/ausschreibung.docx")
    ResponseEntity<byte[]> word(@PathVariable long turnierId) {
        return datei(ausschreibung.word(turnierId), ausschreibung.dateiname(turnierId, ".docx"), DOCX);
    }

    private static ResponseEntity<byte[]> datei(byte[] inhalt, String name, MediaType typ) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(name, StandardCharsets.UTF_8).build().toString()).contentType(typ).body(inhalt);
    }
}
