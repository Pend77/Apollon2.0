package de.apollon.domain.klassen;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Geschlecht;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Wizard 2: Wird die ermittelte Klasse im Turnier nicht angeboten, schlägt das Programm eine andere vor
 * (docs/02_Wizards.md W2). SpO 0.7.1.1 (Teil 0 S. 21): Der Schütze darf in die nach dem Schema nächsthöhere
 * Wettkampfklasse. Ist auch diese nicht ausgeschrieben, kann er die leistungsstärkste Klasse wählen (Herren
 * bzw. Damen). Die Festschreibung der Jugend gilt nicht, wenn keine Jugendklasse ausgeschrieben ist (S. 22).
 * Das ist eine eigene Regel und nicht dasselbe wie die Höhermeldung ({@link Hoehermeldung}).
 */
public final class Klassenwahl {

    /** Wohin ein Schütze ausweichen darf, in dieser Reihenfolge: nächsthöhere Klasse, dann die leistungsstärkste. */
    private static final Map<Altersklasse, List<Altersklasse>> AUSWEICHEN = Map.of(
            Altersklasse.SCHUELER_C, List.of(Altersklasse.SCHUELER_B, Altersklasse.HERREN),
            Altersklasse.SCHUELER_B, List.of(Altersklasse.SCHUELER_A, Altersklasse.HERREN),
            Altersklasse.SCHUELER_A, List.of(Altersklasse.JUGEND, Altersklasse.HERREN),
            Altersklasse.JUGEND, List.of(Altersklasse.JUNIOREN, Altersklasse.HERREN),
            Altersklasse.JUNIOREN, List.of(Altersklasse.HERREN),
            Altersklasse.HERREN, List.of(),
            Altersklasse.MASTER, List.of(Altersklasse.HERREN),
            Altersklasse.SENIOREN, List.of(Altersklasse.MASTER, Altersklasse.HERREN));

    public record Vorschlag(Klassenschluessel ermittelt, Optional<Klassenschluessel> klasse, boolean ausgewichen) {
    }

    private Klassenwahl() {
    }

    /** Reihenfolge zum Ausweichen, wenn die Klasse nicht ausgeschrieben ist. */
    public static List<Altersklasse> ausweichen(Altersklasse a) {
        return AUSWEICHEN.get(a);
    }

    /**
     * @param ermittelt  Ergebnis der {@link Klassenermittlung}
     * @param geschlecht tatsächliches Geschlecht des Schützen (nie GEMISCHT), nötig beim Wechsel in eine
     *                   nicht gemischte Klasse
     * @param angeboten  Klassen des Turniers
     */
    public static Vorschlag vorschlag(Klassenschluessel ermittelt, Geschlecht geschlecht, Set<Klassenschluessel> angeboten) {
        if (angeboten.contains(ermittelt)) return new Vorschlag(ermittelt, Optional.of(ermittelt), false);
        for (Altersklasse ak : AUSWEICHEN.get(ermittelt.altersklasse())) {
            Klassenschluessel k = new Klassenschluessel(ermittelt.bogen(), ak,
                    ak.standardGemischt() ? Geschlecht.GEMISCHT : geschlecht);
            if (angeboten.contains(k)) return new Vorschlag(ermittelt, Optional.of(k), true);
        }
        return new Vorschlag(ermittelt, Optional.empty(), true);
    }
}
