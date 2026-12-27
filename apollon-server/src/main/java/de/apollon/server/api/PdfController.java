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
    private final de.apollon.server.druck.SchiesszettelPdf schiesszettel;
    private final de.apollon.server.druck.ListenPdf listen;
    private final de.apollon.server.druck.VereinsunterlagenPdf vereine;
    private final de.apollon.server.druck.QrCodesPdf qrcodes;
    private final de.apollon.server.abschluss.SiegerehrungPdf siegerehrung;
    private final de.apollon.server.druck.DruckpaketService paket;
    private final de.apollon.server.urkunde.UrkundenPdf urkunden;
    private final de.apollon.server.abschluss.LaendervergleichService laender;

    @org.springframework.beans.factory.annotation.Value("${server.port:8080}")
    private int port;

    PdfController(ErgebnislistePdf ergebnisliste, AenderungsprotokollPdf aenderungen, FinalzettelPdf finalzettel,
                  de.apollon.server.abschluss.GemeldetenlistePdf gemeldete,
                  de.apollon.server.rekord.RekordlistePdf rekordliste,
                  de.apollon.server.druck.AuflagenplanPdf auflagenplan,
                  de.apollon.server.druck.SchiesszettelPdf schiesszettel, de.apollon.server.druck.ListenPdf listen,
                  de.apollon.server.druck.VereinsunterlagenPdf vereine, de.apollon.server.druck.QrCodesPdf qrcodes,
                  de.apollon.server.abschluss.SiegerehrungPdf siegerehrung,
                  de.apollon.server.druck.DruckpaketService paket, de.apollon.server.urkunde.UrkundenPdf urkunden,
                  de.apollon.server.abschluss.LaendervergleichService laender) {
        this.laender = laender;
        this.urkunden = urkunden;
        this.schiesszettel = schiesszettel;
        this.listen = listen;
        this.vereine = vereine;
        this.qrcodes = qrcodes;
        this.siegerehrung = siegerehrung;
        this.paket = paket;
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
     * @param papier     FINALZETTEL und SCHIESSZETTEL: Ergebnisse nur auf Papier, dann zwei Exemplare (07 D2, 14 M10)
     * @param adresse    FINALZETTEL, SCHIESSZETTEL und QRCODES: Adresse des Laptops im WLAN (07 D5), sonst die erste
     * @param bis        SIEGEREHRUNG und URKUNDEN: bis zu welchem Platz geehrt wird, sonst 3
     * @param vorlage    nur URKUNDEN: Schlüssel der Vorlage, sonst Schlicht (14 M14)
     * @param nurRunde   nur ERGEBNISLISTE einer zweiten Runde: ohne die erste (14 M20)
     * @param anzahl     nur LAENDERVERGLEICH: wie viele Schützen je Klasse zählen, 0 = alle, sonst der Vorschlag (14 M16)
     * @param jeMitglied nur URKUNDEN: eine je Mannschaftsmitglied statt einer je Mannschaft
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
                               @RequestParam(required = false) String adresse,
                               @RequestParam(required = false) Integer bis,
                               @RequestParam(required = false) String vorlage,
                               @RequestParam(defaultValue = "false") boolean jeMitglied,
                               @RequestParam(required = false) Integer anzahl,
                               @RequestParam(defaultValue = "false") boolean nurRunde) {
        return switch (dokument) {
            case "ERGEBNISLISTE" -> antwort(ergebnisliste.erzeuge(turnierId, durchgang, nurRunde), ergebnisliste.dateiname(turnierId, durchgang));
            case "LAENDERVERGLEICH" -> antwort(laender.pdf(turnierId, anzahl), listen.dateiname("Ländervergleich", turnierId));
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
            case "SCHIESSZETTEL" -> antwort(schiesszettel.erzeuge(turnierId, papier, basis(adresse)), schiesszettel.dateiname(turnierId));
            case "STARTLISTE" -> antwort(listen.startliste(turnierId), listen.dateiname("Startliste", turnierId));
            case "ALPHABETISCH" -> antwort(listen.alphabetisch(turnierId), listen.dateiname("Teilnehmer alphabetisch", turnierId));
            case "VEREINSLISTE" -> antwort(listen.vereinsliste(turnierId), listen.dateiname("Vereinsliste", turnierId));
            case "MANNSCHAFTEN" -> antwort(listen.mannschaftsliste(turnierId), listen.dateiname("Mannschaften", turnierId));
            case "VERBANDSLISTE" -> antwort(listen.verbandsliste(turnierId, null), listen.dateiname("Verbandsliste", turnierId));
            case "QRCODES" -> antwort(qrcodes.erzeuge(turnierId, basis(adresse)), listen.dateiname("QR-Codes", turnierId));
            case "STARTKARTEN" -> antwort(vereine.startkarten(turnierId, null), listen.dateiname("Startkarten", turnierId));
            case "EINLADUNG" -> antwort(vereine.einladung(turnierId, null), listen.dateiname("Vereinseinladung", turnierId));
            case "STARTGELD" -> antwort(vereine.startgeld(turnierId, null), listen.dateiname("Startgeld", turnierId));
            case "ABRECHNUNG" -> antwort(vereine.abrechnung(turnierId, null), listen.dateiname("Abrechnung Landesverband", turnierId));
            case "SIEGEREHRUNG" -> antwort(siegerehrung.erzeuge(turnierId, bis), siegerehrung.dateiname(turnierId));
            case "URKUNDEN" -> antwort(urkunden.erzeuge(turnierId, vorlage, bis, jeMitglied), urkunden.dateiname(turnierId));
            default -> throw new IllegalArgumentException("Diese Drucksache gibt es noch nicht als PDF.");
        };
    }

    /** Alle Unterlagen in einer ZIP-Datei (14 M10). */
    @GetMapping("/api/turnier/{turnierId}/druckpaket")
    ResponseEntity<byte[]> druckpaket(@PathVariable long turnierId, @RequestParam(defaultValue = "false") boolean papier,
                                      @RequestParam(required = false) String adresse) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(paket.dateiname(turnierId), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(paket.erzeuge(turnierId, papier, basis(adresse)));
    }

    private String basis(String adresse) {
        return de.apollon.server.web.Netzadressen.basis(adresse, port);
    }

    private static ResponseEntity<byte[]> antwort(byte[] pdf, String dateiname) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(dateiname, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
