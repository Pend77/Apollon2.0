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

    /** @param weiter die Schützen, die das Stechen gewonnen haben und ins Finale kommen */
    record StechAnfrage(int klasse, List<Long> weiter, de.apollon.domain.finale.Wettbewerb wettbewerb) {
    }

    @GetMapping
    Uebersicht uebersicht(@PathVariable long turnierId) {
        return service.uebersicht(turnierId);
    }

    @PostMapping("/stechen")
    Uebersicht stechen(@PathVariable long turnierId, @RequestBody StechAnfrage a) {
        return service.stechen(turnierId, a.klasse(), a.weiter(), a.wettbewerb());
    }

    /** @param reihenfolge alle Beteiligten einer K.O.-Runde, der Beste zuerst (DFBV 7.2, 07 B3) */
    record KoRundeAnfrage(int klasse, List<Long> reihenfolge) {
    }

    @PostMapping("/ko-runde")
    Uebersicht koRunde(@PathVariable long turnierId, @RequestBody KoRundeAnfrage a) {
        return service.koRunde(turnierId, a.klasse(), a.reihenfolge());
    }

    /** groesse: 4, 8, 16, 32, 0 = kein Finale, leer = zurück zum Vorschlag nach Teilnehmerzahl. */
    record GroessenAnfrage(int klasse, Integer groesse) {
    }

    @PostMapping("/finalgroesse")
    Uebersicht finalgroesse(@PathVariable long turnierId, @RequestBody GroessenAnfrage a) {
        return service.finalgroesse(turnierId, a.klasse(), a.groesse());
    }

    @PostMapping("/losen")
    Uebersicht losen(@PathVariable long turnierId, @RequestParam int klasse,
                     @RequestParam(defaultValue = "false") boolean wiederholen,
                     @RequestParam(defaultValue = "EINZEL") de.apollon.domain.finale.Wettbewerb wettbewerb) {
        return service.losen(turnierId, klasse, wiederholen, wettbewerb);
    }

    record FristAnfrage(Integer minuten) {
    }

    /** Einspruchsfrist vor Stechen und Finale ändern (07 D1). */
    @PostMapping("/aushangfrist")
    Uebersicht aushangfrist(@PathVariable long turnierId, @RequestBody FristAnfrage a) {
        return service.aushangfrist(turnierId, a.minuten());
    }

    /** Je Verein, Bogenart und Altersklasse die beste Frau und der beste Mann (docs/02_Wizards.md W7). */
    @PostMapping("/mixed")
    Uebersicht mixed(@PathVariable long turnierId) {
        return service.mixedBilden(turnierId);
    }

    @PostMapping("/vereinsmannschaften")
    Uebersicht vereinsmannschaften(@PathVariable long turnierId) {
        return service.vereinsmannschaftenBilden(turnierId);
    }
}
