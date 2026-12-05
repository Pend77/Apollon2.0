package de.apollon.server.pdf;

import de.apollon.domain.util.QrCode;
import org.openpdf.text.BadElementException;
import org.openpdf.text.Image;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfTemplate;

import java.awt.Color;

/**
 * QR-Code als Vektorgrafik im PDF. Die Module kommen aus dem eigenen Kodierer {@link QrCode}, gezeichnet wird
 * mit Rechtecken, keine weitere Bibliothek. Benachbarte dunkle Module einer Reihe werden zu einem Rechteck
 * zusammengefasst, das hält die Datei klein.
 */
public final class PdfQr {

    /** Ruhezone in Modulen, wie beim SVG der Druckansichten. */
    static final int RAND = 4;

    private PdfQr() {
    }

    /** Zeichnet den Code an eine feste Stelle, x und y sind die linke untere Ecke in Punkt. */
    public static void zeichne(PdfContentByte cb, String text, float x, float y, float kante) {
        QrCode qr = QrCode.erzeuge(text);
        int module = qr.groesse() + 2 * RAND;
        float m = kante / module;
        cb.saveState();
        cb.setColorFill(Color.WHITE);
        cb.rectangle(x, y, kante, kante);
        cb.fill();
        cb.setColorFill(Color.BLACK);
        for (int zeile = 0; zeile < qr.groesse(); zeile++) {
            int spalte = 0;
            while (spalte < qr.groesse()) {
                if (!qr.dunkel(spalte, zeile)) {
                    spalte++;
                    continue;
                }
                int start = spalte;
                while (spalte < qr.groesse() && qr.dunkel(spalte, zeile)) spalte++;
                // PDF zählt von unten, der QR-Code von oben
                cb.rectangle(x + (RAND + start) * m, y + kante - (RAND + zeile + 1) * m, (spalte - start) * m, m);
            }
        }
        cb.fill();
        cb.restoreState();
    }

    /** Der Code als Bild für den Textfluss, z. B. in einer Tabellenzelle. */
    public static Image bild(PdfContentByte cb, String text, float kante) {
        PdfTemplate vorlage = cb.createTemplate(kante, kante);
        zeichne(vorlage, text, 0, 0, kante);
        try {
            return Image.getInstance(vorlage);
        } catch (BadElementException e) {
            throw new IllegalStateException("Der QR-Code konnte nicht gezeichnet werden.", e);
        }
    }
}
