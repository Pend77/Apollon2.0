package de.apollon.server.stil;

/**
 * Stil für Oberfläche und Monitor (22 N1). Beide lassen sich getrennt umschalten. {@code eigen = false} heißt Standard,
 * die Werte des eigenen Stils bleiben dabei gemerkt.
 */
public record Stil(Oberflaeche oberflaeche, Monitor monitor) {

    /** Nur Schriften, die Windows mitbringt, alle mit gleich hohen Ziffern (Georgia hat das nicht). Fehlt eine auf dem Tablet, nimmt der Browser die nächste ähnliche. */
    public enum Schriftart {
        SYSTEM("Standard", "system-ui, -apple-system, \"Segoe UI\", Roboto, \"Helvetica Neue\", Arial, sans-serif"),
        ARIAL("Arial", "Arial, \"Liberation Sans\", Helvetica, sans-serif"),
        VERDANA("Verdana", "Verdana, \"DejaVu Sans\", Geneva, sans-serif"),
        TREBUCHET("Trebuchet", "\"Trebuchet MS\", \"Segoe UI\", sans-serif"),
        CAMBRIA("Cambria", "Cambria, \"Noto Serif\", \"Times New Roman\", serif");

        final String text;
        final String css;

        Schriftart(String text, String css) {
            this.text = text;
            this.css = css;
        }
    }

    public enum Stufe {
        NORMAL("Normal", "1"), GROSS("Groß", "1.1"), SEHR_GROSS("Sehr groß", "1.2");

        final String text;
        final String faktor;

        Stufe(String text, String faktor) {
            this.text = text;
            this.faktor = faktor;
        }
    }

    /** @param akzent Farbe für Knöpfe und Links */
    public record Oberflaeche(boolean eigen, String akzent, String grund, Schriftart schriftart, Stufe stufe) {
        static final Oberflaeche STANDARD = new Oberflaeche(false, "#0062cc", "#f2f2f7", Schriftart.SYSTEM, Stufe.NORMAL);

        boolean standardfarben() {
            return akzent.equals(STANDARD.akzent) && grund.equals(STANDARD.grund);
        }
    }

    public record Monitor(boolean eigen, String grund, String karte, String text, String ueberschrift, String hervorhebung, Stufe stufe) {
        static final Monitor STANDARD = new Monitor(false, "#0b0f17", "#151b26", "#f5f7fa", "#7cbcff", "#ffd60a", Stufe.NORMAL);

        boolean standardfarben() {
            return new Monitor(false, grund, karte, text, ueberschrift, hervorhebung, Stufe.NORMAL).equals(STANDARD);
        }
    }

    public static final Stil STANDARD = new Stil(Oberflaeche.STANDARD, Monitor.STANDARD);

    /** Prüft jeden Wert, auch die eines ausgeschalteten Stils. Nur so kommt nichts anderes als Farben in {@code /stil.css}. */
    Stil geprueft() {
        if (oberflaeche == null || monitor == null) throw new IllegalArgumentException("Es fehlen Angaben zum Stil. Bitte die Seite neu laden.");
        Oberflaeche o = oberflaeche;
        Monitor m = monitor;
        if (o.schriftart == null) throw new IllegalArgumentException("Welche Schriftart soll es sein?");
        if (o.stufe == null || m.stufe == null) throw new IllegalArgumentException("Wie groß soll die Schrift sein?");
        return new Stil(new Oberflaeche(o.eigen, farbe(o.akzent), farbe(o.grund), o.schriftart, o.stufe),
                new Monitor(m.eigen, farbe(m.grund), farbe(m.karte), farbe(m.text), farbe(m.ueberschrift), farbe(m.hervorhebung), m.stufe));
    }

    private static String farbe(String s) {
        return Farbe.aus(s).hex();
    }
}
