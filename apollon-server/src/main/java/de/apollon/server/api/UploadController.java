package de.apollon.server.api;

import de.apollon.server.upload.UploadService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Ergebnisse ins Internet stellen (14 M16). Nur vom Laptop, die Seite schickt dieselbe HTML-Datei wie „HTML-Datei speichern“. */
@RestController
@RequestMapping("/api/upload")
class UploadController {

    record Datei(String name, String html) {
    }

    private final UploadService service;

    UploadController(UploadService service) {
        this.service = service;
    }

    @GetMapping
    UploadService.Einstellung lesen() {
        return service.einstellung();
    }

    @PutMapping
    UploadService.Einstellung speichern(@RequestBody UploadService.Aenderung a) {
        return service.speichern(a);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void loeschen() {
        service.loeschen();
    }

    @PostMapping("/test")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void testen() {
        service.testen();
    }

    @PostMapping("/ergebnisse")
    UploadService.Ergebnis hochladen(@RequestBody Datei d) {
        return service.hochladen(d.name(), d.html());
    }
}
