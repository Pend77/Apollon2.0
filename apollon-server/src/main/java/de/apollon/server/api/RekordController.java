package de.apollon.server.api;

import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.rekord.Rekordebene;
import de.apollon.domain.rekord.Rekordliste;
import de.apollon.domain.rekord.Rekordliste.Spalte;
import de.apollon.server.rekord.RekordService;
import de.apollon.server.rekord.RekordService.Auswahl;
import de.apollon.server.rekord.RekordService.Eintrag;
import de.apollon.server.rekord.RekordService.Filter;
import de.apollon.server.rekord.RekordService.Uebernahme;
import de.apollon.server.rekord.RekordService.Vorschau;
import de.apollon.server.rekord.RekordService.Zeile;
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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/** Stammdaten-Seite „Rekorde“ (07 Aufgabe F1). Nur am Laptop, wie alles außerhalb der Liste WLAN. */
@RestController
@RequestMapping("/api/rekorde")
class RekordController {

    private final RekordService service;

    RekordController(RekordService service) {
        this.service = service;
    }

    record Uebernahmen(List<Eintrag> eintraege) {
    }

    @GetMapping
    List<Zeile> liste(@RequestParam(required = false) String regelwerk, @RequestParam(required = false) String ebene,
                      @RequestParam(required = false) String gebiet, @RequestParam(required = false) String runde,
                      @RequestParam(required = false) String bogenklasse,
                      @RequestParam(required = false) String altersgruppe,
                      @RequestParam(required = false) String geschlecht,
                      @RequestParam(required = false) Boolean mannschaft,
                      @RequestParam(defaultValue = "false") boolean abgeloeste) {
        return service.liste(new Filter(regelwerk, ebene, gebiet, runde, bogenklasse, altersgruppe, geschlecht,
                mannschaft, abgeloeste));
    }

    /** Änderungen an Rekorden außerhalb eines Turniers (14 M23). */
    @GetMapping("/aenderungen")
    java.util.List<de.apollon.server.stamm.StammProtokoll.Eintrag> aenderungen() {
        return service.aenderungen();
    }

    @GetMapping("/auswahl")
    Auswahl auswahl() {
        return service.auswahl();
    }

    @PostMapping
    Zeile anlegen(@RequestBody Eintrag e) {
        return service.anlegen(e);
    }

    @PutMapping("/{id}")
    Zeile aendern(@PathVariable long id, @RequestBody Eintrag e) {
        try {
            return service.aendern(id, e);
        } catch (NoSuchElementException ex) {
            throw new NichtGefunden(ex.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    void loeschen(@PathVariable long id) {
        try {
            service.loeschen(id);
        } catch (NoSuchElementException ex) {
            throw new NichtGefunden(ex.getMessage());
        }
    }

    /**
     * Datei lesen, ohne zu speichern. Was für alle Zeilen gilt, kommt als Parameter. Spalten von Hand als Parameter mit
     * dem Namen der Spalte und ihrem Index (z. B. {@code RINGE=3}), ohne Angabe werden sie an der Kopfzeile erkannt.
     */
    @PostMapping("/vorschau")
    Vorschau vorschau(@RequestParam("datei") MultipartFile datei, @RequestParam String regelwerk,
                      @RequestParam(required = false) String ebene, @RequestParam(required = false) String gebiet,
                      @RequestParam(required = false) String runde, @RequestParam(required = false) Integer distanzen,
                      @RequestParam Map<String, String> alle) throws IOException {
        Map<Spalte, Integer> spalten = new EnumMap<>(Spalte.class);
        for (Spalte s : Spalte.values()) {
            String w = alle.get(s.name());
            if (w != null && w.matches("\\d+")) spalten.put(s, Integer.parseInt(w));
        }
        var vorgabe = new Rekordliste.Vorgabe(enumWert(Regelwerk.class, regelwerk, "Das Regelwerk"),
                ebene == null || ebene.isBlank() ? null : enumWert(Rekordebene.class, ebene, "Die Ebene"),
                gebiet == null || gebiet.isBlank() ? null : gebiet.trim(),
                runde == null || runde.isBlank() ? null : runde, distanzen);
        return service.vorschau(datei.getBytes(), datei.getOriginalFilename(), vorgabe, spalten);
    }

    @PostMapping("/uebernehmen")
    Uebernahme uebernehmen(@RequestBody Uebernahmen u) {
        return service.uebernehmen(u.eintraege());
    }

    private static <E extends Enum<E>> E enumWert(Class<E> art, String schluessel, String was) {
        try {
            return Enum.valueOf(art, schluessel.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(was + " „" + schluessel + "“ ist unbekannt.");
        }
    }
}
