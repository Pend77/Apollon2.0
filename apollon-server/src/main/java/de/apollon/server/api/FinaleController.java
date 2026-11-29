package de.apollon.server.api;

import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.server.finale.FinaleService;
import de.apollon.server.finale.FinaleService.KlassenFinale;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Wizard 7 "Finale". */
@RestController
@RequestMapping("/api/turnier/{turnierId}/finale")
class FinaleController {

    private final FinaleService service;

    FinaleController(FinaleService service) {
        this.service = service;
    }

    record PassenAnfrage(List<Integer> passenA, List<Integer> passenB, Seite stechenSieger, int version) {
    }

    @GetMapping
    List<KlassenFinale> uebersicht(@PathVariable long turnierId) {
        return service.uebersicht(turnierId);
    }

    @PostMapping("/{klasse}/erstellen")
    List<KlassenFinale> erstellen(@PathVariable long turnierId, @PathVariable int klasse) {
        return service.erstellen(turnierId, klasse);
    }

    @PutMapping("/match/{matchId}")
    List<KlassenFinale> passen(@PathVariable long turnierId, @PathVariable long matchId, @RequestBody PassenAnfrage a) {
        return service.passen(turnierId, matchId, a.passenA() == null ? List.of() : a.passenA(),
                a.passenB() == null ? List.of() : a.passenB(), a.stechenSieger(), a.version());
    }
}
