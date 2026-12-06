package de.apollon.server.pdf;

import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/**
 * Ein A4-Dokument im Hochformat mit Kopf (Logo und Titel) auf der ersten Seite und einer Fußzeile auf jeder Seite
 * (Titel, Seite x von y, Stand mit Uhrzeit).
 * <p>
 * Das Dokument wird zweimal gesetzt: Der erste Lauf zählt die Seiten, der zweite schreibt "Seite x von y" als
 * normalen Text. So bleibt die Seitenzahl auch beim Auslesen des Textes erhalten. Die Drucksachen sind klein,
 * der doppelte Lauf kostet kaum Zeit.
 */
public final class PdfDokument {

    private static final DateTimeFormatter STAND = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    /**
     * @param untertitel darf null sein
     * @param logo       PNG oder JPEG, darf null sein
     */
    public record Kopf(String titel, String untertitel, byte[] logo, LocalDateTime stand) {
        String standText() {
            return "Stand " + STAND.format(stand) + " Uhr";
        }
    }

    private final Document dokument;
    private final PdfWriter writer;

    private PdfDokument(Document dokument, PdfWriter writer) {
        this.dokument = dokument;
        this.writer = writer;
    }

    /** Setzt das Dokument im Hochformat und liefert die fertige PDF-Datei. */
    public static byte[] erzeuge(Kopf kopf, Consumer<PdfDokument> inhalt) {
        return erzeuge(kopf, false, inhalt);
    }

    /** @param quer Querformat, für breite Tabellen wie das Änderungsprotokoll */
    public static byte[] erzeuge(Kopf kopf, boolean quer, Consumer<PdfDokument> inhalt) {
        int seiten = setze(kopf, quer, true, inhalt, 0).seiten();
        return setze(kopf, quer, true, inhalt, seiten).pdf();
    }

    /**
     * Für Blätter mit eigenem Kopf je Seite, z. B. ein Finalzettel je Match. Der Kopf des Dokuments erscheint nur als
     * Titel im PDF und in der Fußzeile.
     */
    public static byte[] erzeugeBlaetter(Kopf kopf, Consumer<PdfDokument> inhalt) {
        int seiten = setze(kopf, false, false, inhalt, 0).seiten();
        return setze(kopf, false, false, inhalt, seiten).pdf();
    }

    private record Lauf(byte[] pdf, int seiten) {
    }

    private static Lauf setze(Kopf kopf, boolean quer, boolean mitKopf, Consumer<PdfDokument> inhalt, int seitenGesamt) {
        ByteArrayOutputStream puffer = new ByteArrayOutputStream();
        Document d = new Document(quer ? PageSize.A4.rotate() : PageSize.A4, 42, 42, 42, 56);
        PdfWriter w = PdfWriter.getInstance(d, puffer);
        w.setPageEvent(new Fusszeile(kopf, seitenGesamt));
        d.addTitle(kopf.titel());
        d.addCreator("Apollon Neu");
        d.open();
        PdfDokument pdf = new PdfDokument(d, w);
        if (mitKopf) pdf.kopf(kopf);
        inhalt.accept(pdf);
        int seiten = w.getPageNumber();
        d.close();
        return new Lauf(puffer.toByteArray(), seiten);
    }

    private void kopf(Kopf kopf) {
        Paragraph text = new Paragraph();
        text.add(new Paragraph(kopf.titel(), PdfSchrift.fett(16)));
        if (kopf.untertitel() != null && !kopf.untertitel().isBlank()) {
            text.add(new Paragraph(kopf.untertitel(), PdfSchrift.normal(11)));
        }
        text.add(new Paragraph(kopf.standText(), PdfSchrift.grau(8)));
        if (kopf.logo() == null) {
            text.setSpacingAfter(10);
            hinzu(text);
            return;
        }
        PdfPTable t = new PdfPTable(new float[]{1, 6});
        t.setWidthPercentage(100);
        t.setSpacingAfter(10);
        PdfPCell bild;
        try {
            Image logo = Image.getInstance(kopf.logo());
            logo.scaleToFit(56, 56);
            bild = new PdfPCell(logo, false);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        bild.setBorder(Rectangle.NO_BORDER);
        PdfPCell rechts = new PdfPCell();
        rechts.addElement(text);
        rechts.setBorder(Rectangle.NO_BORDER);
        rechts.setVerticalAlignment(Element.ALIGN_MIDDLE);
        t.addCell(bild);
        t.addCell(rechts);
        hinzu(t);
    }

    /** Zwischenüberschrift, z. B. eine Klasse ohne eigene Tabelle. */
    public void ueberschrift(String text) {
        Paragraph p = new Paragraph(text, PdfSchrift.fett(12));
        p.setSpacingBefore(8);
        p.setSpacingAfter(4);
        hinzu(p);
    }

    public void absatz(String text) {
        hinzu(new Paragraph(text, PdfSchrift.normal(10)));
    }

    /** Kleiner grauer Text, z. B. Legende unter einer Liste. */
    public void hinweis(String text) {
        Paragraph p = new Paragraph(text, PdfSchrift.grau(8));
        p.setSpacingBefore(6);
        hinzu(p);
    }

    public void tabelle(PdfTabelle tabelle) {
        hinzu(tabelle.element());
    }

    /** Schema einer Scheibe mit ihren Auflagen als Bild, z. B. für eine Tabellenzelle (07 K3). Kante in Millimetern. */
    public org.openpdf.text.Image auflagenschema(java.util.List<de.apollon.server.planung.ScheibenplanService.Figur> figuren,
                                                 float kanteMm) {
        return PdfAuflagenschema.bild(writer.getDirectContent(), figuren, kanteMm * 72f / 25.4f);
    }

    /** QR-Code im Textfluss, Kantenlänge in Millimetern. */
    public void qr(String text, float kanteMm) {
        hinzu(PdfQr.bild(writer.getDirectContent(), text, kanteMm * 72f / 25.4f));
    }

    /**
     * Zeichnet an feste Stellen der aktuellen Seite, ohne Platz im Textfluss zu brauchen. Bekommt die Zeichenfläche
     * und die Seite (Punkt, Ursprung links unten).
     */
    public void fest(java.util.function.BiConsumer<org.openpdf.text.pdf.PdfContentByte, Rectangle> zeichnen) {
        zeichnen.accept(writer.getDirectContent(), dokument.getPageSize());
    }

    /** Rechter Rand des Satzspiegels in Punkt. */
    public float rechts() {
        return dokument.right();
    }

    /** Bis wohin der Textfluss auf dieser Seite reicht (y in Punkt, von unten). */
    public float position() {
        return writer.getVerticalPosition(true);
    }

    /** Beliebiger Baustein von OpenPDF, z. B. eine eigene Tabelle. */
    public void element(Element e) {
        hinzu(e);
    }

    public void neueSeite() {
        dokument.newPage();
    }

    private void hinzu(Element e) {
        try {
            dokument.add(e);
        } catch (DocumentException ex) {
            throw new IllegalStateException("Das PDF konnte nicht erstellt werden.", ex);
        }
    }

    /** Titel links, Seite und Stand rechts, auf jeder Seite. */
    private static final class Fusszeile extends PdfPageEventHelper {
        private final Kopf kopf;
        private final int seitenGesamt;

        Fusszeile(Kopf kopf, int seitenGesamt) {
            this.kopf = kopf;
            this.seitenGesamt = seitenGesamt;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            float y = document.bottom() - 24;
            int seite = writer.getPageNumber();
            String rechts = "Seite " + seite + " von " + (seitenGesamt > 0 ? seitenGesamt : seite) + ", " + kopf.standText();
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_LEFT,
                    new Phrase(kopf.titel(), PdfSchrift.grau(8)), document.left(), y, 0);
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                    new Phrase(rechts, PdfSchrift.grau(8)), document.right(), y, 0);
        }
    }
}
