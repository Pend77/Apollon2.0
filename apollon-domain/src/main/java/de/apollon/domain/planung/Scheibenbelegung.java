package de.apollon.domain.planung;

import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.domain.planung.Wettkampfvorgabe.Platzbedarf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Welche Auflagen auf einer Scheibe hängen dürfen (07 Phase K, Aufgabe K1, 04 Nr. 56 und 59).
 * <p>
 * Die Scheibe hat zwei Hälften. Die linke gehört A und C, die rechte B und D. A und B schießen gleichzeitig
 * nebeneinander, danach C und D (SpO 6.3.2.4 „AB-CD“). Belegt ist das in SpO 6.4.1.2.1 (40er: A links oben, B rechts
 * oben, C links unten, D rechts unten), 6.4.1.2.2 (Dreifachspots: A Spalte 1, C Spalte 2, B Spalte 3, D Spalte 4),
 * 6.4.1.2.3 (60er: A und C links, B und D rechts) und 6.5.1.2.1 (80 cm 6-Ring wie 40er), ebenso WA Book 3 11.1.2,
 * DBSV WKO 4.1.3 und DFBV 6.7.2.5. Schießen nur zwei Schützen, ist A links und B rechts (WA Book 3 11.1.2).
 * <p>
 * Regeln je Scheibe:
 * <ul>
 *   <li>Eine Entfernung je Scheibe (04 Nr. 59).</li>
 *   <li>Eine Auflage für die ganze Scheibe (122 cm, 80 cm) verträgt keine andere Auflage daneben.</li>
 *   <li>Je Hälfte genau eine Auflagenart, die Hälften dürfen sich unterscheiden. DBSV WKO 4.1.3 nennt das Beispiel
 *   „A und C im Block, B und D auf Dreifachauflagen“, WA Book 2 7.2.3 „2 vertical triples &amp; 2 full“.</li>
 *   <li>Eine leere Hälfte ist kein Fehler.</li>
 * </ul>
 */
public final class Scheibenbelegung {

    public enum Haelfte {
        LINKS("linken"),
        RECHTS("rechten");

        private final String adjektiv;

        Haelfte(String adjektiv) { this.adjektiv = adjektiv; }

        /** A, C und E links, B, D und F rechts. */
        public static Haelfte von(char position) {
            return (Character.toUpperCase(position) - 'A') % 2 == 0 ? LINKS : RECHTS;
        }

        /** Positionen dieser Hälfte bei {@code proScheibe} Schützen, z. B. A und C. */
        public List<Character> positionen(int proScheibe) {
            List<Character> out = new ArrayList<>();
            for (int i = this == LINKS ? 0 : 1; i < proScheibe; i += 2) out.add((char) ('A' + i));
            return out;
        }
    }

    /** Entfernung und Auflage eines Schützen. Fehlt bei Feld und 3D, dort gibt es keine Scheibe mit Hälften. */
    public record Belag(int entfernung, Auflage auflage) {
        public Belag {
            Objects.requireNonNull(auflage);
        }

        public static Belag aus(Wettkampfvorgabe v) {
            return new Belag(v.entfernungMeter(), v.auflage());
        }
    }

    /** Ein Schütze auf der Scheibe. */
    public record Belegt(char position, Belag belag) {
    }

    /**
     * Was auf der Scheibe hängt: eine Auflage für die ganze Scheibe ({@code haelfte} null) oder für eine Hälfte.
     * Bei {@link Platzbedarf#HAELFTE_EINZELN} hat jeder der Positionen eine eigene Auflage.
     */
    public record Auflagenbild(Haelfte haelfte, Auflage auflage, List<Character> positionen) {
        public Platzbedarf platzbedarf() {
            return auflage.platzbedarf();
        }

        /** Zahl der Auflagen, die dafür aufgezogen werden. */
        public int anzahl() {
            return auflage.platzbedarf() == Platzbedarf.HAELFTE_EINZELN ? positionen.size() : 1;
        }
    }

    private Scheibenbelegung() {
    }

    /**
     * Prüft eine Scheibe. Schützen ohne Belag (Feld und 3D) werden übergangen.
     *
     * @param masseinheit „m“ oder „yd“ für den Text
     * @return der erste Verstoß als Satz für die Oberfläche, leer wenn alles passt
     */
    public static Optional<String> pruefe(int scheibe, List<Belegt> belegt, String masseinheit) {
        List<Belegt> mit = sortiert(belegt);
        if (mit.isEmpty()) return Optional.empty();

        Belegt erster = mit.get(0);
        for (Belegt b : mit) {
            if (b.belag().entfernung() != erster.belag().entfernung()) {
                return Optional.of("Auf Scheibe " + scheibe + " schießt " + erster.position() + " auf "
                        + erster.belag().entfernung() + " " + masseinheit + " und " + b.position() + " auf "
                        + b.belag().entfernung() + " " + masseinheit + ". Eine Scheibe hat nur eine Entfernung.");
            }
        }

        Optional<Belegt> ganz = mit.stream()
                .filter(b -> b.belag().auflage().platzbedarf() == Platzbedarf.GANZE_SCHEIBE).findFirst();
        if (ganz.isPresent()) {
            Auflage a = ganz.get().belag().auflage();
            for (Belegt b : mit) {
                if (b.belag().auflage() != a) {
                    return Optional.of("Auf Scheibe " + scheibe + " hängt " + a.mitArtikel() + " für alle Schützen. "
                            + b.position() + " schießt auf " + b.belag().auflage().mitArtikel()
                            + " und hat dort keinen Platz.");
                }
            }
            return Optional.empty();
        }

        for (Haelfte h : Haelfte.values()) {
            List<Belegt> haelfte = mit.stream().filter(b -> Haelfte.von(b.position()) == h).toList();
            if (haelfte.isEmpty()) continue;
            Belegt vorn = haelfte.get(0);
            for (Belegt b : haelfte) {
                if (b.belag().auflage() != vorn.belag().auflage()) {
                    return Optional.of("Auf der " + h.adjektiv + " Hälfte von Scheibe " + scheibe + " schießt "
                            + vorn.position() + " auf " + vorn.belag().auflage().mitArtikel() + ", " + b.position()
                            + " auf " + b.belag().auflage().mitArtikel() + ". " + vorn.position() + " und "
                            + b.position() + " brauchen dieselbe Auflage.");
                }
            }
        }
        return Optional.empty();
    }

    /** Ob die Scheibe so gültig ist. */
    public static boolean passt(List<Belegt> belegt) {
        return pruefe(0, belegt, "m").isEmpty();
    }

    /**
     * Was auf der Scheibe hängt, links vor rechts. Eine Auflage für alle ergibt ein Bild ohne Hälfte. Bei einer
     * ungültigen Belegung bekommt jede Auflage einer Hälfte ein eigenes Bild, damit nichts verschwindet.
     */
    public static List<Auflagenbild> bilder(List<Belegt> belegt) {
        List<Belegt> mit = sortiert(belegt);
        if (mit.isEmpty()) return List.of();
        Auflage erste = mit.get(0).belag().auflage();
        boolean ganz = erste.platzbedarf() == Platzbedarf.GANZE_SCHEIBE
                && mit.stream().allMatch(b -> b.belag().auflage() == erste);
        if (ganz) return List.of(new Auflagenbild(null, erste, mit.stream().map(Belegt::position).toList()));
        List<Auflagenbild> out = new ArrayList<>();
        for (Haelfte h : Haelfte.values()) {
            Map<Auflage, List<Character>> jeAuflage = new LinkedHashMap<>();
            for (Belegt b : mit) {
                if (Haelfte.von(b.position()) == h) {
                    jeAuflage.computeIfAbsent(b.belag().auflage(), k -> new ArrayList<>()).add(b.position());
                }
            }
            jeAuflage.forEach((a, p) -> out.add(new Auflagenbild(h, a, List.copyOf(p))));
        }
        return out;
    }

    private static List<Belegt> sortiert(List<Belegt> belegt) {
        return belegt.stream().filter(b -> b.belag() != null)
                .sorted(Comparator.comparing(Belegt::position)).toList();
    }
}
