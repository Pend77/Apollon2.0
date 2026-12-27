package de.apollon.domain.mannschaft;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Wie eine Mannschaft zusammengesetzt und gewertet wird. Wird in Wizard 1 Schritt 6 gewählt.
 *
 * @param minSchuetzen       Mindestzahl gemeldeter Schützen
 * @param maxSchuetzen       Höchstzahl gemeldeter Schützen
 * @param gewertet           wie viele der besten Schützen zählen
 * @param gleicherVerein     alle Schützen aus demselben Verein
 * @param gleicheKlasse      alle Schützen aus derselben Wettkampfklasse
 */
public record Mannschaftsregel(String bezeichnung, int minSchuetzen, int maxSchuetzen, int gewertet,
                               boolean gleicherVerein, boolean gleicheKlasse) {

    /** SpO 0.7.2.2: drei Schützen desselben Vereins und derselben Klasse, nur komplette Mannschaften. */
    public static final Mannschaftsregel SPO = new Mannschaftsregel("Nach Sportordnung (3 Schützen, alle zählen)",
            3, 3, 3, true, true);

    /**
     * Wie im alten Apollon: 2 bis 4 Schützen, die besten 3 zählen (Streichergebnis).
     * Für Vereins- und offene Turniere. Klassen dürfen gemischt werden (offene Klasse).
     */
    public static final Mannschaftsregel APOLLON = new Mannschaftsregel("Frei (2 bis 4 Schützen, beste 3 zählen)",
            2, 4, 3, true, false);

    /**
     * Mixed-Team im Finale: eine Frau und ein Mann, beide zählen (SpO 6.5.3.3.2). Nicht in Wizard 1 wählbar,
     * gilt nur für die in Wizard 6 gebildeten Mixed-Teams.
     */
    public static final Mannschaftsregel MIXED = new Mannschaftsregel("Mixed (eine Frau und ein Mann, beide zählen)",
            2, 2, 2, true, false);

    /** Wählbare Regeln mit ihrem Schlüssel für Speicherung und Oberfläche. */
    public static final Map<String, Mannschaftsregel> ALLE = mapOf();

    private static Map<String, Mannschaftsregel> mapOf() {
        Map<String, Mannschaftsregel> m = new LinkedHashMap<>();
        m.put("SPO", SPO);
        m.put("APOLLON", APOLLON);
        return Collections.unmodifiableMap(m);
    }

    /** Wizard 1 Schritt 6: Meisterschaft nach Sportordnung (SpO 0.7.2.2), sonst frei. */
    public static String vorschlag(boolean meisterschaft) {
        return meisterschaft ? "SPO" : "APOLLON";
    }

    /**
     * Dieselbe Regel für ein reines Mannschaftsturnier (07 H2, 04_Offene_Fragen Nr. 69): mindestens 3 Schützen, bei der
     * freien Regel also 3 bis 4. Die Schützen stehen fest, Ersatz und Wechsel gibt es nicht.
     */
    public Mannschaftsregel fuerMannschaftsturnier() {
        return minSchuetzen >= 3 ? this : new Mannschaftsregel("Frei (3 bis 4 Schützen, beste 3 zählen)", 3,
                maxSchuetzen, gewertet, gleicherVerein, gleicheKlasse);
    }

    /** Schlüssel einer Regel, z. B. "SPO". */
    public static String schluessel(Mannschaftsregel regel) {
        return ALLE.entrySet().stream().filter(e -> e.getValue().equals(regel)).map(Map.Entry::getKey).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Diese Art, Mannschaften zu bilden, gibt es nicht."));
    }

    public static Mannschaftsregel vonSchluessel(String schluessel) {
        Mannschaftsregel r = ALLE.get(schluessel);
        if (r == null) throw new IllegalArgumentException("Diese Art, Mannschaften zu bilden, gibt es nicht.");
        return r;
    }
}
