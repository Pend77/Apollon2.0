package de.apollon.server.api;

import de.apollon.server.ergebnis.EingabeService;
import de.apollon.server.ergebnis.EingabeService.Eintrag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Wizard 5 "Turniertag": Eingabe auf Tablets und Handys. */
@RestController
@RequestMapping("/api/turnier/{turnierId}/eingabe")
class EingabeController {

    private final EingabeService service;

    EingabeController(EingabeService service) {
        this.service = service;
    }

    record SpeicherAnfrage(int distanz, List<Eintrag> eintraege, String geraet, boolean nurRinge) {
    }

    @GetMapping
    EingabeService.Uebersicht uebersicht(@PathVariable long turnierId) {
        return service.uebersicht(turnierId);
    }

    @GetMapping("/{durchgang}/{scheibe}")
    EingabeService.ScheibeDaten scheibe(@PathVariable long turnierId, @PathVariable int durchgang, @PathVariable int scheibe) {
        return service.scheibe(turnierId, durchgang, scheibe);
    }

    @PutMapping("/{durchgang}/{scheibe}")
    EingabeService.ScheibeDaten speichern(@PathVariable long turnierId, @PathVariable int durchgang, @PathVariable int scheibe,
                                          @RequestBody SpeicherAnfrage a) {
        return service.speichern(turnierId, durchgang, scheibe, a.distanz(), a.eintraege(),
                a.geraet() == null || a.geraet().isBlank() ? "unbekannt" : a.geraet(), a.nurRinge());
    }

    /** Summen eines Schützen beim Tippen prüfen (07 B3), nach seiner Rundenvorgabe. */
    record PruefAnfrage(long teilnehmerId, int distanz, Integer ringe, Integer zaehler1, Integer zaehler2,
                        Integer zaehler3, boolean nurRinge) {
    }

    record PruefAntwort(boolean gueltig, List<String> meldungen) {
    }

    @PostMapping("/pruefen")
    PruefAntwort pruefen(@PathVariable long turnierId, @RequestBody PruefAnfrage a) {
        List<String> m = service.pruefen(turnierId, a.teilnehmerId(), a.distanz(), new Eintrag(a.teilnehmerId(),
                a.ringe(), a.zaehler1(), a.zaehler2(), null, null, a.zaehler3()), a.nurRinge());
        return new PruefAntwort(m.isEmpty(), m);
    }

    @DeleteMapping("/{durchgang}")
    Map<String, Integer> verwerfen(@PathVariable long turnierId, @PathVariable int durchgang) {
        return Map.of("geloescht", service.verwerfen(turnierId, durchgang));
    }

    @PostMapping("/umgruppieren")
    void umgruppieren(@PathVariable long turnierId, @RequestParam int durchgang, @RequestParam(defaultValue = "4") int proGruppe) {
        service.umgruppieren(turnierId, durchgang, proGruppe);
    }
}
