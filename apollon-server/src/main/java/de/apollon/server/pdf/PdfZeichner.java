package de.apollon.server.pdf;

import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;

import java.awt.Color;

/** Text und Linien an festen Stellen, für Blätter zum Ausschneiden (19 M24). Maße in Punkt, Ursprung links unten. */
public final class PdfZeichner {

    public static final float MM = 72f / 25.4f;

    private final PdfContentByte cb;

    public PdfZeichner(PdfContentByte cb) {
        this.cb = cb;
    }

    public static float breite(String text, Font f) {
        return f.getBaseFont().getWidthPoint(text, f.getSize());
    }

    /** Größte Schrift bis zur Wunschgröße, mit der der Text in die Breite passt, aber nie unter der kleinsten. */
    private static Font passend(String text, Font f, float kleinste, float breite) {
        float noetig = breite(text, f);
        if (noetig <= breite) return f;
        return new Font(f.getBaseFont(), Math.max(kleinste, f.getSize() * breite / noetig), f.getStyle(), f.getColor());
    }

    /** Kürzt in der Mitte, was auch in der kleinsten Schrift nicht passt. Am Ende steht oft „II“, das muss bleiben. */
    private static String gekuerzt(String text, Font f, float breite) {
        if (breite(text, f) <= breite) return text;
        String ende = text.substring(Math.max(0, text.length() - 8)).stripLeading();
        String t = text.substring(0, Math.max(0, text.length() - 8));
        while (!t.isEmpty() && breite(t + "…" + ende, f) > breite) t = t.substring(0, t.length() - 1);
        return t.stripTrailing() + "…" + ende;
    }

    public void links(String text, Font f, float kleinste, float x, float y, float breite) {
        text(Element.ALIGN_LEFT, text, f, kleinste, x, y, breite);
    }

    public void rechts(String text, Font f, float kleinste, float x, float y, float breite) {
        text(Element.ALIGN_RIGHT, text, f, kleinste, x, y, breite);
    }

    public void mitte(String text, Font f, float kleinste, float x, float y, float breite) {
        text(Element.ALIGN_CENTER, text, f, kleinste, x, y, breite);
    }

    private void text(int ausrichtung, String text, Font f, float kleinste, float x, float y, float breite) {
        Font g = passend(text, f, kleinste, breite);
        ColumnText.showTextAligned(cb, ausrichtung, new Phrase(gekuerzt(text, g, breite), g), x, y, 0);
    }

    public void linie(float x1, float y1, float x2, float y2) {
        strich(x1, y1, x2, y2, false);
    }

    /** Gestrichelt, hier wird geschnitten. */
    public void schnitt(float x1, float y1, float x2, float y2) {
        strich(x1, y1, x2, y2, true);
    }

    private void strich(float x1, float y1, float x2, float y2, boolean gestrichelt) {
        cb.saveState();
        cb.setLineWidth(0.6f);
        cb.setColorStroke(gestrichelt ? new Color(120, 120, 120) : Color.BLACK);
        if (gestrichelt) cb.setLineDash(4, 3, 0);
        cb.moveTo(x1, y1);
        cb.lineTo(x2, y2);
        cb.stroke();
        cb.restoreState();
    }

    public void kasten(float x, float y, float breite, float hoehe) {
        cb.saveState();
        cb.setLineWidth(1f);
        cb.rectangle(x, y, breite, hoehe);
        cb.stroke();
        cb.restoreState();
    }
}
