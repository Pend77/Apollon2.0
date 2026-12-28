package de.apollon.server.stil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Rechnet aus den wenigen Werten eines Stils alle Token für {@code /stil.css} und prüft, ob sich alles lesen lässt (22 N1).
 * Die Token des Standards stehen in {@code design.css} und hier, {@code StilTest} vergleicht beide.
 */
final class StilCss {

    /** Kleinster Kontrast für Text nach WCAG AA. */
    static final double LESBAR = 4.5;

    private static final Farbe FLAECHE = Farbe.WEISS;
    /** Feste Schriftfarben, die auf dem Hintergrund stehen: normal, leise, grün, orange, rot. */
    private static final List<Farbe> FEST = farben("#1c1c1e", "#5f5f66", "#1e7b34", "#a45800", "#c4281c");
    /** Auf dem Monitor: aufgestiegen, abgestiegen, Stechen. Erst für dunkle, dann für helle Karten. */
    private static final List<Farbe> DUNKLE_KARTE = farben("#4cd471", "#ff6b6b", "#ffad42");
    private static final List<Farbe> HELLE_KARTE = farben("#1e7b34", "#c4281c", "#a45800");

    private StilCss() {
    }

    private static List<Farbe> farben(String... hex) {
        return java.util.Arrays.stream(hex).map(Farbe::aus).toList();
    }

    /** Leer, solange beide Karten auf „Standard“ stehen. */
    static String css(Stil s) {
        StringBuilder b = new StringBuilder();
        // Druckansichten behalten den Standard auch am Bildschirm, der Monitor hat seine eigenen Token
        if (s.oberflaeche().eigen()) regel(b, ":root:not(:has(app-druckansicht, app-monitor, app-liga-monitor))", token(s.oberflaeche()));
        if (s.monitor().eigen()) {
            Map<String, String> t = token(s.monitor());
            String orange = t.remove("--ds-orange");
            regel(b, ":root", t);
            if (orange != null) regel(b, ".ds.ds-monitor", Map.of("--ds-orange", orange));
        }
        return b.toString();
    }

    private static void regel(StringBuilder b, String wo, Map<String, String> token) {
        b.append(wo).append(" {\n");
        token.forEach((k, v) -> b.append("  ").append(k).append(": ").append(v).append(";\n"));
        b.append("}\n");
    }

    static Map<String, String> token(Stil.Oberflaeche o) {
        Farbe akzent = Farbe.aus(o.akzent());
        Farbe schrift = akzent.schriftDarauf();
        Map<String, String> t = new LinkedHashMap<>();
        t.put("--ds-akzent", o.akzent());
        t.put("--ds-fuellung", o.akzent());
        // Unter der Maus rückt der Knopf von seiner Schrift weg, so bleibt sie lesbar
        t.put("--ds-fuellung-aktiv", o.standardfarben() ? "#0051a8" : akzent.mit(schrift == Farbe.WEISS ? Farbe.SCHWARZ : Farbe.WEISS, 0.17).hex());
        t.put("--ds-auf-fuellung", schrift.hex());
        t.put("--ds-getoent", o.standardfarben() ? "#e1ecf9" : getoent(akzent).hex());
        t.put("--ds-grund", o.grund());
        t.put("--ds-schriftart", o.schriftart().css);
        t.put("--ds-stufe", o.stufe().faktor);
        return t;
    }

    private static Farbe getoent(Farbe akzent) {
        return FLAECHE.mit(akzent, 0.12);
    }

    static Map<String, String> token(Stil.Monitor m) {
        Map<String, String> t = new LinkedHashMap<>();
        t.put("--mo-grund", m.grund());
        t.put("--mo-karte", m.karte());
        t.put("--mo-text", m.text());
        t.put("--mo-ueberschrift", m.ueberschrift());
        t.put("--mo-hervorhebung", m.hervorhebung());
        t.put("--mo-stufe", m.stufe().faktor);
        if (m.standardfarben()) {
            t.putAll(MONITOR_STANDARD);
            return t;
        }
        Farbe grund = Farbe.aus(m.grund());
        Farbe karte = Farbe.aus(m.karte());
        Farbe text = Farbe.aus(m.text());
        Farbe hervor = Farbe.aus(m.hervorhebung());
        Farbe leise = leise(text, grund, karte);
        List<Farbe> fest = fest(karte);
        t.put("--mo-karte-2", m.karte());
        t.put("--mo-kraeftig", m.text());
        t.put("--mo-leise", leise.hex());
        t.put("--mo-leise-2", leise.hex());
        t.put("--mo-linie", grund.mit(text, 0.18).hex());
        t.put("--mo-linie-karte", karte.mit(text, 0.12).hex());
        t.put("--mo-auf-hervorhebung", hervor.schriftDarauf().hex());
        t.put("--mo-lauf", lauf(karte, hervor, text, leise).hex());
        t.put("--mo-hoch", fest.get(0).hex());
        t.put("--mo-runter", fest.get(1).hex());
        t.put("--mo-gleich", leise.hex());
        t.put("--mo-ueberschrift-liga", m.ueberschrift());
        t.put("--ds-orange", fest.get(2).hex());
        return t;
    }

    static final Map<String, String> MONITOR_STANDARD = Map.ofEntries(Map.entry("--mo-karte-2", "#1d2533"), Map.entry("--mo-kraeftig", "#ffffff"),
            Map.entry("--mo-leise", "#a9b6c9"), Map.entry("--mo-leise-2", "#9aa6b8"), Map.entry("--mo-linie", "#2f3b50"),
            Map.entry("--mo-linie-karte", "#263042"), Map.entry("--mo-auf-hervorhebung", "#0b0f17"), Map.entry("--mo-lauf", "#3a3110"),
            Map.entry("--mo-hoch", "#4cd471"), Map.entry("--mo-runter", "#ff6b6b"), Map.entry("--mo-gleich", "#8a97ab"));

    /** Vereine und Zwischenwerte: zurückhaltender als der Text, aber nur so weit, wie es lesbar bleibt. */
    private static Farbe leise(Farbe text, Farbe grund, Farbe karte) {
        for (double a = 0.32; a > 0; a -= 0.04) {
            Farbe f = text.mit(karte, a);
            if (f.kontrast(grund) >= LESBAR && f.kontrast(karte) >= LESBAR) return f;
        }
        return text;
    }

    /** Grund eines laufenden Matches: ein Hauch der Hervorhebung, solange alle Schrift darauf lesbar bleibt. */
    private static Farbe lauf(Farbe karte, Farbe hervor, Farbe text, Farbe leise) {
        for (double a = 0.2; a > 0; a -= 0.02) {
            Farbe f = karte.mit(hervor, a);
            if (List.of(hervor, text, leise).stream().allMatch(s -> s.kontrast(f) >= LESBAR)) return f;
        }
        return karte;
    }

    private static List<Farbe> fest(Farbe karte) {
        return schlechtester(DUNKLE_KARTE, karte) >= schlechtester(HELLE_KARTE, karte) ? DUNKLE_KARTE : HELLE_KARTE;
    }

    private static double schlechtester(List<Farbe> schrift, Farbe grund) {
        return schrift.stream().mapToDouble(f -> f.kontrast(grund)).min().orElseThrow();
    }

    /** Was sich schlecht liest, als Satz für den Anwender. Leer = alles gut. */
    static List<String> probleme(Stil.Oberflaeche o) {
        Farbe akzent = Farbe.aus(o.akzent());
        Farbe grund = Farbe.aus(o.grund());
        List<String> p = new ArrayList<>();
        // Je Ursache nur eine Meldung: Wer schon auf Weiß zu hell ist, ist es überall
        String dunkler = "Bitte eine dunklere Farbe für Knöpfe und Links wählen.";
        melde(p, "Links auf weißen Karten", akzent.kontrast(FLAECHE), dunkler);
        if (p.isEmpty()) melde(p, "Schrift auf getönten Knöpfen", akzent.kontrast(getoent(akzent)), dunkler);
        boolean farbeGut = p.isEmpty();
        double fest = schlechtester(FEST, grund);
        melde(p, "Schrift auf dem Hintergrund", fest, "Bitte einen helleren Hintergrund wählen, die Oberfläche bleibt hell.");
        if (farbeGut && fest >= LESBAR) melde(p, "Links auf dem Hintergrund", akzent.kontrast(grund), "Bitte einen helleren Hintergrund oder eine dunklere Farbe für Links wählen.");
        return p;
    }

    static List<String> probleme(Stil.Monitor m) {
        Farbe grund = Farbe.aus(m.grund());
        Farbe karte = Farbe.aus(m.karte());
        List<String> p = new ArrayList<>();
        String mehr = "Bitte einen größeren Unterschied zwischen hell und dunkel wählen.";
        melde(p, "Text auf dem Hintergrund", Farbe.aus(m.text()).kontrast(grund), mehr);
        melde(p, "Text auf den Karten", Farbe.aus(m.text()).kontrast(karte), mehr);
        melde(p, "Überschriften auf dem Hintergrund", Farbe.aus(m.ueberschrift()).kontrast(grund), mehr);
        melde(p, "Überschriften auf den Karten", Farbe.aus(m.ueberschrift()).kontrast(karte), mehr);
        melde(p, "Hervorhebung auf dem Hintergrund", Farbe.aus(m.hervorhebung()).kontrast(grund), mehr);
        melde(p, "Hervorhebung auf den Karten", Farbe.aus(m.hervorhebung()).kontrast(karte), mehr);
        melde(p, "Grüne und rote Zeichen für Auf und Ab auf den Karten", schlechtester(fest(karte), karte), "Bitte hellere oder dunklere Karten wählen.");
        return p;
    }

    private static void melde(List<String> p, String was, double kontrast, String rat) {
        // Abgerundet, sonst stünde bei 4,49 „4,5 zu 1“ da
        if (kontrast < LESBAR) p.add(was + ": schlecht zu lesen, " + String.format(Locale.GERMAN, "%.1f", Math.floor(kontrast * 10) / 10) + " zu 1 statt mindestens 4,5 zu 1. " + rat);
    }
}
