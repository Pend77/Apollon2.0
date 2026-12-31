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
        return zweimal(kopf, new Format(quer, true, 42, 56), inhalt);
    }

    /**
     * Für Blätter mit eigenem Kopf je Seite, z. B. ein Finalzettel je Match. Der Kopf des Dokuments erscheint nur als
     * Titel im PDF und in der Fußzeile.
     */
    public static byte[] erzeugeBlaetter(Kopf kopf, Consumer<PdfDokument> inhalt) {
        return zweimal(kopf, new Format(false, false, 42, 56), inhalt);
    }

    /** Passt dieser Inhalt bei {@link #erzeugeBlaetter} auf eine einzige Seite? */
    public static boolean passtAufEinBlatt(Kopf kopf, Consumer<PdfDokument> inhalt) {
        return setze(kopf, new Format(false, false, 42, 56), inhalt, 0).seiten() == 1;
    }

    /** Wie {@link #erzeugeBlaetter}, aber quer und mit schmalem Rand, damit ein Schießzettel auf ein Blatt passt (14 M10). */
    public static byte[] erzeugeQuerblaetter(Kopf kopf, Consumer<PdfDokument> inhalt) {
        return zweimal(kopf, new Format(true, false, 23, 38), inhalt);
    }

    /** Blätter mit so wenig Rand wie möglich, z. B. der Meldezettel mit 14 kleinen Zetteln (19 M24). */
    public static byte[] erzeugeDichteBlaetter(Kopf kopf, Consumer<PdfDokument> inhalt) {
        return zweimal(kopf, new Format(false, false, 28, 34), inhalt);
    }

    /** Karten zum Ausschneiden im Querformat, ohne Rand und Fußzeile. Gezeichnet wird mit {@link #fest}. */
    public static byte[] erzeugeKarten(Kopf kopf, Consumer<PdfDokument> inhalt) {
        return zweimal(kopf, new Format(true, false, 0, 0), inhalt);
    }

    /** @param rand links, rechts und oben in Punkt, unten steht die Fußzeile. Unten 0 heißt ohne Fußzeile. */
    private record Format(boolean quer, boolean mitKopf, float rand, float unten) {
    }

    private static byte[] zweimal(Kopf kopf, Format format, Consumer<PdfDokument> inhalt) {
        int seiten = setze(kopf, format, inhalt, 0).seiten();
        return setze(kopf, format, inhalt, seiten).pdf();
    }

    private record Lauf(byte[] pdf, int seiten) {
    }

    private static Lauf setze(Kopf kopf, Format f, Consumer<PdfDokument> inhalt, int seitenGesamt) {
        ByteArrayOutputStream puffer = new ByteArrayOutputStream();
        Document d = new Document(f.quer() ? PageSize.A4.rotate() : PageSize.A4, f.rand(), f.rand(), f.rand(), f.unten());
        PdfWriter w = PdfWriter.getInstance(d, puffer);
        if (f.unten() > 0) w.setPageEvent(new Fusszeile(kopf, seitenGesamt));
        d.addTitle(kopf.titel());
        d.addCreator("Apollon Neu");
        d.open();
        PdfDokument pdf = new PdfDokument(d, w);
        if (f.mitKopf()) pdf.kopf(kopf);
        inhalt.accept(pdf);
        int seiten = w.getPageNumber();
        d.close();
        return new Lauf(puffer.toByteArray(), seiten);
    }

    private void kopf(Kopf kopf) {
        kopf(kopf.titel(), kopf.untertitel(), kopf.standText(), kopf.logo());
    }

    private void kopf(String titel, String untertitel, String stand, byte[] logobild) {
        Paragraph text = new Paragraph();
        text.add(new Paragraph(titel, PdfSchrift.fett(16)));
        if (untertitel != null && !untertitel.isBlank()) {
            text.add(new Paragraph(untertitel, PdfSchrift.normal(11)));
        }
        if (stand != null) text.add(new Paragraph(stand, PdfSchrift.grau(8)));
        if (logobild == null) {
            text.setSpacingAfter(10);
            hinzu(text);
            return;
        }
        PdfPTable t = new PdfPTable(new float[]{1, 6});
        t.setWidthPercentage(100);
        t.setSpacingAfter(10);
        PdfPCell bild;
        try {
            Image logo = Image.getInstance(logobild);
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

    /** Kopf eines einzelnen Blattes mit Titel, Untertitel und Logo, z. B. je Verein (14 M10). */
    public void blattkopf(String titel, String untertitel, byte[] logo) {
        kopf(titel, untertitel, null, logo);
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

    /** Kurze Tabelle, die nicht über zwei Seiten gehen soll. Ist sie länger als eine Seite, wird sie doch geteilt. */
    public void zusammen(PdfTabelle tabelle) {
        PdfPTable t = tabelle.element();
        t.setKeepTogether(true);
        hinzu(t);
    }

    /** Schema einer Scheibe mit ihren Auflagen als Bild, z. B. für eine Tabellenzelle (07 K3). Kante in Millimetern. */
    public org.openpdf.text.Image auflagenschema(java.util.List<de.apollon.server.planung.ScheibenplanService.Figur> figuren,
                                                 float kanteMm) {
        return PdfAuflagenschema.bild(writer.getDirectContent(), figuren, kanteMm * 72f / 25.4f);
    }

    /**
     * QR-Code als Tabellenzelle ohne Rahmen, Kante in Millimetern. Als Zelle, weil OpenPDF ein Bild im Text einer Zelle
     * auf deren volle Breite zieht und es weglässt, wenn es dann zu hoch ist.
     */
    public PdfPCell qrZelle(String text, float kanteMm) {
        PdfPCell c = new PdfPCell(PdfQr.bild(writer.getDirectContent(), text, kanteMm * 72f / 25.4f), false);
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(0);
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        return c;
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
            float y = document.bottom() - Math.min(24, document.bottomMargin() - 18);
            int seite = writer.getPageNumber();
            String rechts = "Seite " + seite + " von " + (seitenGesamt > 0 ? seitenGesamt : seite) + ", " + kopf.standText();
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_LEFT,
                    new Phrase(kopf.titel(), PdfSchrift.grau(8)), document.left(), y, 0);
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                    new Phrase(rechts, PdfSchrift.grau(8)), document.right(), y, 0);
        }
    }
}
