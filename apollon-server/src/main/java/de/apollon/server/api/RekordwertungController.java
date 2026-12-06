package de.apollon.server.api;

import de.apollon.server.rekord.RekordpruefungService;
import de.apollon.server.rekord.RekordpruefungService.Angabe;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Welche Rekorde in einem Turnier zählen (07 Aufgabe F2), für die Anzeige in Station 1. */
@RestController
@RequestMapping("/api/turnier/{turnierId}/rekordwertung")
class RekordwertungController {

    private final RekordpruefungService service;

    RekordwertungController(RekordpruefungService service) {
        this.service = service;
    }

    /** @param beschreibung z. B. „LR Westfalen, KR Kreis Hamm (Gleichstand zählt)“ */
    record Rekordwertung(List<Angabe> angaben, String beschreibung) {
    }

    @GetMapping
    Rekordwertung lesen(@PathVariable long turnierId) {
        List<Angabe> a = service.angaben(turnierId);
        return new Rekordwertung(a, RekordpruefungService.beschreibung(a));
    }
}
