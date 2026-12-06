package de.apollon.server.ki;

import de.apollon.server.datei.Tabellendatei;

import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Ein Dokument, das die KI lesen soll (07 Aufgabe I1): PDF, Foto oder Text. Excel wird vorher zu Text, weil die KI
 * Excel nicht direkt liest.
 *
 * @param art       wie das Dokument an die KI geht
 * @param medienart MIME-Typ bei PDF und Foto, sonst null
 * @param daten     Inhalt bei PDF und Foto, sonst null
 * @param text      Inhalt bei Text, sonst null
 * @param name      Dateiname zur Anzeige, darf null sein
 */
public record Dokument(Art art, String medienart, byte[] daten, String text, String name) {

    public enum Art { PDF, BILD, TEXT }

    /** Die API nimmt höchstens 32 MB je Anfrage. Base64 macht ein Drittel mehr daraus. */
    static final int HOECHSTENS_PDF = 20 * 1024 * 1024;
    /** Grenze der API für ein einzelnes Bild. */
    static final int HOECHSTENS_BILD = 5 * 1024 * 1024;
    static final int HOECHSTENS_TEXT = 400_000;

    /** Erkennt die Art an den ersten Bytes, nicht am Namen. */
    public static Dokument aus(byte[] daten, String dateiname) {
        if (daten == null || daten.length == 0) throw new IllegalArgumentException("Die Datei ist leer.");
        String name = dateiname == null ? "" : dateiname.toLowerCase(Locale.ROOT);
        if (beginntMit(daten, "%PDF")) {
            if (daten.length > HOECHSTENS_PDF) {
                throw new IllegalArgumentException("Die PDF-Datei ist zu groß für die KI (höchstens 20 MB). Bitte nur die nötigen Seiten speichern.");
            }
            return new Dokument(Art.PDF, "application/pdf", daten, null, dateiname);
        }
        String bild = bildart(daten);
        if (bild != null) {
            if (daten.length > HOECHSTENS_BILD) {
                throw new IllegalArgumentException("Das Foto ist zu groß für die KI (höchstens 5 MB). Bitte mit kleinerer Auflösung speichern.");
            }
            return new Dokument(Art.BILD, bild, daten, null, dateiname);
        }
        if (name.endsWith(".xlsx") || name.endsWith(".xls") || istExcel(daten)) {
            String csv = Tabellendatei.lies(daten, dateiname).stream()
                    .map(z -> String.join(";", z)).collect(Collectors.joining("\n"));
            return text(csv, dateiname);
        }
        return text(Tabellendatei.alsText(daten), dateiname);
    }

    /** Text, z. B. eine eingefügte E-Mail. */
    public static Dokument text(String text, String name) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("Es ist kein Text da.");
        if (text.length() > HOECHSTENS_TEXT) {
            throw new IllegalArgumentException("Der Text ist zu lang für die KI. Bitte in Teilen einlesen.");
        }
        return new Dokument(Art.TEXT, null, null, text, name);
    }

    private static String bildart(byte[] d) {
        if (d.length > 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8) return "image/jpeg";
        if (d.length > 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
        if (beginntMit(d, "GIF8")) return "image/gif";
        if (d.length > 12 && beginntMit(d, "RIFF") && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') return "image/webp";
        return null;
    }

    private static boolean istExcel(byte[] d) {
        return d.length > 4 && ((d[0] == 'P' && d[1] == 'K') || ((d[0] & 0xFF) == 0xD0 && (d[1] & 0xFF) == 0xCF));
    }

    private static boolean beginntMit(byte[] d, String kennung) {
        if (d.length < kennung.length()) return false;
        for (int i = 0; i < kennung.length(); i++) if (d[i] != kennung.charAt(i)) return false;
        return true;
    }

    /** Ohne Inhalt, damit kein Dokument im Log landet. */
    @Override
    public String toString() {
        return "Dokument[" + art + ", " + name + "]";
    }
}
