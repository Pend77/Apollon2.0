package de.apollon.server.api;

import de.apollon.server.finale.FinalpfeilService;
import de.apollon.server.finale.FinalpfeilService.Eingabe;
import de.apollon.server.finale.FinalpfeilService.MatchEingabe;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Eingabe eines Finalmatches auf dem Tablet (07 D3), erreichbar über den QR-Code auf dem Finalzettel (D5).
 * Aus dem WLAN erlaubt (Zugriffsschutz).
 */
@RestController
@RequestMapping("/api/turnier/{turnierId}/eingabe/finale/{matchId}")
class FinalEingabeController {

    private final FinalpfeilService service;

    FinalEingabeController(FinalpfeilService service) {
        this.service = service;
    }

    @GetMapping
    MatchEingabe lesen(@PathVariable long turnierId, @PathVariable long matchId) {
        return service.tablet(turnierId, matchId);
    }

    @PutMapping
    MatchEingabe speichern(@PathVariable long turnierId, @PathVariable long matchId, @RequestBody Eingabe e) {
        return service.tabletSpeichern(turnierId, matchId, e);
    }
}
