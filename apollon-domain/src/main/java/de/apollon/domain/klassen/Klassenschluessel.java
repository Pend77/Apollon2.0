package de.apollon.domain.klassen;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;

import java.util.Optional;

/** Fachliche Identität einer Wettkampfklasse, z. B. Recurve Damen. */
public record Klassenschluessel(Bogenart bogen, Altersklasse altersklasse, Geschlecht geschlecht) {

    public String bezeichnung() {
        Geschlecht g = geschlecht == Geschlecht.GEMISCHT ? Geschlecht.MAENNLICH : geschlecht;
        return bogen.bezeichnung() + " " + altersklasse.bezeichnung(g);
    }

    /** SpO-Ziffer, z. B. 6.20.11 für Recurve Damen Halle. Leer, wenn für den Typ unbekannt. */
    public Optional<String> spoZiffer(Turniertyp typ) {
        String basis = bogen.spoBasis(typ);
        if (basis == null) return Optional.empty();
        Geschlecht g = geschlecht == Geschlecht.GEMISCHT ? Geschlecht.MAENNLICH : geschlecht;
        return Optional.of(basis + "." + altersklasse.nummer(g));
    }
}
