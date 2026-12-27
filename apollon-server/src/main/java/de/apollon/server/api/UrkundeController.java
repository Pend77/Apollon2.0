package de.apollon.server.api;

import de.apollon.domain.urkunde.Platzhalter;
import de.apollon.domain.urkunde.Urkundenvorlage;
import de.apollon.server.urkunde.UrkundeVorlageService;
import de.apollon.server.urkunde.UrkundeVorlageService.Bildart;
import de.apollon.server.urkunde.UrkundeVorlageService.Eintrag;
import de.apollon.server.urkunde.UrkundenPdf;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/** Vorlagen für Urkunden (14 M14). Die Urkunden eines Turniers kommen aus {@link PdfController}. */
@RestController
@RequestMapping("/api/urkunden")
class UrkundeController {

    record PlatzhalterDaten(String wort, String bedeutung) {
    }

    record Uebersicht(List<Eintrag> vorlagen, List<PlatzhalterDaten> platzhalter) {
    }

    record Kopie(String quelle, String name) {
    }

    record Aenderung(String name, Urkundenvorlage vorlage) {
    }

    private final UrkundeVorlageService service;
    private final UrkundenPdf pdf;

    UrkundeController(UrkundeVorlageService service, UrkundenPdf pdf) {
        this.service = service;
        this.pdf = pdf;
    }

    @GetMapping
    Uebersicht liste() {
        return new Uebersicht(service.liste(), Arrays.stream(Platzhalter.values()).map(p -> new PlatzhalterDaten(p.wort(), p.bedeutung())).toList());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Eintrag kopieren(@RequestBody Kopie k) {
        return service.kopieren(k.quelle(), k.name());
    }

    @PutMapping("/{id}")
    Eintrag aendern(@PathVariable long id, @RequestBody Aenderung a) {
        return service.aendern(id, a.name(), a.vorlage());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void loeschen(@PathVariable long id) {
        service.loeschen(id);
    }

    @PostMapping("/{id}/bild/{art}")
    Eintrag bild(@PathVariable long id, @PathVariable Bildart art, @RequestPart("datei") MultipartFile datei) throws IOException {
        return service.bildSetzen(id, art, datei.getBytes());
    }

    @DeleteMapping("/{id}/bild/{art}")
    Eintrag bildEntfernen(@PathVariable long id, @PathVariable Bildart art) {
        return service.bildEntfernen(id, art);
    }

    /** Vorschau mit erfundenen Angaben. Der Entwurf muss nicht gespeichert sein. */
    @PostMapping("/{schluessel}/vorschau")
    ResponseEntity<byte[]> vorschau(@PathVariable String schluessel, @RequestBody(required = false) Urkundenvorlage entwurf) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(pdf.vorschau(schluessel, entwurf));
    }
}
