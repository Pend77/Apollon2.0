package de.apollon.domain.regelwerk;

import de.apollon.domain.model.Geschlecht;

/**
 * Altersklasse eines Regelwerks (07 Aufgabe B2). Wie das Alter gerechnet wird, entscheidet die
 * {@link Regelwerksdefinition} (DSB und DBSV Alter im Sportjahr, WA Jahr des Geburtstags, DFBV Alter am ersten Tag).
 *
 * @param schluessel wird gespeichert (DSB: Name des Enums {@link de.apollon.domain.model.Altersklasse})
 * @param kuerzel    für Klassenkürzel, z. B. "U18" oder DFBV-Code
 * @param vonAlter   kleinstes Alter nach der Altersregel des Regelwerks
 * @param bisAlter   größtes Alter
 * @param national   false für Klassen, die auf der höchsten Ebene nicht ausgeschrieben werden
 * @param gemischt   true, wenn die Klasse üblicherweise ohne Trennung nach Geschlecht geschossen wird
 */
public record Altersgruppe(String schluessel, String kuerzel, String nameM, String nameW, int vonAlter, int bisAlter,
                           boolean national, boolean gemischt) {

    public String name(Geschlecht g) {
        return g == Geschlecht.WEIBLICH ? nameW : nameM;
    }

    public boolean passt(int alter) {
        return alter >= vonAlter && alter <= bisAlter;
    }
}
