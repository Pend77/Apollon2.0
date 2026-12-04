package de.apollon.server.api;

import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.server.abschluss.ErgebnislistePdf;
import de.apollon.server.protokoll.AenderungsprotokollPdf;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * Drucksachen als PDF-Datei, erzeugt im Server (07_Neue_Anforderungen A1). Die Druckansichten unter
 * {@code /druck/**} mit dem Druckdialog des Browsers bleiben als Ausweg. Weitere Dokumente folgen.
 */
@RestController
class PdfController {

    private final ErgebnislistePdf ergebnisliste;
    private final AenderungsprotokollPdf aenderungen;

    PdfController(ErgebnislistePdf ergebnisliste, AenderungsprotokollPdf aenderungen) {
        this.ergebnisliste = ergebnisliste;
        this.aenderungen = aenderungen;
    }

    /**
     * Wird im Browser angezeigt und lässt sich von dort speichern oder drucken.
     *
     * @param durchgang nur ERGEBNISLISTE: eine Startgruppe
     * @param art       nur AENDERUNGEN: Filter nach Art
     * @param person    nur AENDERUNGEN: Filter nach betroffener Person oder Mannschaft
     */
    @GetMapping("/api/turnier/{turnierId}/pdf/{dokument}")
    ResponseEntity<byte[]> pdf(@PathVariable long turnierId, @PathVariable String dokument,
                               @RequestParam(required = false) Integer durchgang,
                               @RequestParam(required = false) Aenderungsart art,
                               @RequestParam(required = false) String person) {
        return switch (dokument) {
            case "ERGEBNISLISTE" -> antwort(ergebnisliste.erzeuge(turnierId, durchgang), ergebnisliste.dateiname(turnierId, durchgang));
            case "AENDERUNGEN" -> antwort(aenderungen.erzeuge(turnierId, art, person), aenderungen.dateiname(turnierId));
            default -> throw new IllegalArgumentException("Diese Drucksache gibt es noch nicht als PDF.");
        };
    }

    private static ResponseEntity<byte[]> antwort(byte[] pdf, String dateiname) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(dateiname, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
