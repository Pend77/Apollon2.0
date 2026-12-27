package de.apollon.server.rekord;

import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfTabelle;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static de.apollon.server.pdf.PdfTabelle.text;
import static de.apollon.server.pdf.PdfTabelle.zahl;

/**
 * Rekordliste alt und neu als PDF (07 Aufgabe F3, Apollon Bericht 15): je neuer Rekord Ebene, Klasse, bisheriger und
 * neuer Rekord und ob er schon im Stamm steht. Quer, damit beide Inhaber in eine Zeile passen.
 */
@Service
@Transactional(readOnly = true)
public class RekordlistePdf {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final RekordUebernahmeService uebernahme;
    private final TurnierRepository turniere;
    private final de.apollon.server.logo.LogoService logos;

    public RekordlistePdf(RekordUebernahmeService uebernahme, TurnierRepository turniere, de.apollon.server.logo.LogoService logos) {
        this.logos = logos;
        this.uebernahme = uebernahme;
        this.turniere = turniere;
    }

    public byte[] erzeuge(long turnierId) {
        Turnier t = turnier(turnierId);
        RekordUebernahmeService.Uebersicht u = uebernahme.uebersicht(turnierId);
        String untertitel = t.getName() + (t.getDatum() == null ? "" : ", " + DATUM.format(t.getDatum()))
                + (t.getOrt() == null || t.getOrt().isBlank() ? "" : ", " + t.getOrt());
        return PdfDokument.erzeuge(new PdfDokument.Kopf("Rekordliste alt und neu", untertitel, logos.bytes(turnierId), LocalDateTime.now()), true, pdf -> {
            if (!u.pruefung()) {
                pdf.absatz("In diesem Turnier werden keine Rekorde geprüft.");
                return;
            }
            if (u.rekorde().isEmpty()) {
                pdf.absatz("In diesem Turnier wurde kein Rekord gebrochen.");
                return;
            }
            if (!u.abgeschlossen()) pdf.hinweis("Das Turnier ist noch nicht abgeschlossen. Diese Liste kann sich noch ändern.");
            PdfTabelle tab = new PdfTabelle("Neue Rekorde",
                    text("Ebene", 14), text("Klasse", 22), zahl("Bisher", 7), text("Bisher gehalten von", 22),
                    text("Seit", 9), zahl("Neu", 7), text("Neu gehalten von", 30), text("Stand", 12));
            for (RekordUebernahmeService.Neu n : u.rekorde()) {
                String ebene = n.kuerzel() + (n.gebiet() == null ? "" : " " + n.gebiet());
                String neu = n.inhaber() + (n.verein() == null || n.mannschaft() ? "" : ", " + n.verein())
                        + (n.gleichstand() ? " (eingestellt)" : "");
                String stand = n.uebernommen() ? "im Stamm" : n.vorgeschlagen() ? "offen" : "übertroffen";
                tab.zeile(ebene, n.klasse(), n.bisherRinge(), n.bisherInhaber(),
                        n.bisherDatum() == null ? null : DATUM.format(n.bisherDatum()), n.ringe(), neu, stand);
            }
            pdf.tabelle(tab);
            pdf.hinweis("Eingestellt = gleiches Ergebnis wie der bisherige Rekord. Übertroffen = im selben Turnier hat "
                    + "jemand mehr Ringe geschossen, dieses Ergebnis wird nicht übernommen.");
        });
    }

    public String dateiname(long turnierId) {
        String sauber = turnier(turnierId).getName().replaceAll("[\\\\/:*?\"<>|]", " ").replaceAll("\\s+", " ").trim();
        return "Rekorde " + sauber + ".pdf";
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
