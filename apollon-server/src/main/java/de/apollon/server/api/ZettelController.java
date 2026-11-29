package de.apollon.server.api;

import de.apollon.server.ergebnis.ZettelService;
import de.apollon.server.ergebnis.ZettelService.BlattDaten;
import de.apollon.server.ergebnis.ZettelService.Eintrag;
import de.apollon.server.ergebnis.ZettelService.Gilt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Zettelkontrolle am Laptop (Wizard 5). Pfade: Startgruppe, Scheibe, Durchgang. */
@RestController
@RequestMapping("/api/turnier/{turnierId}/zettel")
class ZettelController {

    private final ZettelService service;

    ZettelController(ZettelService service) {
        this.service = service;
    }

    record SpeicherAnfrage(List<Eintrag> eintraege, String von) {
    }

    record Entscheidung(long teilnehmerId, int durchgang, Gilt gilt, String von) {
    }

    @GetMapping
    ZettelService.Uebersicht uebersicht(@PathVariable long turnierId) {
        return service.uebersicht(turnierId);
    }

    @GetMapping("/{startgruppe}/{scheibe}/{durchgang}")
    BlattDaten blatt(@PathVariable long turnierId, @PathVariable int startgruppe, @PathVariable int scheibe, @PathVariable int durchgang) {
        return service.blatt(turnierId, startgruppe, scheibe, durchgang);
    }

    @PutMapping("/{startgruppe}/{scheibe}/{durchgang}")
    BlattDaten speichern(@PathVariable long turnierId, @PathVariable int startgruppe, @PathVariable int scheibe,
                         @PathVariable int durchgang, @RequestBody SpeicherAnfrage a) {
        return service.speichern(turnierId, startgruppe, scheibe, durchgang, a.eintraege(), von(a.von()));
    }

    @PostMapping("/entscheiden")
    BlattDaten entscheiden(@PathVariable long turnierId, @RequestBody Entscheidung a) {
        return service.entscheiden(turnierId, a.teilnehmerId(), a.durchgang(), a.gilt(), von(a.von()));
    }

    private static String von(String v) {
        return v == null || v.isBlank() ? "Wettkampfbüro" : v;
    }
}
