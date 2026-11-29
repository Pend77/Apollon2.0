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

    public enum Auflage {
        CM80("80-cm-Auflage"),
        CM60("60-cm-Auflage"),
        CM60_SPOT("60-cm-Spot"),
        CM40("40-cm-Auflage"),
        CM40_ODER_LAS_VEGAS("40-cm-Auflage oder Las-Vegas-Dreifachauflage"),
        DREIFACH_VERTIKAL("Vertikale Dreifachauflage"),
        CM122("122-cm-Auflage"),
        CM80_SPOTS("80-cm-Spots"),
        CM80_6RING("80-cm-6-Ring-Auflage");

        private final String bezeichnung;

        Auflage(String bezeichnung) { this.bezeichnung = bezeichnung; }

        public String bezeichnung() { return bezeichnung; }

        /** Kurzname wie auf dem Platz: "40er" und "Spot". */
        public String kurz() {
            return switch (this) {
                case CM40 -> "40er";
                case DREIFACH_VERTIKAL -> "Spot";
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
            // Langbogen steht nicht in der Tabelle, Annahme wie Blankbogen
            return new Wettkampfvorgabe(18, Auflage.CM40, 60, b == Bogenart.LANGBOGEN);
        }
        if (b == Bogenart.RECURVE && (ak == Altersklasse.JUGEND || ak == Altersklasse.SENIOREN)) {
            return new Wettkampfvorgabe(18, Auflage.CM40_ODER_LAS_VEGAS, 60, false);
        }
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
     * Halle, Recurve und Compound auf 40 cm: 40er oder Spot (vertikale Dreifachauflage), SpO 6.4.1.2 stellt das frei.
     * Bei Meisterschaften ist für diese Klassen der Spot Pflicht, dann gibt es keine Wahl.
     * Alle anderen (Blank, Lang, Schüler, im Freien) haben eine feste Auflage.
     */
    public static java.util.List<Auflage> wahl(Turniertyp typ, Bogenart bogen, Altersklasse ak, boolean meisterschaft) {
        if (typ != Turniertyp.HALLE) return java.util.List.of(fuer(typ, bogen, ak, meisterschaft).auflage());
        Auflage standard = fuer(typ, bogen, ak, meisterschaft).auflage();
        boolean vierzig = standard == Auflage.CM40 || standard == Auflage.DREIFACH_VERTIKAL || standard == Auflage.CM40_ODER_LAS_VEGAS;
        if ((bogen != Bogenart.RECURVE && bogen != Bogenart.COMPOUND) || !vierzig) return java.util.List.of(standard);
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
