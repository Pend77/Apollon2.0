package de.apollon.server.stil;

import java.util.Locale;
import java.util.regex.Pattern;

/** Eine Farbe als {@code #rrggbb}, mit Mischen und Kontrast nach WCAG 2.1. */
record Farbe(int r, int g, int b) {

    static final Farbe SCHWARZ = new Farbe(0, 0, 0);
    static final Farbe WEISS = new Farbe(255, 255, 255);
    private static final Pattern FORM = Pattern.compile("#[0-9a-fA-F]{6}");

    static boolean gueltig(String s) {
        return s != null && FORM.matcher(s).matches();
    }

    static Farbe aus(String s) {
        if (!gueltig(s)) throw new IllegalArgumentException("Eine Farbe besteht aus # und sechs Zeichen, zum Beispiel #0062cc.");
        int n = Integer.parseInt(s.substring(1), 16);
        return new Farbe(n >> 16, n >> 8 & 0xFF, n & 0xFF);
    }

    String hex() {
        return String.format(Locale.ROOT, "#%02x%02x%02x", r, g, b);
    }

    /** @param anteil so viel kommt von der anderen Farbe, 0 bis 1 */
    Farbe mit(Farbe andere, double anteil) {
        return new Farbe(misch(r, andere.r, anteil), misch(g, andere.g, anteil), misch(b, andere.b, anteil));
    }

    private static int misch(int a, int b, double anteil) {
        return (int) Math.round(a + (b - a) * anteil);
    }

    private double leuchtdichte() {
        return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b);
    }

    private static double linear(int wert) {
        double c = wert / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** 1 (gleich) bis 21 (Schwarz auf Weiß). */
    double kontrast(Farbe andere) {
        double x = leuchtdichte();
        double y = andere.leuchtdichte();
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    /** Schwarz oder Weiß, was auf dieser Farbe besser zu lesen ist. Eins von beiden erreicht immer mindestens 4,5. */
    Farbe schriftDarauf() {
        return kontrast(WEISS) >= kontrast(SCHWARZ) ? WEISS : SCHWARZ;
    }
}
