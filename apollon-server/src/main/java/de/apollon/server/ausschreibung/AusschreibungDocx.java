package de.apollon.server.ausschreibung;

import de.apollon.domain.ausschreibung.Ausschreibung;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Schreibt eine Ausschreibung als Word-Datei (11 L3, 04 Nr. 65). Dieselben Abschnitte wie die Textdatei. */
final class AusschreibungDocx {

    private AusschreibungDocx() {
    }

    static byte[] datei(Ausschreibung a) {
        try (XWPFDocument d = new XWPFDocument(); ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            absatz(d, a.titel(), 18, true, 0, 200);
            for (Ausschreibung.Abschnitt ab : a.abschnitte()) {
                absatz(d, ab.ueberschrift(), 13, true, 200, 60).setKeepNext(true);
                for (String z : ab.zeilen()) absatz(d, z, 11, false, 0, 60);
            }
            d.write(aus);
            return aus.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static XWPFParagraph absatz(XWPFDocument d, String text, int groesse, boolean fett, int davor, int danach) {
        XWPFParagraph p = d.createParagraph();
        p.setSpacingBefore(davor);
        p.setSpacingAfter(danach);
        XWPFRun r = p.createRun();
        r.setFontFamily("Arial");
        r.setFontSize(groesse);
        r.setBold(fett);
        // Zeilenumbrüche aus mehrzeiligen Feldern (Anschrift, Texte) bleiben erhalten
        String[] zeilen = text.split("\\R", -1);
        for (int i = 0; i < zeilen.length; i++) {
            if (i > 0) r.addBreak();
            r.setText(zeilen[i]);
        }
        return p;
    }
}
