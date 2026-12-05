package de.apollon.server.api;

import de.apollon.server.protokoll.AenderungService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Änderungsprotokoll und Aushang (07_Neue_Anforderungen A2). Nur Lesen und Aushang melden.
 * Es gibt bewusst keinen Weg, Einträge zu ändern oder zu löschen.
 */
@RestController
@RequestMapping("/api/turnier/{turnierId}")
class AenderungController {

    private final AenderungService service;
    private final de.apollon.server.abschluss.ErgebnisService ergebnisse;

    AenderungController(AenderungService service, de.apollon.server.abschluss.ErgebnisService ergebnisse) {
        this.service = service;
        this.ergebnisse = ergebnisse;
    }

    /** Alle Einträge mit dem Ergebnis der Prüfkette. Gefiltert wird in der Oberfläche. */
    @GetMapping("/aenderungen")
    AenderungService.Protokoll aenderungen(@PathVariable long turnierId) {
        return service.protokoll(turnierId);
    }

    /**
     * "Wird diese Liste ausgehängt?" Ja. Ohne Startgruppe gilt es für die Gesamtliste. Der Aushang merkt sich, ob die
     * Liste amtlich war. Nur dann beginnt die Einspruchsfrist vor Stechen und Finale (07 D1, 04_Offene_Fragen Nr. 39).
     */
    @PostMapping("/aushang")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void aushang(@PathVariable long turnierId, @RequestParam(required = false) Integer durchgang) {
        service.aushang(turnierId, durchgang, ergebnisse.ergebnisse(turnierId, durchgang).amtlich());
    }
}
