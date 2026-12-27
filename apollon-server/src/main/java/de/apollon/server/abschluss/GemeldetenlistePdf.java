package de.apollon.server.abschluss;

import de.apollon.domain.model.Ebene;
import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfTabelle;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static de.apollon.server.pdf.PdfTabelle.text;
import static de.apollon.server.pdf.PdfTabelle.zahl;

/**
 * Gemeldetenliste als PDF (07 Aufgabe E3): je Klasse Limit, Gemeldete mit Platz, Name, Verein, Passnummer und Ringen,
 * darunter wer unter dem Limit liegt und wer verzichtet. Im Fuß Ausrichter, Datum und ein Feld für die Unterschrift.
 * Die Daten kommen aus {@link ErgebnisService#ergebnisse} wie in W8.
 */
@Service
@Transactional(readOnly = true)
public class GemeldetenlistePdf {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ErgebnisService ergebnisse;
    private final TurnierRepository turniere;
    private final de.apollon.server.logo.LogoService logos;

    public GemeldetenlistePdf(ErgebnisService ergebnisse, TurnierRepository turniere, de.apollon.server.logo.LogoService logos) {
        this.logos = logos;
        this.ergebnisse = ergebnisse;
        this.turniere = turniere;
    }

    public byte[] erzeuge(long turnierId) {
        Turnier t = turnier(turnierId);
        ErgebnisService.Ergebnisse e = ergebnisse.ergebnisse(turnierId, null);
        PdfDokument.Kopf kopf = new PdfDokument.Kopf("Gemeldetenliste", untertitel(t), logos.bytes(turnierId), LocalDateTime.now());
        return PdfDokument.erzeuge(kopf, pdf -> {
            if (e.qualifikation().isEmpty()) {
                pdf.absatz("Bei diesem Turnier wird nicht an eine nächste Meisterschaft weitergemeldet.");
            }
            if (!e.amtlich()) pdf.hinweis("Die Ergebnisliste ist noch vorläufig. Diese Liste kann sich noch ändern.");
            for (ErgebnisService.Quali q : e.qualifikation()) {
                pdf.ueberschrift(q.klasse());
                pdf.absatz(limit(q));
                List<ErgebnisService.Meldezeile> weiter = q.meldungen().stream().filter(ErgebnisService.Meldezeile::weiter).toList();
                PdfTabelle tab = new PdfTabelle(q.qualiRinge() == null ? "Gemeldet" : "Qualifiziert",
                        zahl("Platz", 6), text("Name", 30), text("Verein", 30), text("Passnummer", 16), zahl("Ringe", 9));
                weiter.forEach(z -> tab.zeile(z.platz(), z.nachname() + ", " + z.vorname()
                        + (z.andereKlasse(q.klasse()) == null ? "" : ", gemeldet für " + z.meldeklasse()), z.verein(), z.passnummer(), z.ringe()));
                if (weiter.isEmpty()) tab.zeile(null, "niemand", null, null, null);
                pdf.tabelle(tab);
                nebenliste(pdf, q, "UNTER_LIMIT", "Unter dem Limit (rücken nach, wenn das Limit sinkt)");
                nebenliste(pdf, q, "VERZICHTET", "Verzichtet");
            }
            pdf.absatz(" ");
            pdf.absatz("Ausrichter: " + (t.getVeranstalter() == null || t.getVeranstalter().isBlank() ? "____________________" : t.getVeranstalter()));
            pdf.absatz("Datum: " + DATUM.format(LocalDate.now()));
            pdf.absatz(" ");
            pdf.absatz("Unterschrift: ________________________________________");
        });
    }

    private static void nebenliste(PdfDokument pdf, ErgebnisService.Quali q, String status, String titel) {
        List<ErgebnisService.Meldezeile> l = q.meldungen().stream().filter(z -> z.status().equals(status)).toList();
        if (l.isEmpty()) return;
        PdfTabelle tab = new PdfTabelle(titel,
                zahl("Platz", 6), text("Name", 30), text("Verein", 30), text("Passnummer", 16), zahl("Ringe", 9));
        l.forEach(z -> tab.zeile(z.platz(), z.nachname() + ", " + z.vorname(), z.verein(), z.passnummer(), z.ringe()));
        pdf.tabelle(tab);
    }

    static String limit(ErgebnisService.Quali q) {
        String s = q.qualiRinge() == null
                ? "Limitzahl noch nicht bekannt. Gemeldet sind alle mit Ergebnis, die nicht verzichten."
                : "Limit " + q.qualiRinge() + " Ringe. Qualifiziert sind alle ab dieser Ringzahl, die nicht verzichten.";
        return q.qualiAnzahl() == null ? s : s + " Plätze bei der nächsten Meisterschaft: " + q.qualiAnzahl() + ".";
    }

    /** „Bezirksmeisterschaft Halle 2027, Meldung zur Landesmeisterschaft“ */
    private static String untertitel(Turnier t) {
        StringBuilder s = new StringBuilder(t.getName());
        Ebene ebene = t.getEbene();
        if (ebene != null && ebene.ordinal() + 1 < Ebene.values().length) {
            s.append(", Meldung zur ").append(Ebene.values()[ebene.ordinal() + 1].bezeichnung());
        }
        if (t.getDatum() != null) s.append(", ").append(DATUM.format(t.getDatum()));
        return s.toString();
    }

    public String dateiname(long turnierId) {
        String sauber = turnier(turnierId).getName().replaceAll("[\\\\/:*?\"<>|]", " ").replaceAll("\\s+", " ").trim();
        return "Gemeldetenliste " + sauber + ".pdf";
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
