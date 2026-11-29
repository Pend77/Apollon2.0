package de.apollon.server.api;

import de.apollon.server.planung.ScheibenplanService;
import de.apollon.server.planung.ScheibenplanService.Plan;
import de.apollon.server.planung.ScheibenplanService.Verteilung;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Wizard 3 "Scheibenplan". */
@RestController
@RequestMapping("/api/turnier/{turnierId}/scheibenplan")
class ScheibenplanController {

    private final ScheibenplanService service;

    ScheibenplanController(ScheibenplanService service) {
        this.service = service;
    }

    record ErstellAnfrage(Integer durchgang, Integer proScheibe, Verteilung verteilung, Long zufallsSamen) {
    }

    record SetzAnfrage(long teilnehmerId, Integer scheibe, Character position) {
    }

    @GetMapping
    Plan plan(@PathVariable long turnierId) {
        return service.plan(turnierId);
    }

    @PostMapping("/erstellen")
    Plan erstellen(@PathVariable long turnierId, @RequestBody ErstellAnfrage a) {
        return service.erstellen(turnierId, a.durchgang(), a.proScheibe() == null ? 4 : a.proScheibe(),
                a.verteilung() == null ? Verteilung.AUSLOSEN : a.verteilung(), a.zufallsSamen());
    }

    @PostMapping("/setzen")
    Plan setzen(@PathVariable long turnierId, @RequestBody SetzAnfrage a) {
        return service.setzen(turnierId, a.teilnehmerId(), a.scheibe(), a.position());
    }
}
