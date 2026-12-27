package de.apollon.server.druck;

/** Dateinamen für Drucksachen, ohne Zeichen, die Windows nicht erlaubt. */
public final class Dateiname {

    private Dateiname() {
    }

    public static String sauber(String text) {
        String s = (text == null ? "" : text).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
        // Punkt am Ende schneidet Windows ab, führende Punkte verstecken die Datei
        return s.replaceAll("^\\.+|\\.+$", "").trim();
    }
}
