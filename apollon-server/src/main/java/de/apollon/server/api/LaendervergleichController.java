package de.apollon.server.api;

import de.apollon.server.abschluss.LaendervergleichService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Ländervergleich in Station 8 (14 M16). Als PDF über {@link PdfController}. */
@RestController
class LaendervergleichController {

    private final LaendervergleichService service;

    LaendervergleichController(LaendervergleichService service) {
        this.service = service;
    }

    @GetMapping("/api/turnier/{turnierId}/laendervergleich")
    LaendervergleichService.Daten daten(@PathVariable long turnierId, @RequestParam(required = false) Integer anzahl) {
        return service.daten(turnierId, anzahl);
    }
}
