package de.apollon.server.api;

import de.apollon.server.ki.Anbieter;
import de.apollon.server.ki.KiDienst;
import de.apollon.server.ki.KiEinstellungen;
import de.apollon.server.ki.KiStatus;
import de.apollon.server.ki.Verbindungstest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * KI als optionaler Zusatz (07 Aufgabe I1): Status beim Öffnen einer Seite mit KI-Knöpfen und die Einstellungen.
 * Nur am Laptop, wie alles außerhalb der Liste WLAN.
 */
@RestController
@RequestMapping("/api/ki")
class KiController {

    private final KiDienst ki;
    private final KiEinstellungen einstellungen;

    KiController(KiDienst ki, KiEinstellungen einstellungen) {
        this.ki = ki;
        this.einstellungen = einstellungen;
    }

    /** @param neu true = die KI sofort fragen, nicht den gemerkten Status nehmen (nach „Speichern und prüfen“) */
    @GetMapping("/status")
    KiStatus status(@RequestParam(defaultValue = "false") boolean neu) {
        return ki.status(neu);
    }

    /** „Verbindung testen“ in den Einstellungen (11 Aufgabe L4 Punkt 5). Kostet beim Anbieter einen sehr kleinen Betrag. */
    @PostMapping("/test")
    Verbindungstest testen() {
        return ki.verbindungTesten();
    }

    @GetMapping("/einstellung")
    KiEinstellungen.Anzeige einstellung() {
        return einstellungen.anzeige();
    }

    /**
     * Speichert die Angaben eines Anbieters und wählt ihn aus (11 L5 Punkt 3). Schlüssel null = bleibt, leer = löschen.
     * Wechseln löscht keinen Schlüssel.
     */
    @PutMapping("/einstellung")
    KiEinstellungen.Anzeige speichern(@RequestBody KiEinstellungen.Aenderung a) {
        return einstellungen.speichern(a);
    }

    /** Modelle beim Anbieter abgefragt (11 L5 Punkt 4), leer ohne Schlüssel oder Antwort. Das freie Feld bleibt. */
    @GetMapping("/modelle")
    java.util.List<String> modelle(@RequestParam(required = false) Anbieter anbieter) {
        return ki.modelle(anbieter);
    }
}
