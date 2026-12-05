package de.apollon.server.pdf;

import org.openpdf.text.Element;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;

import java.awt.Color;
import java.util.List;

/**
 * Tabelle über die volle Seitenbreite mit optionalem Titel. Titel und Spaltenköpfe wiederholen sich auf jeder
 * neuen Seite, damit man auch auf Seite 2 weiß, welche Klasse man liest.
 */
public final class PdfTabelle {

    private static final float SCHRIFT = 9;
    private static final Color LINIE = new Color(190, 190, 190);

    public enum Ausrichtung { LINKS, RECHTS }

    /** @param breite relative Breite der Spalte */
    public record Spalte(String titel, float breite, Ausrichtung ausrichtung) {
    }

    public static Spalte text(String titel, float breite) {
        return new Spalte(titel, breite, Ausrichtung.LINKS);
    }

    public static Spalte zahl(String titel, float breite) {
        return new Spalte(titel, breite, Ausrichtung.RECHTS);
    }

    private final List<Spalte> spalten;
    private final PdfPTable tabelle;

    /** @param titel steht über den Spaltenköpfen, darf null sein */
    public PdfTabelle(String titel, Spalte... spalten) {
        this.spalten = List.of(spalten);
        float[] breiten = new float[spalten.length];
        for (int i = 0; i < spalten.length; i++) breiten[i] = spalten[i].breite();
        tabelle = new PdfPTable(breiten);
        tabelle.setWidthPercentage(100);
        tabelle.setSpacingBefore(6);
        tabelle.setSpacingAfter(6);
        int kopfzeilen = 1;
        if (titel != null) {
            PdfPCell t = new PdfPCell(new Phrase(titel, PdfSchrift.fett(12)));
            t.setColspan(spalten.length);
            t.setBorder(Rectangle.NO_BORDER);
            t.setPaddingBottom(5);
            t.setPaddingLeft(0);
            tabelle.addCell(t);
            kopfzeilen++;
        }
        for (Spalte s : spalten) {
            PdfPCell c = zelle(new Phrase(s.titel(), PdfSchrift.fett(SCHRIFT)), s);
            c.setBorder(Rectangle.BOTTOM);
            c.setBorderWidthBottom(0.8f);
            c.setBorderColorBottom(Color.BLACK);
            tabelle.addCell(c);
        }
        tabelle.setHeaderRows(kopfzeilen);
    }

    /**
     * Eine Zeile. Werte können Text, Zahlen oder fertige {@link Phrase}n sein (z. B. mit durchgestrichenen Teilen).
     * null bleibt leer.
     */
    public PdfTabelle zeile(Object... werte) {
        if (werte.length != spalten.size()) {
            throw new IllegalArgumentException("Die Zeile hat " + werte.length + " Werte, die Tabelle " + spalten.size() + " Spalten.");
        }
        for (int i = 0; i < werte.length; i++) {
            Object w = werte[i];
            if (w instanceof PdfFlagge.Land l) w = l.ioc();
            Phrase p = w instanceof Phrase ph ? ph : new Phrase(w == null ? "" : String.valueOf(w), PdfSchrift.normal(SCHRIFT));
            PdfPCell c = zelle(p, spalten.get(i));
            // Flagge als Vektor vor dem Kürzel (07 C5)
            if (werte[i] instanceof PdfFlagge.Land l && PdfFlagge.kannZeichnen(l.ioc())) {
                c.setPaddingLeft(c.getPaddingLeft() + PdfFlagge.BREITE + 3);
                c.setCellEvent(PdfFlagge.zellereignis(l.ioc()));
            }
            c.setBorder(Rectangle.BOTTOM);
            c.setBorderColorBottom(LINIE);
            c.setBorderWidthBottom(0.4f);
            tabelle.addCell(c);
        }
        return this;
    }

    /** Schriftgröße der Zeilen, für Phrasen, die der Aufrufer selbst baut. */
    public static float schriftgroesse() {
        return SCHRIFT;
    }

    PdfPTable element() {
        return tabelle;
    }

    private static PdfPCell zelle(Phrase p, Spalte s) {
        PdfPCell c = new PdfPCell(p);
        c.setHorizontalAlignment(s.ausrichtung() == Ausrichtung.RECHTS ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
        c.setPaddingTop(2);
        c.setPaddingBottom(4);
        c.setPaddingLeft(3);
        c.setPaddingRight(6);
        return c;
    }
}
