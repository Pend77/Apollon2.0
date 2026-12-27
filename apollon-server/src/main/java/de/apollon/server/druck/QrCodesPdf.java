package de.apollon.server.druck;

import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfSchrift;
import org.openpdf.text.Element;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** QR-Codes für die Scheiben (14 M10): je Startgruppe und Scheibe ein Code, der auf ihre Eingabe führt. Sechs je Blatt. */
@Service
@Transactional(readOnly = true)
public class QrCodesPdf {

    private record Code(int startgruppe, int scheibe) {
    }

    private final DruckService druck;

    public QrCodesPdf(DruckService druck) {
        this.druck = druck;
    }

    public byte[] erzeuge(long turnierId, String basis) {
        DruckService.Druckdaten d = druck.daten(turnierId);
        var codes = d.teilnehmer().stream().filter(p -> p.scheibe() != null).map(p -> new Code(p.durchgang(), p.scheibe())).distinct().toList();
        if (codes.isEmpty()) {
            throw new IllegalArgumentException("Es hat noch niemand eine " + d.turnier().scheibenwort() + ". Bitte zuerst den Scheibenplan erstellen.");
        }
        return PdfDokument.erzeugeBlaetter(ListenPdf.kopf("QR-Codes für die Scheiben", d), pdf -> {
            PdfPTable tab = new PdfPTable(2);
            tab.setWidthPercentage(100);
            tab.getDefaultCell().setBorder(Rectangle.NO_BORDER);
            for (Code c : codes) {
                String ziel = basis + "/eingabe/" + turnierId + "/" + c.startgruppe() + "/" + c.scheibe();
                PdfPTable innen = new PdfPTable(1);
                innen.addCell(mitte(d.turnier().scheibenwort() + " " + c.scheibe(), 24, true));
                if (d.durchgaenge().size() > 1) innen.addCell(mitte(c.startgruppe() + ". Startgruppe", 12, false));
                innen.addCell(pdf.qrZelle(ziel, 55));
                innen.addCell(mitte(ziel, 7, false));
                PdfPCell z = new PdfPCell(innen);
                z.setFixedHeight(242);
                z.setPaddingTop(8);
                z.setBorderWidth(0.5f);
                z.setBorderColor(java.awt.Color.GRAY);
                tab.addCell(z);
            }
            tab.completeRow();
            pdf.element(tab);
        });
    }

    private static PdfPCell mitte(String text, float groesse, boolean fett) {
        PdfPCell c = new PdfPCell(new Phrase(text, fett ? PdfSchrift.fett(groesse) : PdfSchrift.normal(groesse)));
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(0);
        c.setPaddingBottom(groesse / 5);
        return c;
    }
}
