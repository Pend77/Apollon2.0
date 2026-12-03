package de.apollon.domain.klassen;

import de.apollon.domain.model.Altersklasse;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Höhermeldung eines Schützen in eine leistungsstärkere Altersklasse.
 * SpO 0.7.1.1 (Teil 0 S. 21 und 22): Sie wird zu Beginn des Sportjahres erklärt und bindet ein Sportjahr lang
 * in allen Wettbewerben der Sparte. Getrennt wird nach Sparte, nicht nach Bogenart.
 */
public record Hoehermeldung(int sportjahr, Altersklasse altersklasse) {

    /**
     * Erlaubte Höhermeldungen nach der Grafik "Leistungsstärkere Wettkampfklassen" (SpO 0.7.1.1, Teil 0 S. 22,
     * docs/05_SpO_Regeln.md). Schüler- und Jugendklassen sind festgeschrieben. Junioren dürfen zu Herren I,
     * jede Herrenklasse in jede leistungsstärkere. Für Bogen (6.1.2) ist Herren I = Herren, II = Master,
     * III = Senioren. Fehlt eine Altersklasse hier, ist keine Höhermeldung möglich.
     */
    private static final Map<Altersklasse, Set<Altersklasse>> ERLAUBT = Map.of(
            Altersklasse.JUNIOREN, Set.of(Altersklasse.HERREN),
            Altersklasse.MASTER, Set.of(Altersklasse.HERREN),
            Altersklasse.SENIOREN, Set.of(Altersklasse.MASTER, Altersklasse.HERREN));

    public Hoehermeldung {
        Objects.requireNonNull(altersklasse, "altersklasse");
    }

    /** Die Höhermeldung für dieses Sportjahr, falls es eine gibt. */
    public static Optional<Altersklasse> fuer(Collection<Hoehermeldung> meldungen, int sportjahr) {
        return meldungen.stream().filter(h -> h.sportjahr() == sportjahr).map(Hoehermeldung::altersklasse).findFirst();
    }

    /** true, wenn ein Schütze der Altersklasse {@code eigene} nach SpO 0.7.1.1 in {@code gemeldet} höher melden darf. */
    public static boolean istHoeher(Altersklasse eigene, Altersklasse gemeldet) {
        return ERLAUBT.getOrDefault(eigene, Set.of()).contains(gemeldet);
    }
}
