package de.apollon.server.api;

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

    /**
     * @param schluessel null = bleibt wie er ist, leer = löschen
     * @param workspace  Workspace-ID für Schlüssel, die für die ganze Organisation gelten, leer = keine (11 L4 Punkt 7)
     */
    record Aenderung(String schluessel, String modell, String proxy, String workspace) {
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

    @PutMapping("/einstellung")
    KiEinstellungen.Anzeige speichern(@RequestBody Aenderung a) {
        return einstellungen.speichern(a.schluessel(), a.modell(), a.proxy(), a.workspace());
    }
}
