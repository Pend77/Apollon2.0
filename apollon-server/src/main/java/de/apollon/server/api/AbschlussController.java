package de.apollon.server.api;

import de.apollon.server.abschluss.ErgebnisService;
import de.apollon.server.druck.DruckService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.LocalDate;

/** Wizard 4 "Drucken" und Wizard 8 "Abschluss". */
@RestController
@RequestMapping("/api/turnier/{turnierId}")
class AbschlussController {

    private final DruckService druck;
    private final ErgebnisService ergebnisse;
    private final de.apollon.server.abschluss.TurnierLoeschService loeschen;
    private final de.apollon.server.druck.AuflagenplanService auflagenplan;
    private final de.apollon.server.export.ExportService export;

    AbschlussController(DruckService druck, ErgebnisService ergebnisse, de.apollon.server.abschluss.TurnierLoeschService loeschen,
                        de.apollon.server.druck.AuflagenplanService auflagenplan,
                        de.apollon.server.export.ExportService export) {
        this.export = export;
        this.auflagenplan = auflagenplan;
        this.druck = druck;
        this.ergebnisse = ergebnisse;
        this.loeschen = loeschen;
    }

    /**
     * Nur abgeschlossene Turniere. Schützenstamm und Vereine bleiben.
     *
     * @return {@code protokoll}: Pfad des gesicherten Änderungsprotokolls oder null
     */
    @org.springframework.web.bind.annotation.DeleteMapping
    java.util.Map<String, String> loeschen(@PathVariable long turnierId) {
        var pfad = loeschen.loeschen(turnierId);
        var antwort = new java.util.HashMap<String, String>();
        antwort.put("protokoll", pfad == null ? null : pfad.toString());
        return antwort;
    }

    /** Wohin das Änderungsprotokoll beim Löschen geschrieben wird, für den Löschdialog. */
    @GetMapping("/protokollordner")
    java.util.Map<String, String> protokollordner(@PathVariable long turnierId) {
        return java.util.Map.of("ordner", loeschen.protokollOrdner().toString());
    }

    @GetMapping("/druck")
    DruckService.Druckdaten druck(@PathVariable long turnierId) {
        return druck.daten(turnierId);
    }

    /** Auflagenplan für die Helfer mit Schema je Scheibe, Bedarf und Umbau (07 K3). */
    @GetMapping("/auflagenplan")
    de.apollon.server.druck.AuflagenplanService.Daten auflagenplan(@PathVariable long turnierId) {
        return auflagenplan.daten(turnierId);
    }

    @PostMapping("/druck/{dokument}")
    DruckService.Druckdaten abhaken(@PathVariable long turnierId, @PathVariable String dokument,
                                     @RequestParam(defaultValue = "true") boolean erledigt) {
        return druck.abhaken(turnierId, dokument, erledigt);
    }

    @GetMapping("/ergebnisse")
    ErgebnisService.Ergebnisse ergebnisse(@PathVariable long turnierId, @RequestParam(required = false) Integer durchgang) {
        return ergebnisse.ergebnisse(turnierId, durchgang);
    }

    @GetMapping("/ergebnisse.csv")
    ResponseEntity<byte[]> csv(@PathVariable long turnierId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("ergebnisse-einzel-" + turnierId + ".csv").build().toString())
                .contentType(new MediaType("text", "csv", java.nio.charset.Charset.forName("windows-1252")))
                .body(export.apollonCsv(turnierId));
    }

    /** Meldedatei für die nächste Meisterschaft mit Vorleistung und Weitermeldung (07 E3). */
    @GetMapping("/meldung.csv")
    ResponseEntity<byte[]> meldedatei(@PathVariable long turnierId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("meldung-" + turnierId + ".csv").build().toString())
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(ergebnisse.meldedatei(turnierId));
    }

    record TitellimitAnfrage(int klasse, Integer limit) {
    }

    /** Limit für den Meistertitel einer Klasse (14 M19, DFBV 8.1.2). */
    @org.springframework.web.bind.annotation.PutMapping("/titellimit")
    ErgebnisService.Ergebnisse titellimit(@PathVariable long turnierId, @org.springframework.web.bind.annotation.RequestBody TitellimitAnfrage a) {
        ergebnisse.titellimitSetzen(turnierId, a.klasse(), a.limit());
        return ergebnisse.ergebnisse(turnierId, null);
    }

    @PostMapping("/abschliessen")
    void abschliessen(@PathVariable long turnierId, @RequestParam(defaultValue = "true") boolean abgeschlossen) {
        ergebnisse.abschliessen(turnierId, abgeschlossen);
    }

    /** Sichert die ganze Datenbank, also alle Turniere und den Schützenstamm. */
    @GetMapping("/sicherung")
    ResponseEntity<Resource> sicherung(@PathVariable long turnierId) throws IOException {
        var datei = ergebnisse.sicherung();
        datei.toFile().deleteOnExit();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("apollon-sicherung-" + LocalDate.now() + ".zip").build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new FileSystemResource(datei));
    }
}
