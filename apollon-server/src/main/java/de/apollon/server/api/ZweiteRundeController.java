package de.apollon.server.api;

import de.apollon.server.turnier.ZweiteRundeService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Zweite Runde an einem weiteren Tag, angelegt in Station 8 (14 M20). */
@RestController
@RequestMapping("/api/turnier/{turnierId}/zweite-runde")
class ZweiteRundeController {

    record Anfrage(String name, LocalDate datum) {
    }

    private final ZweiteRundeService service;

    ZweiteRundeController(ZweiteRundeService service) {
        this.service = service;
    }

    @GetMapping
    ZweiteRundeService.Lage lage(@PathVariable long turnierId) {
        return service.lage(turnierId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ZweiteRundeService.Angelegt anlegen(@PathVariable long turnierId, @RequestBody Anfrage a) {
        return service.anlegen(turnierId, a.name(), a.datum());
    }
}
