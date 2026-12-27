package de.apollon.server.api;

import de.apollon.domain.ablauf.Ablaufleiste;
import de.apollon.domain.ablauf.Ablaufleiste.Fortschritt;
import de.apollon.domain.ablauf.Station;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.apollon.server.ablauf.FortschrittService;

import java.util.List;
import java.util.Map;

/** Ein angelegtes Turnier mit seiner Ablaufleiste (Startseite eines Turniers). */
@RestController
@RequestMapping("/api/turnier")
class TurnierController {

    private final TurnierRepository turniere;
    private final FortschrittService fortschrittService;

    private final de.apollon.server.turnier.TurnierAenderungService aenderung;

    TurnierController(TurnierRepository turniere, FortschrittService fortschrittService,
                      de.apollon.server.turnier.TurnierAenderungService aenderung) {
        this.aenderung = aenderung;
        this.turniere = turniere;
        this.fortschrittService = fortschrittService;
    }

    record StationDaten(int nummer, String station, String titel, Ablaufleiste.Ampel ampel) {
    }

    record NaechsterSchritt(int nummer, String text) {
    }

    record Ablauf(TurnierDaten turnier, List<StationDaten> stationen, NaechsterSchritt naechster) {
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    TurnierDaten turnier(@PathVariable long id) {
        return TurnierDaten.von(laden(id));
    }

    @GetMapping("/{id}/ablauf")
    @Transactional(readOnly = true)
    Ablauf ablauf(@PathVariable long id) {
        Turnier t = laden(id);
        Ablaufleiste a = Ablaufleiste.berechne(t.runde().finaleMoeglich(), t.isFinale(), fortschritt(t));
        return new Ablauf(TurnierDaten.von(t),
                a.stationen().stream().map(e -> new StationDaten(e.station().nummer(), e.station().name(),
                        e.station().titel(), e.ampel())).toList(),
                a.naechste().map(s -> new NaechsterSchritt(s.nummer(), s.naechsterSchritt())).orElse(null));
    }

    /** Stand für W1 im Änderungsmodus mit den Gründen, was nicht mehr geht (14 M3). */
    @GetMapping("/{id}/einstellungen")
    de.apollon.server.turnier.TurnierAenderungService.Einstellungen einstellungen(@PathVariable long id) {
        return aenderung.einstellungen(id);
    }

    /** Zeigt vor dem Speichern, was sich ändert und wer die Klasse wechselt. */
    @org.springframework.web.bind.annotation.PostMapping("/{id}/einstellungen/vorschau")
    de.apollon.server.turnier.TurnierAenderungService.Ergebnis vorschau(@PathVariable long id,
            @org.springframework.web.bind.annotation.RequestBody de.apollon.server.turnier.TurnierAenderungService.Wunsch w) {
        return aenderung.aendern(id, w, true);
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}/einstellungen")
    de.apollon.server.turnier.TurnierAenderungService.Ergebnis aendern(@PathVariable long id,
            @org.springframework.web.bind.annotation.RequestBody de.apollon.server.turnier.TurnierAenderungService.Wunsch w) {
        return aenderung.aendern(id, w, false);
    }

    private Map<Station, Fortschritt> fortschritt(Turnier t) {
        return fortschrittService.fortschritt(t);
    }

    private Turnier laden(long id) {
        return turniere.findById(id).orElseThrow(() -> new NichtGefunden("Dieses Turnier gibt es nicht."));
    }
}
