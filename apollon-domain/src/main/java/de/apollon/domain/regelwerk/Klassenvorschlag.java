package de.apollon.domain.regelwerk;

import java.util.Optional;

/**
 * Wizard 2: Klasse nach Alter und, wenn sie nicht angeboten wird, die nächste erlaubte.
 *
 * @param ermittelt  Klasse nach der Altersregel des Regelwerks
 * @param klasse     angebotene Klasse, in der der Schütze startet, leer wenn keine passt
 * @param ausgewichen true, wenn nicht die ermittelte Klasse vorgeschlagen wird
 */
public record Klassenvorschlag(Klassenkennung ermittelt, Optional<Klassenkennung> klasse, boolean ausgewichen) {
}
