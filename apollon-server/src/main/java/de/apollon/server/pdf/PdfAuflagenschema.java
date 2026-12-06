package de.apollon.server.pdf;

import de.apollon.domain.planung.Auflagenschema;
import de.apollon.server.planung.ScheibenplanService.Figur;
import org.openpdf.text.BadElementException;
import org.openpdf.text.Image;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfTemplate;

import java.awt.Color;
import java.util.List;

/**
 * Schema einer Scheibe mit ihren Auflagen als Vektorgrafik im PDF (07 K3). Gezeichnet wird mit OpenPDF, keine
 * weitere Bibliothek. Lage und Größe kommen aus dem Fachkern ({@link Auflagenschema}, cm auf 130 × 130), wie im SVG
 * der Oberfläche ({@code shared/auflagen-schema.ts}).
 */
public final class PdfAuflagenschema {

    private static final Color STROH = new Color(0xef, 0xe6, 0xcf);
    private static final Color GOLD = new Color(0xf2, 0xc4, 0x00);
    private static final Color LINIE = new Color(0x5b, 0x65, 0x76);

    private PdfAuflagenschema() {
    }

    /** Das Schema als Bild für eine Tabellenzelle, {@code kante} in Punkt. */
    public static Image bild(PdfContentByte cb, List<Figur> figuren, float kante) {
        PdfTemplate v = cb.createTemplate(kante, kante);
        zeichne(v, figuren, kante);
        try {
            return Image.getInstance(v);
        } catch (BadElementException e) {
            throw new IllegalStateException("Das Schema der Scheibe konnte nicht gezeichnet werden.", e);
        }
    }

    static void zeichne(PdfContentByte cb, List<Figur> figuren, float kante) {
        float m = kante / (float) Auflagenschema.BREITE;
        cb.saveState();
        cb.setColorFill(STROH);
        cb.setColorStroke(LINIE);
        cb.setLineWidth(1f);
        cb.rectangle(0.5f, 0.5f, kante - 1, kante - 1);
        cb.fillStroke();
        if (figuren.stream().anyMatch(f -> f.haelfte() != null)) {
            cb.setLineDash(4f, 3f, 0f);
            cb.moveTo(kante / 2, 2);
            cb.lineTo(kante / 2, kante - 2);
            cb.stroke();
            cb.setLineDash(0f);
        }
        for (Figur f : figuren) {
            for (Auflagenschema.Kreis k : f.kreise()) {
                float x = (float) k.x() * m;
                float y = kante - (float) k.y() * m;
                float r = (float) k.durchmesser() / 2 * m;
                cb.setColorFill(Color.WHITE);
                cb.setColorStroke(Color.BLACK);
                cb.setLineWidth(0.8f);
                cb.circle(x, y, r);
                cb.fillStroke();
                cb.setColorFill(GOLD);
                cb.circle(x, y, r / 5);
                cb.fill();
            }
            double minX = f.kreise().stream().mapToDouble(Auflagenschema.Kreis::x).min().orElse(0);
            double maxX = f.kreise().stream().mapToDouble(Auflagenschema.Kreis::x).max().orElse(0);
            double minY = f.kreise().stream().mapToDouble(Auflagenschema.Kreis::y).min().orElse(0);
            double maxY = f.kreise().stream().mapToDouble(Auflagenschema.Kreis::y).max().orElse(0);
            float groesse = 15 * m;
            float x = (float) (minX + maxX) / 2 * m;
            float y = kante - (float) (minY + maxY) / 2 * m - groesse * 0.35f;
            // weißer Rand um die Buchstaben, damit sie auf jedem Grund lesbar sind
            cb.beginText();
            cb.setFontAndSize(PdfSchrift.fettBasis(), groesse);
            cb.setTextRenderingMode(PdfContentByte.TEXT_RENDER_MODE_STROKE);
            cb.setColorStroke(Color.WHITE);
            cb.setLineWidth(groesse / 5);
            cb.showTextAligned(PdfContentByte.ALIGN_CENTER, f.buchstaben(), x, y, 0);
            cb.setTextRenderingMode(PdfContentByte.TEXT_RENDER_MODE_FILL);
            cb.setColorFill(Color.BLACK);
            cb.showTextAligned(PdfContentByte.ALIGN_CENTER, f.buchstaben(), x, y, 0);
            cb.endText();
        }
        cb.restoreState();
    }
}
