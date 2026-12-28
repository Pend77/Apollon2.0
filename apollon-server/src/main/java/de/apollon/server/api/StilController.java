package de.apollon.server.api;

import de.apollon.server.stil.Stil;
import de.apollon.server.stil.StilService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Eigener Stil (22 N1). Ändern nur am Laptop, {@code /stil.css} liegt außerhalb von {@code /api/} und ist für alle Geräte lesbar. */
@RestController
class StilController {

    private final StilService service;

    StilController(StilService service) {
        this.service = service;
    }

    /** Nur Token, eingebunden in index.html. Ohne Zwischenspeicher, damit das nächste Laden den neuen Stil zeigt. */
    @GetMapping(value = "/stil.css", produces = "text/css;charset=UTF-8")
    ResponseEntity<String> css() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.css());
    }

    @GetMapping("/api/stil")
    StilService.Angebot angebot() {
        return service.angebot();
    }

    /** Während der Auswahl: Was liest sich schlecht, und wie sieht die Vorschau aus? Speichert nichts. */
    @PostMapping("/api/stil/pruefen")
    StilService.Pruefung pruefen(@RequestBody Stil stil) {
        return service.pruefen(stil);
    }

    @PutMapping("/api/stil")
    Stil speichern(@RequestBody Stil stil) {
        return service.speichern(stil);
    }
}
