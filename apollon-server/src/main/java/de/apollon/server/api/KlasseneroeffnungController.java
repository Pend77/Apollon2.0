package de.apollon.server.api;

import de.apollon.server.teilnehmer.KlasseneroeffnungService;
import de.apollon.server.teilnehmer.KlasseneroeffnungService.Uebersicht;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Klasseneröffnung in Wizard 3 (07 Aufgabe B5, DBSV WKO 1.11.2). */
@RestController
@RequestMapping("/api/turnier/{turnierId}/eroeffnung")
class KlasseneroeffnungController {

    private final KlasseneroeffnungService service;

    KlasseneroeffnungController(KlasseneroeffnungService service) {
        this.service = service;
    }

    record Mindestzahlen(Integer mindestens, Integer mindestensJugend) {
    }

    record Bestaetigung(int klasseNummer) {
    }

    @GetMapping
    Uebersicht uebersicht(@PathVariable long turnierId) {
        return service.uebersicht(turnierId);
    }

    @PutMapping("/mindestzahlen")
    Uebersicht mindestzahlen(@PathVariable long turnierId, @RequestBody Mindestzahlen m) {
        return service.mindestzahlen(turnierId, m.mindestens(), m.mindestensJugend());
    }

    record WildcardAnfrage(int klasseNummer, long teilnehmer) {
    }

    /** Einer der zwei Besten startet in der höheren Klasse (WKO 1.11.2, 13 B4). */
    @PostMapping("/wildcard")
    Uebersicht wildcard(@PathVariable long turnierId, @RequestBody WildcardAnfrage a) {
        return service.wildcard(turnierId, a.klasseNummer(), a.teilnehmer());
    }

    @PostMapping("/bestaetigen")
    Uebersicht bestaetigen(@PathVariable long turnierId, @RequestBody Bestaetigung b) {
        return service.bestaetigen(turnierId, b.klasseNummer());
    }
}
