package de.apollon.server.api;

import de.apollon.server.teilnehmer.VorjahrService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Teilnehmer des Vorjahres als Vorschlag in W2 (07 Aufgabe G1 Punkt 4). */
@RestController
@RequestMapping("/api/turnier/{turnierId}/vorjahr")
class VorjahrController {

    private final VorjahrService service;

    VorjahrController(VorjahrService service) {
        this.service = service;
    }

    @GetMapping
    VorjahrService.Vorschlag vorschlag(@PathVariable long turnierId) {
        return service.vorschlag(turnierId);
    }

    record Meldung(List<VorjahrService.Wahl> schuetzen) {
    }

    @PostMapping("/melden")
    List<VorjahrService.Ergebnis> melden(@PathVariable long turnierId, @RequestBody Meldung m) {
        return service.melden(turnierId, m == null ? null : m.schuetzen());
    }
}
