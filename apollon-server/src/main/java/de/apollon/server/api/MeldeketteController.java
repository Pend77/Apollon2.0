package de.apollon.server.api;

import de.apollon.server.abschluss.MeldeklasseService;
import de.apollon.server.teilnehmer.MeldeketteService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Meldekette (14 Aufgabe M9): Meldungen von unten in W2, Klasse der nächsten Meisterschaft in W8. */
@RestController
@RequestMapping("/api/turnier/{turnierId}")
class MeldeketteController {

    private final MeldeketteService meldungen;
    private final MeldeklasseService klassen;

    MeldeketteController(MeldeketteService meldungen, MeldeklasseService klassen) {
        this.meldungen = meldungen;
        this.klassen = klassen;
    }

    record SportjahrAnfrage(Integer sportjahr) {
    }

    record KlasseAnfrage(String als) {
    }

    @GetMapping("/meldungen")
    MeldeketteService.Uebersicht uebersicht(@PathVariable long turnierId) {
        return meldungen.uebersicht(turnierId);
    }

    /** Zeigt nur, was passieren würde. */
    @PostMapping("/meldungen/pruefen")
    MeldeketteService.Vorschau pruefen(@PathVariable long turnierId, @RequestParam("datei") MultipartFile datei,
                                       @RequestParam(required = false) String herkunft,
                                       @RequestParam(defaultValue = "false") boolean zweistellig) throws IOException {
        return meldungen.pruefen(turnierId, datei.getBytes(), datei.getOriginalFilename(), herkunft, zweistellig);
    }

    @PostMapping("/meldungen")
    MeldeketteService.Uebersicht uebernehmen(@PathVariable long turnierId, @RequestParam("datei") MultipartFile datei,
                                             @RequestParam String herkunft, @RequestParam(defaultValue = "false") boolean zweistellig,
                                             @RequestParam(required = false) List<String> wahl, @RequestParam String kennung) throws IOException {
        return meldungen.uebernehmen(turnierId, datei.getBytes(), datei.getOriginalFilename(), herkunft, zweistellig,
                wahl == null ? List.of() : wahl, kennung);
    }

    @DeleteMapping("/meldungen/{herkunft}")
    MeldeketteService.Uebersicht entfernen(@PathVariable long turnierId, @PathVariable long herkunft) {
        return meldungen.entfernen(turnierId, herkunft);
    }

    @GetMapping("/meldeklassen")
    MeldeklasseService.Einstellung meldeklassen(@PathVariable long turnierId) {
        return klassen.einstellung(turnierId);
    }

    @PutMapping("/meldeklassen")
    MeldeklasseService.Einstellung sportjahr(@PathVariable long turnierId, @RequestBody SportjahrAnfrage a) {
        return klassen.sportjahrSetzen(turnierId, a.sportjahr());
    }

    @PutMapping("/meldeklassen/{nummer}")
    MeldeklasseService.Einstellung klasse(@PathVariable long turnierId, @PathVariable int nummer, @RequestBody KlasseAnfrage a) {
        return klassen.klasseSetzen(turnierId, nummer, a.als());
    }
}
