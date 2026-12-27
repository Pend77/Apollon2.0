package de.apollon.server.api;

import de.apollon.server.teilnehmer.KlassenaufstiegService;
import de.apollon.server.teilnehmer.KlassenaufstiegService.Vorschau;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Klasse unter der Mindestzahl: alle in die nächsthöhere Klasse setzen (W2, 04 Nr. 63). */
@RestController
@RequestMapping("/api/turnier/{turnierId}/klassen/{klasseNummer}/aufstieg")
class KlassenaufstiegController {

    private final KlassenaufstiegService service;

    KlassenaufstiegController(KlassenaufstiegService service) {
        this.service = service;
    }

    /** @param wechsel Teilnehmer zu Nummer der neuen Klasse, wie in der Vorschau gezeigt */
    record Bestaetigung(Map<Long, Integer> wechsel) {
    }

    @GetMapping
    Vorschau vorschau(@PathVariable long turnierId, @PathVariable int klasseNummer) {
        return service.vorschau(turnierId, klasseNummer);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void bestaetigen(@PathVariable long turnierId, @PathVariable int klasseNummer, @RequestBody Bestaetigung b) {
        service.bestaetigen(turnierId, klasseNummer, b.wechsel() == null ? Map.of() : b.wechsel());
    }
}
