package de.apollon.domain.klassen;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Geschlecht;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Wizard 2: Wird die ermittelte Klasse im Turnier nicht angeboten, schlägt das Programm die nächsthöhere vor
 * (docs/02_Wizards.md W2). Jüngere dürfen in einer älteren Klasse starten, Ältere in der Herren- bzw. Damenklasse
 * (Apollon Handbuch 18.1, {@link Klassenermittlung#alterPasstZuKlasse}).
 */
public final class Klassenwahl {

    /** Wohin ein Schütze ausweichen darf, in dieser Reihenfolge. */
    private static final Map<Altersklasse, List<Altersklasse>> AUSWEICHEN = Map.of(
            Altersklasse.SCHUELER_C, List.of(Altersklasse.SCHUELER_B, Altersklasse.SCHUELER_A, Altersklasse.JUGEND,
                    Altersklasse.JUNIOREN, Altersklasse.HERREN),
            Altersklasse.SCHUELER_B, List.of(Altersklasse.SCHUELER_A, Altersklasse.JUGEND, Altersklasse.JUNIOREN,
                    Altersklasse.HERREN),
            Altersklasse.SCHUELER_A, List.of(Altersklasse.JUGEND, Altersklasse.JUNIOREN, Altersklasse.HERREN),
            Altersklasse.JUGEND, List.of(Altersklasse.JUNIOREN, Altersklasse.HERREN),
            Altersklasse.JUNIOREN, List.of(Altersklasse.HERREN),
            Altersklasse.HERREN, List.of(),
            Altersklasse.MASTER, List.of(Altersklasse.HERREN),
            Altersklasse.SENIOREN, List.of(Altersklasse.MASTER, Altersklasse.HERREN));

    public record Vorschlag(Klassenschluessel ermittelt, Optional<Klassenschluessel> klasse, boolean ausgewichen) {
    }

    private Klassenwahl() {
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
