package de.apollon.server.pdf;

import org.openpdf.text.Font;
import org.openpdf.text.pdf.BaseFont;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/**
 * Schriften für alle PDF-Dateien. Liberation Sans (SIL Open Font License) kommt aus {@code openpdf-fonts-extra}
 * und wird eingebettet, damit jedes Gerät das PDF gleich zeigt und alle Umlaute stimmen. Nichts aus dem Internet.
 */
public final class PdfSchrift {

    static final Color GRAU = new Color(90, 90, 90);

    private static final BaseFont NORMAL = lade("LiberationSans-Regular.ttf");
    private static final BaseFont FETT = lade("LiberationSans-Bold.ttf");

    private PdfSchrift() {
    }

    public static Font normal(float groesse) {
        return new Font(NORMAL, groesse);
    }

    public static Font fett(float groesse) {
        return new Font(FETT, groesse);
    }

    public static Font grau(float groesse) {
        return new Font(NORMAL, groesse, Font.NORMAL, GRAU);
    }

    public static Font durchgestrichen(float groesse) {
        return new Font(NORMAL, groesse, Font.STRIKETHRU);
    }

    static BaseFont basis() {
        return NORMAL;
    }

    static BaseFont fettBasis() {
        return FETT;
    }

    private static BaseFont lade(String datei) {
        try (InputStream in = PdfSchrift.class.getResourceAsStream("/liberation/" + datei)) {
            if (in == null) throw new IllegalStateException("Schrift " + datei + " fehlt im Programm.");
            return BaseFont.createFont(datei, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, in.readAllBytes(), null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
