package de.apollon.server.api;

import de.apollon.server.ki.KiDienst;
import de.apollon.server.ki.KiEinstellungen;
import de.apollon.server.ki.KiStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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

    /**
     * @param schluessel null = bleibt wie er ist, leer = löschen
     */
    record Aenderung(String schluessel, String modell, String proxy) {
    }

    @GetMapping("/status")
    KiStatus status() {
        return ki.status();
    }

    @GetMapping("/einstellung")
    KiEinstellungen.Anzeige einstellung() {
        return einstellungen.anzeige();
    }

    @PutMapping("/einstellung")
    KiEinstellungen.Anzeige speichern(@RequestBody Aenderung a) {
        return einstellungen.speichern(a.schluessel(), a.modell(), a.proxy());
    }
}
