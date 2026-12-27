package de.apollon.server.api;

import de.apollon.server.altdaten.AltImportService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Altes Apollon einlesen (14 M15): Dateien prüfen, Vorschau mit Angaben des Büros, übernehmen. Nur am Laptop. */
@RestController
@RequestMapping("/api/altdaten")
class AltdatenController {

    private final AltImportService dienst;

    AltdatenController(AltImportService dienst) {
        this.dienst = dienst;
    }

    @PostMapping("/pruefen")
    AltImportService.Vorschau pruefen(@RequestParam("datei") List<MultipartFile> dateien) throws IOException {
        return dienst.pruefen(dateien);
    }

    @PostMapping("/vorschau")
    AltImportService.Vorschau vorschau(@RequestBody AltImportService.Angaben a) {
        return dienst.vorschau(a);
    }

    @PostMapping("/uebernehmen")
    AltImportService.Uebernahme uebernehmen(@RequestBody AltImportService.Angaben a) {
        return dienst.uebernehmen(a);
    }
}
