package de.apollon.domain.planung;

import de.apollon.domain.planung.Scheibenbelegung.Auflagenbild;
import de.apollon.domain.planung.Scheibenbelegung.Haelfte;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;

import java.util.ArrayList;
import java.util.List;

/**
 * Wo die Auflagen auf der Scheibe hängen, für das Schema im Auflagenplan (07 K3) und in W3 (K2). Maße in cm, Ursprung
 * links oben, Scheibe 130 × 130 cm. Maßstäblich zueinander, Abstände vereinfacht.
 * <p>
 * Anordnung nach SpO: 40 cm und Las Vegas im Quadrat, A links oben, B rechts oben, C links unten, D rechts unten
 * (6.4.1.2.1). Vertikale Dreifachauflagen in vier Spalten, A, C, B, D von links, Zentren 22 cm auseinander
 * (6.4.1.2.2). 60 cm nebeneinander, A und C links, B und D rechts (6.4.1.2.3). 60-cm-Spot und 80 cm 6-Ring im
 * Quadrat wie 40 cm (6.4.1.2.3, 6.5.1.2.1). 122 cm und 80 cm eine je Scheibe in der Mitte. Gemischt wie WA Book 2
 * 7.2.3 „2 vertical triples &amp; 2 full“: volle Auflagen einer Hälfte übereinander, Dreifachauflagen nebeneinander.
 */
public final class Auflagenschema {

    public static final double BREITE = 130;
    public static final double HOEHE = 130;

    private static final double OBEN = 34;
    private static final double UNTEN = 96;

    /** Ein Wertungsbereich, Mittelpunkt und Durchmesser in cm. */
    public record Kreis(double x, double y, double durchmesser) {
    }

    /** Eine aufgezogene Auflage mit den Schützen, die darauf schießen. {@code haelfte} null = ganze Scheibe. */
    public record Figur(Auflage auflage, Haelfte haelfte, List<Character> positionen, List<Kreis> kreise) {
        /** „A“, „A C“ oder „A B C D“. */
        public String buchstaben() {
            StringBuilder b = new StringBuilder();
            for (char p : positionen) b.append(b.isEmpty() ? "" : " ").append(p);
            return b.toString();
        }
    }

    private Auflagenschema() {
    }

    public static List<Figur> figuren(List<Auflagenbild> bilder) {
        List<Figur> out = new ArrayList<>();
        for (Auflagenbild b : bilder) {
            Auflage a = b.auflage();
            if (b.haelfte() == null) {
                out.add(new Figur(a, null, b.positionen(), List.of(new Kreis(BREITE / 2, HOEHE / 2, ganz(a)))));
                continue;
            }
            double links = b.haelfte() == Haelfte.LINKS ? 0 : BREITE / 2;
            double mitte = links + BREITE / 4;
            switch (a.platzbedarf()) {
                case GANZE_SCHEIBE -> out.add(new Figur(a, b.haelfte(), b.positionen(), List.of(new Kreis(mitte, HOEHE / 2, ganz(a)))));
                case HAELFTE_GETEILT -> out.add(new Figur(a, b.haelfte(), b.positionen(), List.of(new Kreis(mitte, HOEHE / 2, 60))));
                case HAELFTE_EINZELN -> {
                    for (int i = 0; i < b.positionen().size() && i < 2; i++) {
                        List<Kreis> k = a == Auflage.DREIFACH_VERTIKAL
                                ? spalte(links + BREITE / 8 + i * BREITE / 4)
                                : einzeln(a, mitte, i == 0 ? OBEN : UNTEN);
                        out.add(new Figur(a, b.haelfte(), List.of(b.positionen().get(i)), k));
                    }
                }
            }
        }
        return out;
    }

    /** Vertikale Dreifachauflage: drei 20-cm-Bereiche übereinander, Zentren 22 cm auseinander (SpO 6.4.1.2.2). */
    private static List<Kreis> spalte(double x) {
        return List.of(new Kreis(x, HOEHE / 2 - 22, 20), new Kreis(x, HOEHE / 2, 20), new Kreis(x, HOEHE / 2 + 22, 20));
    }

    private static List<Kreis> einzeln(Auflage a, double x, double y) {
        return switch (a) {
            // Las Vegas: drei 20-cm-Bereiche im Dreieck, einer oben, zwei unten
            case LAS_VEGAS -> List.of(new Kreis(x, y - 10, 20), new Kreis(x - 11, y + 9, 20), new Kreis(x + 11, y + 9, 20));
            // IFAA Spotscheibe: fünf Bereiche zu 16 cm (DFBV 6.6.5.2)
            case IFAA_SPOT -> List.of(new Kreis(x, y, 16), new Kreis(x - 12, y - 12, 16), new Kreis(x + 12, y - 12, 16),
                    new Kreis(x - 12, y + 12, 16), new Kreis(x + 12, y + 12, 16));
            case CM60_SPOT -> List.of(new Kreis(x, y, 30));
            case CM80_6RING, CM80_SPOTS -> List.of(new Kreis(x, y, 48));
            default -> List.of(new Kreis(x, y, 40));
        };
    }

    private static double ganz(Auflage a) {
        return a == Auflage.CM122 ? 122 : 80;
    }
}
