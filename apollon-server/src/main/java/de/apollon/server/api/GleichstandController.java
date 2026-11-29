package de.apollon.server.api;

import de.apollon.server.gleichstand.GleichstandService;
import de.apollon.server.gleichstand.GleichstandService.Uebersicht;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Wizard 6 "Gleichstände klären". */
@RestController
@RequestMapping("/api/turnier/{turnierId}/gleichstaende")
class GleichstandController {

    private final GleichstandService service;

    GleichstandController(GleichstandService service) {
        this.service = service;
    }

    record StechAnfrage(int klasse, List<Long> reihenfolge) {
    }

    @GetMapping
    Uebersicht uebersicht(@PathVariable long turnierId) {
        return service.uebersicht(turnierId);
    }

    @PostMapping("/stechen")
    Uebersicht stechen(@PathVariable long turnierId, @RequestBody StechAnfrage a) {
        return service.stechen(turnierId, a.klasse(), a.reihenfolge());
    }

    @PostMapping("/losen")
    Uebersicht losen(@PathVariable long turnierId, @RequestParam int klasse,
                     @RequestParam(defaultValue = "false") boolean wiederholen) {
        return service.losen(turnierId, klasse, wiederholen);
    }

    @PostMapping("/vereinsmannschaften")
    Uebersicht vereinsmannschaften(@PathVariable long turnierId) {
        return service.vereinsmannschaftenBilden(turnierId);
    }
}
