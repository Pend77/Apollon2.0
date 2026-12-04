package de.apollon.domain.regelwerk;

import de.apollon.domain.model.Geschlecht;

import java.util.Objects;

/** Regelwerksneutrale Identität einer Wettkampfklasse: Schlüssel von Bogenklasse und Altersgruppe plus Geschlecht. */
public record Klassenkennung(String bogenklasse, String altersgruppe, Geschlecht geschlecht) {

    public Klassenkennung {
        Objects.requireNonNull(bogenklasse, "bogenklasse");
        Objects.requireNonNull(altersgruppe, "altersgruppe");
        Objects.requireNonNull(geschlecht, "geschlecht");
    }
}
