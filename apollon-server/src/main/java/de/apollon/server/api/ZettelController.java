package de.apollon.server.api;

import de.apollon.server.ergebnis.ZettelService;
import de.apollon.server.ergebnis.ZettelService.BlattDaten;
import de.apollon.server.ergebnis.ZettelService.Eintrag;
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

    record UnterschriftAnfrage(List<ZettelService.Unterschrift> unterschriften, String von) {
    }

    /** @param ja beim Beanstanden: true festhalten, false zurücknehmen */
    record ZeilenAnfrage(long teilnehmerId, int durchgang, Boolean ja, String von) {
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

    /** Unterschriften auf schon erfassten Zetteln abhaken (07 D1 Punkt 3). */
    @PutMapping("/{startgruppe}/{scheibe}/{durchgang}/unterschriften")
    BlattDaten unterschriften(@PathVariable long turnierId, @PathVariable int startgruppe, @PathVariable int scheibe,
                              @PathVariable int durchgang, @RequestBody UnterschriftAnfrage a) {
        return service.unterschriften(turnierId, startgruppe, scheibe, durchgang, a.unterschriften(), von(a.von()));
    }

    /** „Zettel neu erfassen“ statt „Tablet gilt“ (07 D1 Punkt 1). */
    @PostMapping("/neu-erfassen")
    BlattDaten neuErfassen(@PathVariable long turnierId, @RequestBody ZeilenAnfrage a) {
        return service.neuErfassen(turnierId, a.teilnehmerId(), a.durchgang(), von(a.von()));
    }

    /** „Zettel fehlt oder ist nicht unterschrieben“ festhalten oder zurücknehmen (04_Offene_Fragen Nr. 37). */
    @PostMapping("/beanstanden")
    BlattDaten beanstanden(@PathVariable long turnierId, @RequestBody ZeilenAnfrage a) {
        return service.beanstanden(turnierId, a.teilnehmerId(), a.durchgang(), a.ja() == null || a.ja(), von(a.von()));
    }

    private static String von(String v) {
        return v == null || v.isBlank() ? "Wettkampfbüro" : v;
    }
}
