package de.apollon.server.protokoll;

import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfTabelle;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static de.apollon.server.pdf.PdfTabelle.text;

/**
 * Änderungsprotokoll als PDF (07_Neue_Anforderungen A2), im Querformat. Wird aus W8 heruntergeladen und vor dem
 * Löschen eines Turniers in den Datenordner geschrieben.
 */
@Service
@Transactional(readOnly = true)
public class AenderungsprotokollPdf {

    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final AenderungService aenderungen;
    private final TurnierRepository turniere;
    private final de.apollon.server.logo.LogoService logos;

    public AenderungsprotokollPdf(AenderungService aenderungen, TurnierRepository turniere, de.apollon.server.logo.LogoService logos) {
        this.logos = logos;
        this.aenderungen = aenderungen;
        this.turniere = turniere;
    }

    /**
     * @param art    nur diese Art, null = alle
     * @param person nur Einträge, die diese Person oder Mannschaft betreffen, null = alle
     */
    public byte[] erzeuge(long turnierId, Aenderungsart art, String person) {
        Turnier t = turnier(turnierId);
        AenderungService.Protokoll p = aenderungen.protokoll(turnierId);
        List<AenderungService.Eintrag> eintraege = p.eintraege().stream()
                .filter(e -> art == null || e.art() == art)
                .filter(e -> person == null || person.isBlank() || person.equals(e.betrifft()))
                .toList();
        StringBuilder untertitel = new StringBuilder(t.getGesamttitel() == null ? t.getName() : t.getGesamttitel());
        if (art != null) untertitel.append(", nur ").append(art.bezeichnung());
        if (person != null && !person.isBlank()) untertitel.append(", nur ").append(person);
        PdfDokument.Kopf kopf = new PdfDokument.Kopf("Änderungsprotokoll", untertitel.toString(), logos.bytes(turnierId), LocalDateTime.now());
        return PdfDokument.erzeuge(kopf, true, pdf -> {
            pdf.absatz(p.pruefung().text());
            if (!p.aushaenge().isEmpty()) {
                pdf.hinweis("Ausgehängte Ergebnislisten: " + String.join(", ", p.aushaenge().stream()
                        .map(a -> (a.durchgang() == null ? "Gesamtliste" : a.durchgang() + ". Startgruppe") + " am "
                                + ZEIT.format(a.zeitpunkt())).toList()) + ".");
            }
            if (eintraege.isEmpty()) {
                pdf.absatz("Keine Einträge.");
                return;
            }
            PdfTabelle tab = new PdfTabelle(null, text("Zeitpunkt", 13), text("Gerät", 13), text("Art", 9),
                    text("Betrifft", 14), text("Was", 14), text("Vorher", 16), text("Nachher", 16), text("Begründung", 17));
            for (AenderungService.Eintrag e : eintraege) {
                tab.zeile(ZEIT.format(e.zeitpunkt()), e.geraet(), e.artBezeichnung(), e.betrifft(), e.feld(),
                        e.alt() == null ? "leer" : e.alt(), e.neu() == null ? "leer" : e.neu(), e.grund());
            }
            pdf.tabelle(tab);
        });
    }

    /** "2027-01-16 Kreismeisterschaft Halle Änderungen.pdf" */
    public String dateiname(long turnierId) {
        Turnier t = turnier(turnierId);
        String name = t.getName().replaceAll("[\\\\/:*?\"<>|]", " ").replaceAll("\\s+", " ").trim();
        return (t.getDatum() == null ? "" : TAG.format(t.getDatum()) + " ") + name + " Änderungen.pdf";
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
