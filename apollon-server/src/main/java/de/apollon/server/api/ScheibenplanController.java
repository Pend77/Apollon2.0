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

    record StartzeitAnfrage(java.time.LocalDate datum, java.time.LocalTime uhrzeit) {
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

    /** „Wann geht es los?“ (07 C1) */
    @org.springframework.web.bind.annotation.PutMapping("/startgruppe/{startgruppe}/startzeit")
    Plan startzeit(@PathVariable long turnierId, @PathVariable int startgruppe, @RequestBody StartzeitAnfrage a) {
        return service.startzeit(turnierId, startgruppe, a.datum(), a.uhrzeit());
    }

    record PflockAnfrage(de.apollon.domain.regelwerk.Pflock pflock) {
    }

    /** Pflock einer Klasse, für die das Regelwerk keinen nennt (04 Nr. 68). */
    @org.springframework.web.bind.annotation.PutMapping("/klassen/{klasse}/pflock")
    Plan pflock(@PathVariable long turnierId, @PathVariable int klasse, @RequestBody PflockAnfrage a) {
        return service.pflock(turnierId, klasse, a.pflock());
    }

    @PostMapping("/setzen")
    Plan setzen(@PathVariable long turnierId, @RequestBody SetzAnfrage a) {
        return service.setzen(turnierId, a.teilnehmerId(), a.scheibe(), a.position());
    }

    /** „Scheibenplan neu sortieren“ (09 K6): die Scheiben einer Startgruppe zur Schießleitung hin neu nummerieren. */
    @PostMapping("/startgruppe/{startgruppe}/sortieren")
    Plan sortieren(@PathVariable long turnierId, @PathVariable int startgruppe) {
        return service.sortieren(turnierId, startgruppe);
    }
}
