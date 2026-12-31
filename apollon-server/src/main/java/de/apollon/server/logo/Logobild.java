package de.apollon.server.logo;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

/**
 * Prüft ein hochgeladenes Logo am Inhalt, nicht am Dateinamen, und schreibt es neu (14 M13). So bleibt nichts übrig, was
 * kein Bild ist, auch keine Angaben zu Kamera und Ort aus einem Foto.
 *
 * @param typ PNG oder JPEG
 */
public record Logobild(String typ, byte[] daten, int breite, int hoehe) {

    /** Längste Kante. Reicht im Druck für 5 cm bei 300 Punkten je Zoll. */
    static final int KANTE = 600;
    static final int HOECHSTENS_BYTES = 20 * 1024 * 1024;
    /** Gegen Dateien, die klein aussehen und ausgepackt den Speicher füllen. */
    private static final long HOECHSTENS_PUNKTE = 50_000_000;

    public String mediatyp() {
        return "PNG".equals(typ) ? "image/png" : "image/jpeg";
    }

    static Logobild aus(byte[] datei) {
        return aus(datei, KANTE);
    }

    /** @param kante längste Kante nach dem Verkleinern, für Urkunden größer als für Logos (14 M14) */
    public static Logobild aus(byte[] datei, int kante) {
        if (datei == null || datei.length == 0) throw new IllegalArgumentException("Die Datei ist leer.");
        if (datei.length > HOECHSTENS_BYTES) throw new IllegalArgumentException("Das Bild ist zu groß, höchstens 20 MB.");
        String typ = typ(datei);
        BufferedImage bild = verkleinert(lies(datei, typ), "PNG".equals(typ), kante);
        return new Logobild(typ, schreibe(bild, typ, 0.92f), bild.getWidth(), bild.getHeight());
    }

    /** Foto eines Papierzettels (13 B9), immer JPEG und kleiner gespeichert als ein Logo. */
    public static Logobild foto(byte[] datei, int kante, float qualitaet) {
        if (datei == null || datei.length < 4 || (datei[0] & 0xFF) != 0xFF || (datei[1] & 0xFF) != 0xD8) {
            throw new IllegalArgumentException("Das ist kein Foto. Bitte den Zettel noch einmal aufnehmen.");
        }
        BufferedImage bild = verkleinert(lies(datei, "JPEG"), false, kante);
        return new Logobild("JPEG", schreibe(bild, "JPEG", qualitaet), bild.getWidth(), bild.getHeight());
    }

    private static String typ(byte[] d) {
        if (d.length > 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "PNG";
        if (d.length > 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) return "JPEG";
        String anfang = new String(d, 0, Math.min(d.length, 1000), java.nio.charset.StandardCharsets.UTF_8).toLowerCase(java.util.Locale.ROOT);
        if (anfang.contains("<svg")) {
            throw new IllegalArgumentException("SVG-Dateien nimmt Apollon nicht an, sie können Programme enthalten. Bitte das Logo als PNG speichern.");
        }
        throw new IllegalArgumentException("Das ist kein PNG und kein JPEG. Bitte das Logo in einem dieser Formate speichern.");
    }

    private static BufferedImage lies(byte[] datei, String typ) {
        try (ImageInputStream ein = ImageIO.createImageInputStream(new ByteArrayInputStream(datei))) {
            Iterator<ImageReader> leser = ImageIO.getImageReadersByFormatName(typ);
            ImageReader r = leser.next();
            try {
                r.setInput(ein, true, true);
                if ((long) r.getWidth(0) * r.getHeight(0) > HOECHSTENS_PUNKTE) {
                    throw new IllegalArgumentException("Das Bild hat zu viele Bildpunkte. Bitte vorher verkleinern.");
                }
                return r.read(0);
            } finally {
                r.dispose();
            }
        } catch (IllegalArgumentException e) {
            if (e.getMessage() != null && e.getMessage().startsWith("Das Bild hat")) throw e;
            throw unlesbar();
        } catch (IOException | RuntimeException e) {
            throw unlesbar();
        }
    }

    private static IllegalArgumentException unlesbar() {
        return new IllegalArgumentException("Das Bild lässt sich nicht lesen. Ist die Datei beschädigt? Ein JPEG für den Druck (CMYK) bitte als PNG speichern.");
    }

    /** Halbiert schrittweise, das bleibt schärfer als ein großer Sprung. Kleine Bilder werden nie vergrößert. */
    private static BufferedImage verkleinert(BufferedImage b, boolean durchsichtig, int kante) {
        double f = Math.min(1, (double) kante / Math.max(b.getWidth(), b.getHeight()));
        int zielB = Math.max(1, (int) Math.round(b.getWidth() * f));
        int zielH = Math.max(1, (int) Math.round(b.getHeight() * f));
        BufferedImage bild = b;
        do {
            int breite = Math.max(zielB, bild.getWidth() / 2);
            int hoehe = Math.max(zielH, bild.getHeight() / 2);
            BufferedImage neu = new BufferedImage(breite, hoehe, durchsichtig ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
            Graphics2D g = neu.createGraphics();
            if (!durchsichtig) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, breite, hoehe);
            }
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(bild, 0, 0, breite, hoehe, null);
            g.dispose();
            bild = neu;
        } while (bild.getWidth() > zielB || bild.getHeight() > zielH);
        return bild;
    }

    private static byte[] schreibe(BufferedImage bild, String typ, float qualitaet) {
        try (ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            ImageWriter w = ImageIO.getImageWritersByFormatName(typ).next();
            try (var strom = ImageIO.createImageOutputStream(aus)) {
                w.setOutput(strom);
                ImageWriteParam p = w.getDefaultWriteParam();
                if ("JPEG".equals(typ)) {
                    p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    p.setCompressionQuality(qualitaet);
                }
                w.write(null, new IIOImage(bild, null, null), p);
            } finally {
                w.dispose();
            }
            return aus.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Logo nicht speicherbar", e);
        }
    }
}
