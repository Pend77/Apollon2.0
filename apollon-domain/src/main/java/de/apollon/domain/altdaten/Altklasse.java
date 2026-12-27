package de.apollon.domain.altdaten;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.regelwerk.Klassenkennung;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

/**
 * Eine Klasse des alten Apollon, erkannt an ihrer Nummer ({@code Klassen.K_Zahl}).
 * <p>
 * Die Hunderter sagen den Bogen (0 Recurve, 1 Compound, 2 Blankbogen, 3 Langbogen, 4 Instinktiv), der Rest ist die
 * Klassennummer der SpO 6.1.2 wie in {@link Altersklasse}. Ab 600 folgen Mannschaften und Mixed-Teams. Die SpO-Ziffer
 * ({@code K_Zif}) taugt nicht als Schlüssel: In der vorhandenen Datei tragen Schüler B und C dieselbe, und im Feld sind
 * die des Blankbogens verschoben.
 *
 * @param kennung bei Mixed-Teams mit Geschlecht GEMISCHT, so stehen ihre Rekorde auch in Apollon Neu
 */
public record Altklasse(Klassenkennung kennung, Art art) {

    /** @param schuetzen so viele Schützen zählen für das Ergebnis */
    public enum Art {
        EINZEL(1), MANNSCHAFT(3), MIXED(2);

        private final int schuetzen;

        Art(int schuetzen) {
            this.schuetzen = schuetzen;
        }

        public int schuetzen() {
            return schuetzen;
        }
    }

    private static final Bogenart[] BOGEN = {Bogenart.RECURVE, Bogenart.COMPOUND, Bogenart.BLANKBOGEN, Bogenart.LANGBOGEN,
            Bogenart.TRADITIONELL};
    /** Woran der Name der Klasse den Bogen verrät, in derselben Reihenfolge. */
    private static final String[] WORT = {"recurve", "compound", "blank", "lang", "instinktiv"};

    private static final Map<Integer, Altklasse> TEAMS = Map.ofEntries(
            // Mannschaften der Halle, Männer und Frauen gemischt. In Apollon Neu gehören sie zur Klasse der Männer.
            team(601, Bogenart.RECURVE, Altersklasse.HERREN, Geschlecht.MAENNLICH),
            team(602, Bogenart.COMPOUND, Altersklasse.HERREN, Geschlecht.MAENNLICH),
            team(603, Bogenart.BLANKBOGEN, Altersklasse.HERREN, Geschlecht.MAENNLICH),
            team(604, Bogenart.RECURVE, Altersklasse.MASTER, Geschlecht.MAENNLICH),
            team(605, Bogenart.RECURVE, Altersklasse.SENIOREN, Geschlecht.MAENNLICH),
            team(606, Bogenart.RECURVE, Altersklasse.SCHUELER_A, Geschlecht.MAENNLICH),
            team(607, Bogenart.RECURVE, Altersklasse.JUGEND, Geschlecht.MAENNLICH),
            team(800, Bogenart.RECURVE, Altersklasse.HERREN, Geschlecht.MAENNLICH),
            team(801, Bogenart.RECURVE, Altersklasse.HERREN, Geschlecht.WEIBLICH),
            team(802, Bogenart.RECURVE, Altersklasse.MASTER, Geschlecht.MAENNLICH),
            team(803, Bogenart.RECURVE, Altersklasse.MASTER, Geschlecht.WEIBLICH),
            team(804, Bogenart.RECURVE, Altersklasse.SENIOREN, Geschlecht.MAENNLICH),
            team(805, Bogenart.RECURVE, Altersklasse.JUGEND, Geschlecht.MAENNLICH),
            team(806, Bogenart.RECURVE, Altersklasse.JUGEND, Geschlecht.WEIBLICH),
            team(810, Bogenart.COMPOUND, Altersklasse.HERREN, Geschlecht.MAENNLICH),
            team(811, Bogenart.COMPOUND, Altersklasse.HERREN, Geschlecht.WEIBLICH),
            team(815, Bogenart.BLANKBOGEN, Altersklasse.HERREN, Geschlecht.MAENNLICH),
            team(816, Bogenart.BLANKBOGEN, Altersklasse.HERREN, Geschlecht.WEIBLICH),
            mixed(840, Bogenart.RECURVE, Altersklasse.HERREN),
            mixed(841, Bogenart.RECURVE, Altersklasse.MASTER),
            mixed(842, Bogenart.RECURVE, Altersklasse.SENIOREN),
            mixed(843, Bogenart.RECURVE, Altersklasse.SCHUELER_A),
            mixed(844, Bogenart.RECURVE, Altersklasse.JUGEND),
            mixed(845, Bogenart.COMPOUND, Altersklasse.HERREN),
            mixed(846, Bogenart.BLANKBOGEN, Altersklasse.HERREN));

    private static Map.Entry<Integer, Altklasse> team(int nr, Bogenart b, Altersklasse a, Geschlecht g) {
        return Map.entry(nr, new Altklasse(new Klassenkennung(b.name(), a.name(), g), Art.MANNSCHAFT));
    }

    private static Map.Entry<Integer, Altklasse> mixed(int nr, Bogenart b, Altersklasse a) {
        return Map.entry(nr, new Altklasse(new Klassenkennung(b.name(), a.name(), Geschlecht.GEMISCHT), Art.MIXED));
    }

    /**
     * @param name Name der Klasse in der Datei, null wenn sie dort fehlt. Nennt er einen anderen Bogen als die Nummer, hat
     *             jemand die Klasse umbenannt, dann wird nicht geraten.
     * @return leer bei Klassen, die es in Apollon Neu nicht gibt (Para, eigene Klassen)
     */
    public static Optional<Altklasse> zu(int nummer, String name) {
        if (TEAMS.containsKey(nummer)) return Optional.of(TEAMS.get(nummer));
        int bogen = nummer / 100;
        if (nummer < 10 || bogen >= BOGEN.length) return Optional.empty();
        if (name != null && !name.toLowerCase(java.util.Locale.GERMAN).contains(WORT[bogen])) return Optional.empty();
        for (Geschlecht g : new Geschlecht[]{Geschlecht.MAENNLICH, Geschlecht.WEIBLICH}) {
            var alter = Arrays.stream(Altersklasse.values()).filter(a -> a.nummer(g) == nummer % 100).findFirst();
            if (alter.isPresent()) {
                return Optional.of(new Altklasse(new Klassenkennung(BOGEN[bogen].name(), alter.get().name(), g), Art.EINZEL));
            }
        }
        return Optional.empty();
    }

    /** {@code Turnier_Typ.Turnier_typ} und {@code Rekorde.Turniertyp}: H, F, E (Feld) und D (3D). */
    public static Optional<Turniertyp> typ(String kuerzel) {
        return switch (kuerzel == null ? "" : kuerzel.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "H" -> Optional.of(Turniertyp.HALLE);
            case "F" -> Optional.of(Turniertyp.FREILUFT);
            case "E" -> Optional.of(Turniertyp.FELD);
            case "D" -> Optional.of(Turniertyp.DREI_D);
            default -> Optional.empty();
        };
    }

    /** Höchstes mögliches Ergebnis der Standardrunde, z. B. 600 in der Halle und 1800 für eine Mannschaft. */
    public static int hoechstens(Turniertyp typ, Art art) {
        return typ.standardDistanzen() * typ.pfeileProDistanz() * typ.schema().maxProPfeil() * art.schuetzen();
    }
}
