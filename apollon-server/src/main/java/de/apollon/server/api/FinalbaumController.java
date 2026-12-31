package de.apollon.server.api;

import de.apollon.server.finale.FinalbaumService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Öffentlicher Finalbaum (07 D4), nur lesend und aus dem WLAN erreichbar. */
@RestController
@RequestMapping("/api/turnier/{turnierId}/finalbaum")
class FinalbaumController {

    private final FinalbaumService service;

    FinalbaumController(FinalbaumService service) {
        this.service = service;
    }

    @GetMapping
    FinalbaumService.Finalbaum finalbaum(@PathVariable long turnierId, @RequestParam(required = false) Integer durchgang) {
        return service.finalbaum(turnierId, durchgang);
    }
}
