package de.apollon.server.api;

import de.apollon.server.rekord.RekordUebernahmeService;
import de.apollon.server.rekord.RekordUebernahmeService.Uebersicht;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Neue Rekorde eines Turniers in W8 und ihre Übernahme in den Stamm (07 Aufgabe F3). */
@RestController
@RequestMapping("/api/turnier/{turnierId}/neue-rekorde")
class RekordUebernahmeController {

    private final RekordUebernahmeService service;

    RekordUebernahmeController(RekordUebernahmeService service) {
        this.service = service;
    }

    record Auswahl(List<String> kennungen) {
    }

    @GetMapping
    Uebersicht lesen(@PathVariable long turnierId) {
        return service.uebersicht(turnierId);
    }

    /** Ein übernommener Rekord, der nicht mehr zu den Ergebnissen passt (13 B6). */
    @org.springframework.web.bind.annotation.DeleteMapping("/{rekordId}")
    Uebersicht zuruecknehmen(@PathVariable long turnierId, @PathVariable long rekordId) {
        return service.zuruecknehmen(turnierId, rekordId);
    }

    @PostMapping("/uebernehmen")
    Uebersicht uebernehmen(@PathVariable long turnierId, @RequestBody Auswahl a) {
        return service.uebernehmen(turnierId, a == null ? null : a.kennungen());
    }
}
