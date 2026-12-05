package de.apollon.server.pdf;

import de.apollon.domain.model.Nationen;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPCellEvent;
import org.openpdf.text.pdf.PdfPTable;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

/**
 * Landesflagge im PDF als Vektor (07 C5.6). OpenPDF kann keine SVG-Dateien zeichnen. Deshalb sind hier die Flaggen
 * beschrieben, die nur aus Streifen, einem Kreuz oder einer Scheibe bestehen. Flaggen mit Wappen oder Sternen zeichnet
 * das PDF nicht nach, dort steht nur das Kürzel. Lieber keine Flagge als eine falsche.
 */
public final class PdfFlagge {

    /** Wert für {@link PdfTabelle#zeile}: Flagge und Kürzel nach IOC in einer Zelle. */
    public record Land(String ioc) {
    }

    private sealed interface Form permits Streifen, Kreuz, Scheibe {
    }

    /** Waagerechte oder senkrechte Streifen mit relativen Anteilen. */
    private record Streifen(boolean waagerecht, Color[] farben, float[] anteile) implements Form {
    }

    /**
     * Kreuz. Nordisch: senkrechter Balken links der Mitte. Sonst das Schweizer Kreuz in der Mitte.
     *
     * @param innen schmaleres Kreuz im Kreuz (Norwegen, Island), sonst null
     */
    private record Kreuz(Color grund, Color kreuz, Color innen, boolean nordisch) implements Form {
    }

    /** Scheibe auf einfarbigem Grund, Mitte als Anteil der Breite. */
    private record Scheibe(Color grund, Color scheibe, float mitte, float radius) implements Form {
    }

    private static final Color WEISS = Color.WHITE;
    private static final Color SCHWARZ = Color.BLACK;
    private static final Map<String, Form> FORMEN = new HashMap<>();

    private static Color f(int rgb) {
        return new Color(rgb);
    }

    private static void waagerecht(String iso, Color... farben) {
        float[] a = new float[farben.length];
        java.util.Arrays.fill(a, 1);
        FORMEN.put(iso, new Streifen(true, farben, a));
    }

    private static void senkrecht(String iso, Color... farben) {
        float[] a = new float[farben.length];
        java.util.Arrays.fill(a, 1);
        FORMEN.put(iso, new Streifen(false, farben, a));
    }

    static {
        waagerecht("de", SCHWARZ, f(0xDD0000), f(0xFFCE00));
        waagerecht("at", f(0xC8102E), WEISS, f(0xC8102E));
        waagerecht("nl", f(0xAE1C28), WEISS, f(0x21468B));
        waagerecht("lu", f(0xEA141D), WEISS, f(0x51ADDA));
        waagerecht("hu", f(0xCE2939), WEISS, f(0x477050));
        waagerecht("ee", f(0x0072CE), SCHWARZ, WEISS);
        waagerecht("lt", f(0xFDB913), f(0x006A44), f(0xC1272D));
        waagerecht("bg", WEISS, f(0x00966E), f(0xD62612));
        waagerecht("ru", WEISS, f(0x0039A6), f(0xD52B1E));
        waagerecht("am", f(0xD90012), f(0x0033A0), f(0xF2A800));
        waagerecht("ua", f(0x0057B7), f(0xFFD700));
        waagerecht("pl", WEISS, f(0xDC143C));
        waagerecht("id", f(0xCE1126), WEISS);
        waagerecht("mc", f(0xCE1126), WEISS);
        FORMEN.put("lv", new Streifen(true, new Color[]{f(0x9E3039), WEISS, f(0x9E3039)}, new float[]{2, 1, 2}));
        FORMEN.put("co", new Streifen(true, new Color[]{f(0xFCD116), f(0x003893), f(0xCE1126)}, new float[]{2, 1, 1}));
        senkrecht("fr", f(0x0055A4), WEISS, f(0xEF4135));
        senkrecht("it", f(0x009246), WEISS, f(0xCE2B37));
        senkrecht("be", SCHWARZ, f(0xFDDA24), f(0xEF3340));
        senkrecht("ie", f(0x169B62), WEISS, f(0xFF883E));
        senkrecht("ro", f(0x002B7F), f(0xFCD116), f(0xCE1126));
        senkrecht("ng", f(0x008751), WEISS, f(0x008751));
        senkrecht("ci", f(0xF77F00), WEISS, f(0x009E60));
        FORMEN.put("dk", new Kreuz(f(0xC8102E), WEISS, null, true));
        FORMEN.put("se", new Kreuz(f(0x006AA7), f(0xFECC00), null, true));
        FORMEN.put("fi", new Kreuz(WEISS, f(0x003580), null, true));
        FORMEN.put("no", new Kreuz(f(0xBA0C2F), WEISS, f(0x00205B), true));
        FORMEN.put("is", new Kreuz(f(0x02529C), WEISS, f(0xDC1E35), true));
        FORMEN.put("ch", new Kreuz(f(0xDA291C), WEISS, null, false));
        FORMEN.put("jp", new Scheibe(WEISS, f(0xBC002D), 0.5f, 0.3f));
        FORMEN.put("bd", new Scheibe(f(0x006A4E), f(0xF42A41), 0.45f, 0.33f));
    }

    private PdfFlagge() {
    }

    /** true, wenn die Flagge zu diesem Kürzel nach IOC als Vektor gezeichnet werden kann. */
    public static boolean kannZeichnen(String ioc) {
        String iso = Nationen.flagge(ioc);
        return iso != null && FORMEN.containsKey(iso);
    }

    /** Zeichnet die Flagge im Seitenverhältnis 4 zu 3, links unten bei x, y. Ohne bekannte Form passiert nichts. */
    public static void zeichne(PdfContentByte cb, String ioc, float x, float y, float breite, float hoehe) {
        Form form = FORMEN.get(Nationen.flagge(ioc));
        if (form == null) return;
        cb.saveState();
        switch (form) {
            case Streifen s -> {
                float summe = 0;
                for (float a : s.anteile()) summe += a;
                float pos = 0;
                for (int i = 0; i < s.farben().length; i++) {
                    float teil = s.anteile()[i] / summe;
                    cb.setColorFill(s.farben()[i]);
                    // waagerecht von oben nach unten, senkrecht von links nach rechts
                    if (s.waagerecht()) cb.rectangle(x, y + hoehe * (1 - pos - teil), breite, hoehe * teil);
                    else cb.rectangle(x + breite * pos, y, breite * teil, hoehe);
                    cb.fill();
                    pos += teil;
                }
            }
            case Kreuz k -> {
                rechteck(cb, k.grund(), x, y, breite, hoehe);
                if (k.nordisch()) {
                    float mitteX = x + breite * 0.375f;
                    float mitteY = y + hoehe / 2;
                    balken(cb, k.kreuz(), x, y, breite, mitteX, mitteY, hoehe * 0.22f, hoehe);
                    if (k.innen() != null) balken(cb, k.innen(), x, y, breite, mitteX, mitteY, hoehe * 0.11f, hoehe);
                } else {
                    float d = hoehe * 0.2f;
                    float l = hoehe * 0.62f;
                    float mx = x + breite / 2;
                    float my = y + hoehe / 2;
                    rechteck(cb, k.kreuz(), mx - d / 2, my - l / 2, d, l);
                    rechteck(cb, k.kreuz(), mx - l / 2, my - d / 2, l, d);
                }
            }
            case Scheibe s -> {
                rechteck(cb, s.grund(), x, y, breite, hoehe);
                cb.setColorFill(s.scheibe());
                cb.circle(x + breite * s.mitte(), y + hoehe / 2, hoehe * s.radius());
                cb.fill();
            }
        }
        // feiner Rand, damit weiße Flächen auf weißem Papier sichtbar bleiben
        cb.setColorStroke(new Color(160, 160, 160));
        cb.setLineWidth(0.25f);
        cb.rectangle(x, y, breite, hoehe);
        cb.stroke();
        cb.restoreState();
    }

    private static void rechteck(PdfContentByte cb, Color farbe, float x, float y, float b, float h) {
        cb.setColorFill(farbe);
        cb.rectangle(x, y, b, h);
        cb.fill();
    }

    private static void balken(PdfContentByte cb, Color farbe, float x, float y, float breite, float mitteX, float mitteY,
                               float dicke, float hoehe) {
        rechteck(cb, farbe, mitteX - dicke / 2, y, dicke, hoehe);
        rechteck(cb, farbe, x, mitteY - dicke / 2, breite, dicke);
    }

    /** Höhe der Flagge in der Tabelle, passend zur Schrift. */
    static final float HOEHE = 6.6f;
    static final float BREITE = HOEHE * 4 / 3;

    /** Zeichnet die Flagge vor das Kürzel, sobald OpenPDF die Lage der Zelle kennt. */
    static PdfPCellEvent zellereignis(String ioc) {
        return (PdfPCell zelle, Rectangle lage, PdfContentByte[] ebenen) -> zeichne(ebenen[PdfPTable.BASECANVAS], ioc,
                lage.getLeft() + 3, lage.getTop() - zelle.getPaddingTop() - HOEHE - 1.2f, BREITE, HOEHE);
    }
}
