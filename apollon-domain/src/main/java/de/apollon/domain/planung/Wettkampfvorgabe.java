package de.apollon.domain.planung;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Turniertyp;

/**
 * Entfernung, Auflage und Pfeilzahl je Klasse nach SpO 6.4.1.2.1 (Halle) und 6.5.1.2.1 (im Freien).
 * Schützen mit gleicher Vorgabe können sich eine Scheibe teilen (Einheit im {@link Scheibenplan}).
 * Feld und 3D haben keine Scheibeneinteilung nach Auflage, dort gelten Pflöcke im Parcours.
 *
 * @param empfehlung true, wenn die SpO den Wert nur empfiehlt (Klassen unterhalb der nationalen Ebene)
 */
public record Wettkampfvorgabe(int entfernungMeter, Auflage auflage, int pfeileGesamt, boolean empfehlung) {

    /** Platzbedarf einer Auflage auf der Scheibe, siehe {@link Auflage#platzbedarf()}. */
    public enum Platzbedarf {
        /** Eine Auflage für alle Schützen der Scheibe. */
        GANZE_SCHEIBE,
        /** Eine Auflage für beide Schützen einer Hälfte. */
        HAELFTE_GETEILT,
        /** Jeder Schütze der Hälfte hat eine eigene Auflage. */
        HAELFTE_EINZELN
    }

    public enum Auflage {
        CM80("80-cm-Auflage"),
        CM60("60-cm-Auflage"),
        CM60_SPOT("60-cm-Spot"),
        CM40("40-cm-Auflage"),
        DREIFACH_VERTIKAL("Vertikale Dreifachauflage"),
        /** Dreifachauflage im Dreieck, Recurve Jugend und Senioren in der Halle (SpO 6.4.1.2.1). */
        LAS_VEGAS("Las-Vegas-Dreifachauflage"),
        CM122("122-cm-Auflage"),
        CM80_SPOTS("80-cm-Spots"),
        CM80_6RING("80-cm-6-Ring-Auflage"),
        /** DFBV 6.6.5: Vollscheibe 40 cm, 5 bis 1. */
        IFAA_VOLL("Vollscheibe"),
        /** DFBV 6.6.5: Spotscheibe mit 5 Spots zu 16 cm, 5 und 4. */
        IFAA_SPOT("Spotscheibe"),
        /** DFBV 6.6.10 und 6.6.11: Feldauflagen 20 und 35 cm. */
        IFAA_FELD("Feldauflagen 20 und 35 cm"),
        /** DFBV 6.6.10.5: Schüler auf 35 und 50 cm. */
        IFAA_FELD_SCHUELER("Feldauflagen 35 und 50 cm"),
        /** DFBV 6.6.11.9: 35er Spotauflage, 5 und 4. */
        IFAA_SPOT_35("35er Spotauflage");

        private final String bezeichnung;

        Auflage(String bezeichnung) { this.bezeichnung = bezeichnung; }

        public String bezeichnung() { return bezeichnung; }

        /**
         * Wie viel Platz die Auflage auf einer Scheibe braucht (04 Nr. 56 und 59). Die linke Hälfte gehört A und C, die
         * rechte B und D (SpO 6.4.1.2.1 bis 6.4.1.2.3, WA Book 3 11.1.2).
         * <ul>
         *   <li>122 cm und 80 cm: eine Auflage für alle (SpO 6.5.1.2.2, SpO 6.6 „je eine pro Scheibe“).</li>
         *   <li>60 cm: zwei nebeneinander, A und C links, B und D rechts (SpO 6.4.1.2.3).</li>
         *   <li>40 cm, Las Vegas, vertikale Dreifachauflage, 60er Spot, 80 cm 6-Ring und 80er Spots: jeder Schütze hat
         *   eine eigene Auflage, vier im Quadrat oder in Spalten (SpO 6.4.1.2.1 bis 6.4.1.2.3, 6.5.1.2.1).</li>
         *   <li>IFAA Halle: vier Auflagen je Scheibe (DFBV 6.6.5.5).</li>
         *   <li>Feldauflagen der IFAA hängen an Zielen im Parcours, dort gibt es keine Hälften. Sie zählen als ganze
         *   Scheibe.</li>
         * </ul>
         */
        public Platzbedarf platzbedarf() {
            return switch (this) {
                case CM122, CM80, IFAA_FELD, IFAA_FELD_SCHUELER, IFAA_SPOT_35 -> Platzbedarf.GANZE_SCHEIBE;
                case CM60 -> Platzbedarf.HAELFTE_GETEILT;
                case CM40, DREIFACH_VERTIKAL, LAS_VEGAS, CM60_SPOT, CM80_6RING, CM80_SPOTS, IFAA_VOLL, IFAA_SPOT ->
                        Platzbedarf.HAELFTE_EINZELN;
            };
        }

        /** Mit Artikel für Sätze wie „A schießt auf die 40er“. */
        public String mitArtikel() {
            return switch (this) {
                case CM40 -> "die 40er";
                case DREIFACH_VERTIKAL -> "den Spot";
                case CM60_SPOT -> "den 60-cm-Spot";
                case LAS_VEGAS -> "die Las-Vegas-Auflage";
                default -> "die " + bezeichnung;
            };
        }

        /** Kurzname wie auf dem Platz: "40er" und "Spot". */
        public String kurz() {
            return switch (this) {
                case CM40 -> "40er";
                case DREIFACH_VERTIKAL -> "Spot";
                case LAS_VEGAS -> "Las Vegas";
                default -> bezeichnung;
            };
        }
    }

    /**
     * @param meisterschaft bei Meisterschaften ist die vertikale Dreifachauflage Pflicht, sonst ist 40 cm freigestellt
     *                      (SpO 6.4.1.2)
     */
    public static Wettkampfvorgabe fuer(Turniertyp typ, Bogenart bogen, Altersklasse ak, boolean meisterschaft) {
        return switch (typ) {
            case HALLE -> halle(bogen, ak, meisterschaft);
            case FREILUFT -> freiluft(bogen, ak);
            default -> throw new IllegalArgumentException("Nur für Halle und im Freien definiert.");
        };
    }

    private static Wettkampfvorgabe halle(Bogenart b, Altersklasse ak, boolean meisterschaft) {
        // Schüler C und B stehen in der SpO nur für Recurve (Empfehlung). Für andere Bogenarten gleich angenommen.
        if (ak == Altersklasse.SCHUELER_C) return new Wettkampfvorgabe(10, Auflage.CM80, 30, true);
        if (ak == Altersklasse.SCHUELER_B) return new Wettkampfvorgabe(18, Auflage.CM80, 60, true);
        if (ak == Altersklasse.SCHUELER_A) {
            return switch (b) {
                case COMPOUND -> new Wettkampfvorgabe(18, Auflage.CM60_SPOT, 60, true);
                case RECURVE -> new Wettkampfvorgabe(18, Auflage.CM60, 60, false);
                default -> new Wettkampfvorgabe(18, Auflage.CM60, 60, true);
            };
        }
        if (b == Bogenart.BLANKBOGEN || b == Bogenart.LANGBOGEN) {
            // Langbogen steht nicht in der Tabelle. Vorschlag 40 cm, der Veranstalter wählt (siehe wahl).
            return new Wettkampfvorgabe(18, Auflage.CM40, 60, b == Bogenart.LANGBOGEN);
        }
        if (b == Bogenart.RECURVE && (ak == Altersklasse.JUGEND || ak == Altersklasse.SENIOREN)) {
            // SpO 6.4.1.2.1: 40 cm oder Las Vegas, auch bei Meisterschaften. Vorschlag 40 cm, Wahl siehe wahl().
            return new Wettkampfvorgabe(18, Auflage.CM40, 60, false);
        }
        // Entscheidung des Anwenders (04_Offene_Fragen Nr. 18): Compound schießt in der Halle immer Spot,
        // auch wo SpO 6.4.1.2.1 außerhalb von Meisterschaften 40 cm erlaubt.
        if (b == Bogenart.COMPOUND) return new Wettkampfvorgabe(18, Auflage.DREIFACH_VERTIKAL, 60, false);
        return new Wettkampfvorgabe(18, meisterschaft ? Auflage.DREIFACH_VERTIKAL : Auflage.CM40, 60, false);
    }

    private static Wettkampfvorgabe freiluft(Bogenart b, Altersklasse ak) {
        if (ak == Altersklasse.SCHUELER_C) return new Wettkampfvorgabe(15, Auflage.CM80, 36, true);
        if (ak == Altersklasse.SCHUELER_B) return new Wettkampfvorgabe(25, Auflage.CM80, 72, true);
        if (ak == Altersklasse.SCHUELER_A) {
            return switch (b) {
                case COMPOUND -> new Wettkampfvorgabe(40, Auflage.CM80_SPOTS, 72, false);
                case BLANKBOGEN -> new Wettkampfvorgabe(30, Auflage.CM122, 72, false);
                default -> new Wettkampfvorgabe(40, Auflage.CM122, 72, false);
            };
        }
        if (b == Bogenart.COMPOUND) return new Wettkampfvorgabe(50, Auflage.CM80_6RING, 72, false);
        if (b == Bogenart.BLANKBOGEN) return new Wettkampfvorgabe(50, Auflage.CM122, 72, false);
        return switch (ak) {
            case JUGEND, MASTER -> new Wettkampfvorgabe(60, Auflage.CM122, 72, false);
            case SENIOREN -> new Wettkampfvorgabe(50, Auflage.CM122, 72, false);
            default -> new Wettkampfvorgabe(70, Auflage.CM122, 72, false);
        };
    }

    /**
     * Welche Auflagen ein Schütze wählen darf, erste ist der Vorschlag.
     * Halle, Recurve Jugend und Senioren: 40er oder Las Vegas, auch bei Meisterschaften (SpO 6.4.1.2.1).
     * Halle, übrige Recurve auf 40 cm: 40er oder Spot (vertikale Dreifachauflage), SpO 6.4.1.2 stellt das frei.
     * Bei Meisterschaften ist für diese Klassen der Spot Pflicht, dann gibt es keine Wahl.
     * Compound schießt immer Spot (Entscheidung des Anwenders, 04_Offene_Fragen Nr. 18).
     * Langbogen steht nicht in SpO 6.4.1.2.1: der Veranstalter wählt 40, 60 oder 80 cm (04_Offene_Fragen Nr. 8).
     * Alle anderen (Blank, Schüler, im Freien) haben eine feste Auflage.
     */
    public static java.util.List<Auflage> wahl(Turniertyp typ, Bogenart bogen, Altersklasse ak, boolean meisterschaft) {
        if (typ != Turniertyp.HALLE) return java.util.List.of(fuer(typ, bogen, ak, meisterschaft).auflage());
        Auflage standard = fuer(typ, bogen, ak, meisterschaft).auflage();
        if (bogen == Bogenart.LANGBOGEN && standard == Auflage.CM40) {
            return java.util.List.of(Auflage.CM40, Auflage.CM60, Auflage.CM80);
        }
        if (bogen == Bogenart.RECURVE && (ak == Altersklasse.JUGEND || ak == Altersklasse.SENIOREN)) {
            return java.util.List.of(Auflage.CM40, Auflage.LAS_VEGAS);
        }
        boolean vierzig = standard == Auflage.CM40 || standard == Auflage.DREIFACH_VERTIKAL;
        if (bogen != Bogenart.RECURVE || !vierzig) return java.util.List.of(standard);
        if (standard == Auflage.DREIFACH_VERTIKAL) return java.util.List.of(Auflage.DREIFACH_VERTIKAL);
        return java.util.List.of(Auflage.CM40, Auflage.DREIFACH_VERTIKAL);
    }

    /** Dieselbe Vorgabe mit einer anderen Auflage (Wahl des Schützen). */
    public Wettkampfvorgabe mitAuflage(Auflage a) {
        return a == null ? this : new Wettkampfvorgabe(entfernungMeter, a, pfeileGesamt, empfehlung);
    }

    /** Schlüssel für die Scheibeneinteilung: gleiche Entfernung und Auflage dürfen gemeinsam auf eine Scheibe. */
    public String einheit() {
        return entfernungMeter + "m|" + auflage.name();
    }
}
