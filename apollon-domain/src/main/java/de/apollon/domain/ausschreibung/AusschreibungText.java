package de.apollon.domain.ausschreibung;

import java.nio.charset.StandardCharsets;

/**
 * Schreibt eine Ausschreibung als Textdatei (11 L3 Punkt 5): UTF-8 mit BOM und Windows-Zeilenenden, damit der
 * Editor unter Windows die Umlaute zeigt.
 */
public final class AusschreibungText {

    private static final String NL = "\r\n";

    private AusschreibungText() {
    }

    public static String text(Ausschreibung a) {
        StringBuilder sb = new StringBuilder();
        sb.append(a.titel()).append(NL).append("=".repeat(a.titel().length())).append(NL);
        for (Ausschreibung.Abschnitt ab : a.abschnitte()) {
            sb.append(NL).append(ab.ueberschrift()).append(NL).append("-".repeat(ab.ueberschrift().length())).append(NL);
            for (String z : ab.zeilen()) sb.append(z).append(NL);
        }
        return sb.toString();
    }

    /** Die Datei mit BOM. */
    public static byte[] datei(Ausschreibung a) {
        byte[] text = text(a).getBytes(StandardCharsets.UTF_8);
        byte[] mit = new byte[text.length + 3];
        mit[0] = (byte) 0xEF;
        mit[1] = (byte) 0xBB;
        mit[2] = (byte) 0xBF;
        System.arraycopy(text, 0, mit, 3, text.length);
        return mit;
    }
}
