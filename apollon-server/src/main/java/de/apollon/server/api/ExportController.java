package de.apollon.server.api;

import de.apollon.domain.export.ExportVorlage;
import de.apollon.domain.export.ExportVorlage.Dateiart;
import de.apollon.domain.export.ExportVorlage.Zeilenart;
import de.apollon.server.export.ExportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/** Export mit eigenen Spalten (14 M12). Nur vom Laptop, die Dateien enthalten Geburtsdaten und Passnummern. */
@RestController
class ExportController {

    private final ExportService service;

    ExportController(ExportService service) {
        this.service = service;
    }

    @GetMapping("/api/export")
    ExportService.Uebersicht uebersicht() {
        return service.uebersicht();
    }

    /** Gibt es den Namen schon, kommt 409 mit {@code ersetzen}. */
    @PostMapping("/api/export")
    ExportService.Eintrag speichern(@RequestBody ExportVorlage vorlage, @RequestParam(defaultValue = "false") boolean ersetzen) {
        return service.speichern(vorlage, ersetzen);
    }

    @DeleteMapping("/api/export/{schluessel}")
    void loeschen(@PathVariable String schluessel) {
        service.loeschen(schluessel);
    }

    @PostMapping("/api/export/beispiel")
    ExportService.Beispiel beispiel(@RequestPart("datei") MultipartFile datei, @RequestParam Zeilenart zeilen) throws java.io.IOException {
        return service.beispiel(datei.getBytes(), datei.getOriginalFilename(), zeilen);
    }

    @PostMapping("/api/turnier/{turnierId}/export/vorschau")
    ExportService.Vorschau vorschau(@PathVariable long turnierId, @RequestBody ExportVorlage vorlage) {
        return service.vorschau(turnierId, vorlage);
    }

    /** @param art ohne Angabe wie in der Vorlage */
    @GetMapping("/api/turnier/{turnierId}/export/{schluessel}")
    ResponseEntity<byte[]> datei(@PathVariable long turnierId, @PathVariable String schluessel, @RequestParam(required = false) Dateiart art) {
        ExportService.Datei d = service.datei(turnierId, schluessel, art);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(d.name(), StandardCharsets.UTF_8).build().toString())
                .contentType(d.art() == Dateiart.EXCEL ? MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        : new MediaType("text", "csv", Charset.forName(d.zeichensatz())))
                .body(d.inhalt());
    }
}
