package de.apollon.server.api;

import de.apollon.server.vorlage.VorlageService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/** Vorlagen und „Turnier wie letztes Jahr“ (07 Aufgabe G1). */
@RestController
@RequestMapping("/api/vorlagen")
class VorlageController {

    private final VorlageService service;

    VorlageController(VorlageService service) {
        this.service = service;
    }

    /** Gespeicherte Vorlagen und die letzten Turniere für W1 Schritt 1. */
    @GetMapping
    VorlageService.Quellen quellen() {
        return service.quellen();
    }

    /** @param quelle „vorlage:3“ oder „turnier:5“ */
    @GetMapping("/vorbelegung")
    VorlageService.Vorbelegung vorbelegung(@RequestParam String quelle, @RequestParam(required = false) LocalDate datum) {
        return service.vorbelegung(quelle, datum);
    }

    record Speichern(Long turnier, String name, boolean ersetzen) {
    }

    /** „Einstellungen als Vorlage speichern“. Gibt es den Namen schon, kommt 409 mit {@code ersetzen}. */
    @PostMapping
    VorlageService.Quelle speichern(@RequestBody Speichern s) {
        if (s.turnier() == null) throw new IllegalArgumentException("Aus welchem Turnier soll die Vorlage entstehen?");
        return service.speichern(s.turnier(), s.name(), s.ersetzen());
    }

    @PostMapping("/import")
    VorlageService.Quelle importieren(@RequestPart("datei") MultipartFile datei,
                                      @RequestParam(required = false) String name,
                                      @RequestParam(defaultValue = "false") boolean ersetzen) throws java.io.IOException {
        return service.importieren(datei.getBytes(), name, ersetzen);
    }

    @GetMapping("/{id}/datei")
    ResponseEntity<byte[]> datei(@PathVariable long id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(service.dateiname(id), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(service.datei(id));
    }

    @DeleteMapping("/{id}")
    void loeschen(@PathVariable long id) {
        service.loeschen(id);
    }
}
