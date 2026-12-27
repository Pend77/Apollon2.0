package de.apollon.server.api;

import de.apollon.server.logo.LogoService;
import de.apollon.server.logo.Logobild;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

/** Logos und Wappen (14 M13). Pflege nur am Laptop, das Logo eines Turniers holt auch der Monitor im WLAN. */
@RestController
class LogoController {

    record Angaben(String name, LogoService.Art art) {
    }

    private final LogoService service;

    LogoController(LogoService service) {
        this.service = service;
    }

    @GetMapping("/api/logos")
    List<LogoService.Logo> liste() {
        return service.liste();
    }

    @PostMapping("/api/logos")
    LogoService.Logo hochladen(@RequestPart("datei") MultipartFile datei, @RequestParam String name, @RequestParam LogoService.Art art)
            throws java.io.IOException {
        return service.hochladen(datei.getBytes(), name, art);
    }

    @PutMapping("/api/logos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void aendern(@PathVariable long id, @RequestBody Angaben a) {
        service.aendern(id, a.name(), a.art());
    }

    @DeleteMapping("/api/logos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void loeschen(@PathVariable long id) {
        service.loeschen(id);
    }

    @GetMapping("/api/logos/{id}/bild")
    ResponseEntity<byte[]> bild(@PathVariable long id) {
        return antwort(service.bild(id));
    }

    /** 204, wenn das Turnier kein Logo hat. Die Oberfläche zeigt dann nichts. */
    @GetMapping("/api/turnier/{turnierId}/logo")
    ResponseEntity<byte[]> turnierlogo(@PathVariable long turnierId) {
        return antwort(service.fuerTurnier(turnierId));
    }

    private static ResponseEntity<byte[]> antwort(Optional<Logobild> b) {
        return b.map(x -> ResponseEntity.ok().cacheControl(CacheControl.noCache()).header("X-Content-Type-Options", "nosniff")
                        .contentType(MediaType.parseMediaType(x.mediatyp())).body(x.daten()))
                .orElseGet(() -> ResponseEntity.noContent().cacheControl(CacheControl.noCache()).build());
    }
}
