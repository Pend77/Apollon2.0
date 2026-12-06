package de.apollon.server.api;

import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.server.abschluss.ErgebnislistePdf;
import de.apollon.server.finale.FinalzettelPdf;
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
    private final FinalzettelPdf finalzettel;
    private final de.apollon.server.abschluss.GemeldetenlistePdf gemeldete;
    private final de.apollon.server.rekord.RekordlistePdf rekordliste;
    private final de.apollon.server.druck.AuflagenplanPdf auflagenplan;

    @org.springframework.beans.factory.annotation.Value("${server.port:8080}")
    private int port;

    PdfController(ErgebnislistePdf ergebnisliste, AenderungsprotokollPdf aenderungen, FinalzettelPdf finalzettel,
                  de.apollon.server.abschluss.GemeldetenlistePdf gemeldete,
                  de.apollon.server.rekord.RekordlistePdf rekordliste,
                  de.apollon.server.druck.AuflagenplanPdf auflagenplan) {
        this.auflagenplan = auflagenplan;
        this.rekordliste = rekordliste;
        this.gemeldete = gemeldete;
        this.ergebnisliste = ergebnisliste;
        this.aenderungen = aenderungen;
        this.finalzettel = finalzettel;
    }

    /**
     * Wird im Browser angezeigt und lässt sich von dort speichern oder drucken.
     *
     * @param durchgang nur ERGEBNISLISTE: eine Startgruppe
     * @param art       nur AENDERUNGEN: Filter nach Art
     * @param person    nur AENDERUNGEN: Filter nach betroffener Person oder Mannschaft
     * @param klasse     nur FINALZETTEL: Nummer der Klasse, beim Gesamtfinale die erste Klasse
     * @param wettbewerb nur FINALZETTEL: Einzel, Mannschaft, Mixed oder Gesamt
     * @param runde      nur FINALZETTEL: eine Runde (0 = um Platz 3), sonst alle
     * @param papier     nur FINALZETTEL: Ergebnisse nur auf Papier, dann zwei Exemplare je Match (07 D2)
     * @param adresse    nur FINALZETTEL: Adresse des Laptops im WLAN für die QR-Codes (07 D5), sonst die erste
     */
    @GetMapping("/api/turnier/{turnierId}/pdf/{dokument}")
    ResponseEntity<byte[]> pdf(@PathVariable long turnierId, @PathVariable String dokument,
                               @RequestParam(required = false) Integer durchgang,
                               @RequestParam(required = false) Aenderungsart art,
                               @RequestParam(required = false) String person,
                               @RequestParam(required = false) Integer klasse,
                               @RequestParam(defaultValue = "EINZEL") Wettbewerb wettbewerb,
                               @RequestParam(required = false) Integer runde,
                               @RequestParam(defaultValue = "false") boolean papier,
                               @RequestParam(required = false) String adresse) {
        return switch (dokument) {
            case "ERGEBNISLISTE" -> antwort(ergebnisliste.erzeuge(turnierId, durchgang), ergebnisliste.dateiname(turnierId, durchgang));
            case "GEMELDETE" -> antwort(gemeldete.erzeuge(turnierId), gemeldete.dateiname(turnierId));
            case "REKORDE" -> antwort(rekordliste.erzeuge(turnierId), rekordliste.dateiname(turnierId));
            case "AUFLAGENPLAN" -> antwort(auflagenplan.erzeuge(turnierId), auflagenplan.dateiname(turnierId));
            case "AENDERUNGEN" -> antwort(aenderungen.erzeuge(turnierId, art, person), aenderungen.dateiname(turnierId));
            case "FINALZETTEL" -> {
                if (klasse == null) throw new IllegalArgumentException("Für welche Klasse sollen die Finalzettel gedruckt werden?");
                yield antwort(finalzettel.erzeuge(turnierId, klasse, wettbewerb, runde, papier,
                        de.apollon.server.web.Netzadressen.basis(adresse, port)),
                        finalzettel.dateiname(turnierId, klasse, wettbewerb, runde));
            }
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
