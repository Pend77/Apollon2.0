package de.apollon.domain.mannschaft;

import de.apollon.domain.model.Ergebnis;

import java.util.List;

/**
 * @param summe        Summe der gewerteten Schützen, null wenn geplatzt
 * @param gewertet     IDs der Schützen, die in die Wertung eingehen
 * @param gestrichen   IDs der Streichergebnisse
 */
public record Mannschaftsergebnis(Status status, Ergebnis summe, List<String> gewertet, List<String> gestrichen) {

    public enum Status { GEWERTET, GEPLATZT }

    public boolean geplatzt() {
        return status == Status.GEPLATZT;
    }
}
