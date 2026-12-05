package de.apollon.server.api;

import de.apollon.server.teilnehmer.LimitService;
import de.apollon.server.teilnehmer.LimitService.Uebersicht;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Limitrechner der höheren Meisterschaft in Wizard 3 Schritt 1 (04_Offene_Fragen Nr. 42, 45, 46). */
@RestController
@RequestMapping("/api/turnier/{turnierId}/limit")
class LimitController {

    private final LimitService service;

    LimitController(LimitService service) {
        this.service = service;
    }

    /**
     * @param klassen             Klassennummer zu Scheiben, null je Klasse nimmt den Vorschlag
     * @param klassenZuruecksetzen alle Klassen wieder auf den Vorschlag nach Anteil
     */
    record Planung(Integer scheiben, Integer jeScheibe, Map<Integer, Integer> klassen, Boolean klassenZuruecksetzen) {
    }

    record Bestaetigung(int klasseNummer, Integer ringe) {
    }

    @GetMapping
    Uebersicht uebersicht(@PathVariable long turnierId) {
        return service.uebersicht(turnierId);
    }

    @PutMapping
    Uebersicht planung(@PathVariable long turnierId, @RequestBody Planung p) {
        return service.planung(turnierId, p.scheiben(), p.jeScheibe(), p.klassen(), Boolean.TRUE.equals(p.klassenZuruecksetzen()));
    }

    @PostMapping("/bestaetigen")
    Uebersicht bestaetigen(@PathVariable long turnierId, @RequestBody Bestaetigung b) {
        return service.bestaetigen(turnierId, b.klasseNummer(), b.ringe());
    }
}
