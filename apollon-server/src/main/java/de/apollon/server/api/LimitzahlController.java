package de.apollon.server.api;

import de.apollon.domain.meldung.Limitliste.Spalte;
import de.apollon.server.abschluss.LimitzahlService;
import de.apollon.server.abschluss.LimitzahlService.Klassenzahl;
import de.apollon.server.abschluss.LimitzahlService.Uebernahme;
import de.apollon.server.abschluss.LimitzahlService.Vorschau;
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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** W8 „Limitzahlen der nächsten Meisterschaft“ (07 Aufgabe E2, 04_Offene_Fragen Nr. 44). */
@RestController
@RequestMapping("/api/turnier/{turnierId}/limitzahlen")
class LimitzahlController {

    private final LimitzahlService service;

    LimitzahlController(LimitzahlService service) {
        this.service = service;
    }

    record Uebernahmen(List<Uebernahme> zeilen) {
    }

    @GetMapping
    List<Klassenzahl> klassen(@PathVariable long turnierId) {
        return service.klassen(turnierId);
    }

    @PutMapping
    List<Klassenzahl> speichern(@PathVariable long turnierId, @RequestBody List<Klassenzahl> zahlen) {
        return service.speichern(turnierId, zahlen);
    }

    /**
     * Datei lesen und zuordnen, ohne zu speichern. Spalten von Hand als Index (0 = erste Spalte), ohne Angabe werden sie
     * an der Kopfzeile erkannt.
     */
    @PostMapping("/vorschau")
    Vorschau vorschau(@PathVariable long turnierId, @RequestParam("datei") MultipartFile datei,
                      @RequestParam(required = false) Integer klasse, @RequestParam(required = false) Integer kuerzel,
                      @RequestParam(required = false) Integer ringe, @RequestParam(required = false) Integer plaetze)
            throws IOException {
        Map<Spalte, Integer> spalten = new EnumMap<>(Spalte.class);
        if (klasse != null) spalten.put(Spalte.KLASSE, klasse);
        if (kuerzel != null) spalten.put(Spalte.KUERZEL, kuerzel);
        if (ringe != null) spalten.put(Spalte.RINGE, ringe);
        if (plaetze != null) spalten.put(Spalte.PLAETZE, plaetze);
        return service.vorschau(turnierId, datei.getBytes(), datei.getOriginalFilename(), spalten);
    }

    @PostMapping("/uebernehmen")
    List<Klassenzahl> uebernehmen(@PathVariable long turnierId, @RequestBody Uebernahmen u) {
        return service.uebernehmen(turnierId, u.zeilen());
    }
}
