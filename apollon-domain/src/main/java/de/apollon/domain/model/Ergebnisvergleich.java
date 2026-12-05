package de.apollon.domain.model;

import java.util.Comparator;

/**
 * Reihenfolge zweier Ergebnisse nach Ringen und den Zählern eines Regelwerks.
 * Umgesetzt von {@link Wertungsschema} (DSB, älter) und {@link de.apollon.domain.regelwerk.Gleichstandsregel}.
 */
public interface Ergebnisvergleich {

    /** Aufsteigender Vergleich: positiv, wenn a besser ist. 0 heißt gleichwertig. */
    int vergleiche(Ergebnis a, Ergebnis b);

    /** Bester zuerst. */
    default Comparator<Ergebnis> besteZuerst() {
        return (a, b) -> vergleiche(b, a);
    }
}
