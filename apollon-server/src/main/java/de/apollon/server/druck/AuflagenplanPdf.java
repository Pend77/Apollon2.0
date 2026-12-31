package de.apollon.server.druck;

import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfSchrift;
import de.apollon.server.pdf.PdfTabelle;
import org.openpdf.text.Element;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Auflagenplan für die Helfer als PDF (07 K3). A4 quer, oben der Bedarf je Auflage und Startgruppe, dann je
 * Startgruppe vier Scheiben je Zeile mit Schema, Auflagen und Umbau. Groß gesetzt, damit man ihn aus einem Meter
 * Abstand lesen kann.
 */
@Service
@Transactional(readOnly = true)
public class AuflagenplanPdf {

    static final int JE_ZEILE = 4;
    private static final DateTimeFormatter WANN = DateTimeFormatter.ofPattern("EEEE, d. MMMM, HH:mm 'Uhr'", Locale.GERMAN);

    private final AuflagenplanService plan;
    private final de.apollon.server.logo.LogoService logos;

    public AuflagenplanPdf(AuflagenplanService plan, de.apollon.server.logo.LogoService logos) {
        this.logos = logos;
        this.plan = plan;
    }

    public byte[] erzeuge(long turnierId) {
        AuflagenplanService.Daten d = plan.daten(turnierId);
        return PdfDokument.erzeuge(new PdfDokument.Kopf("Auflagenplan für die Helfer", d.untertitel(), logos.bytes(turnierId),
                LocalDateTime.now()), true, pdf -> {
            if (d.startgruppen().isEmpty()) {
                pdf.absatz("Es hat noch niemand eine " + d.scheibenwort() + ". Bitte zuerst den Scheibenplan erstellen.");
                return;
            }
            pdf.tabelle(bedarf(d));
            pdf.hinweis("Höchstens = so viele Auflagen jeder Art liegen bereit, wenn zwischen den Startgruppen umgebaut "
                    + "wird. Dazu Ersatz.");
            boolean erste = true;
            for (AuflagenplanService.Startgruppe g : d.startgruppen()) {
                if (!erste || d.startgruppen().size() > 1) pdf.neueSeite();
                erste = false;
                pdf.ueberschrift(titel(g));
                if (d.schiessleitung() != null) pdf.element(schiessleitung(d));
                pdf.element(scheiben(pdf, d, g));
                if (!g.umbauDanach().isEmpty()) {
                    pdf.ueberschrift("Umbau nach der " + g.nummer() + ". Startgruppe");
                    for (String u : g.umbauDanach()) pdf.element(new Paragraph(u, PdfSchrift.normal(12)));
                }
            }
        });
    }

    public String dateiname(long turnierId) {
        String sauber = plan.daten(turnierId).turnier().replaceAll("[\\/:*?\"<>|]", " ").replaceAll("\s+", " ").trim();
        return "Auflagenplan " + sauber + ".pdf";
    }

    private static PdfTabelle bedarf(AuflagenplanService.Daten d) {
        int n = d.startgruppen().size();
        List<PdfTabelle.Spalte> spalten = new ArrayList<>();
        spalten.add(PdfTabelle.text("Auflage", 30));
        for (AuflagenplanService.Startgruppe g : d.startgruppen()) spalten.add(PdfTabelle.zahl(g.nummer() + ". Startgruppe", 12));
        spalten.add(PdfTabelle.zahl("Höchstens", 12));
        PdfTabelle t = new PdfTabelle("Wie viele Auflagen werden gebraucht?", spalten.toArray(PdfTabelle.Spalte[]::new));
        for (AuflagenplanService.Bedarf b : d.bedarf()) {
            Object[] zeile = new Object[n + 2];
            zeile[0] = b.kurz().equals(b.auflage()) ? b.auflage() : b.auflage() + " (" + b.kurz() + ")";
            for (int i = 0; i < n; i++) zeile[i + 1] = b.jeStartgruppe().get(i);
            zeile[n + 1] = b.hoechstens();
            t.zeile(zeile);
        }
        return t;
    }

    /** Auf welcher Seite die Schießleitung steht (09 K6), links oder rechts über den Scheiben. */
    static Paragraph schiessleitung(AuflagenplanService.Daten d) {
        boolean links = "LINKS".equals(d.schiessleitung());
        Paragraph p = new Paragraph(links ? "◄ Schießleitung bei " + d.scheibenwort() + " 1, größte Entfernung"
                : "Größte Entfernung, Schießleitung bei der letzten " + d.scheibenwort() + " ►", PdfSchrift.fett(12));
        p.setAlignment(links ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
        p.setSpacingAfter(2);
        return p;
    }

    private static String titel(AuflagenplanService.Startgruppe g) {
        String t = g.titel() != null && !g.titel().isBlank() ? g.titel() : g.nummer() + ". Startgruppe";
        return g.startzeit() == null ? t : t + ", " + WANN.format(g.startzeit());
    }

    /**
     * Steht die Schießleitung rechts, liegt die letzte Scheibe oben rechts unter ihr und die Reihen laufen von rechts (13 B8).
     * Vor einer kurzen Reihe bleiben die freien Plätze links.
     */
    static <T> List<T> reihenfolge(List<T> scheiben, boolean rechts) {
        if (!rechts) return scheiben;
        List<T> out = new ArrayList<>();
        for (int bis = scheiben.size(); bis > 0; bis -= JE_ZEILE) {
            for (int i = 0; i < JE_ZEILE - bis; i++) out.add(null);
            out.addAll(scheiben.subList(Math.max(0, bis - JE_ZEILE), bis));
        }
        return out;
    }

    private static PdfPTable scheiben(PdfDokument pdf, AuflagenplanService.Daten d, AuflagenplanService.Startgruppe g) {
        PdfPTable tab = new PdfPTable(JE_ZEILE);
        tab.setWidthPercentage(100);
        tab.setSpacingBefore(4);
        // Freie Zellen am Ende der Reihe ohne Rahmen
        tab.getDefaultCell().setBorder(Rectangle.NO_BORDER);
        for (AuflagenplanService.Scheibe s : reihenfolge(g.scheiben(), "RECHTS".equals(d.schiessleitung()))) {
            if (s == null) {
                tab.addCell("");
                continue;
            }
            PdfPCell c = new PdfPCell();
            c.setBorder(Rectangle.BOX);
            c.setBorderWidth(0.6f);
            c.setPadding(6);
            String kopf = d.scheibenwort() + " " + s.nummer() + (s.entfernung() == null ? "" : ", " + s.entfernung() + " " + d.entfernungEinheit());
            Paragraph titel = new Paragraph(kopf, PdfSchrift.fett(16));
            titel.setSpacingAfter(6);
            c.addElement(titel);
            var bild = pdf.auflagenschema(s.figuren(), 48);
            bild.setAlignment(Element.ALIGN_CENTER);
            c.addElement(bild);
            for (String a : s.auflagen()) c.addElement(new Paragraph(a, PdfSchrift.normal(11)));
            if (s.umbau() != null) {
                c.addElement(new Paragraph("Danach umbauen: " + s.umbau(), PdfSchrift.fett(11)));
            }
            tab.addCell(c);
        }
        tab.completeRow();
        return tab;
    }
}
