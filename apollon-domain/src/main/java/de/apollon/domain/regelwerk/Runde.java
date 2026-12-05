package de.apollon.domain.regelwerk;

import de.apollon.domain.model.Turniertyp;

/**
 * Eine Runde eines Regelwerks, z. B. DSB Halle, DBSV 144er, DFBV Flint (07 Aufgabe B2).
 * Die "Distanz" ist ein Teil der Runde (in der Oberfläche "Durchgang"), bei Parcours eine Hälfte der Ziele.
 *
 * @param schluessel        eindeutig innerhalb des Regelwerks, wird gespeichert
 * @param grundform         Turnierart für Ablauf, Scheibenplan und Zettel (Halle, im Freien, Feld, 3D)
 * @param standardDistanzen Vorschlag in Wizard 1
 * @param maxDistanzen      höchstens so viele Distanzen
 * @param pfeileProDistanz  Pfeile bzw. Ziele je Distanz (bei Treffer nach Pfeil ein Eintrag je Ziel)
 * @param pfeileProPasse    für Schießzettel und Eingabe
 * @param gruppeMin         kleinste Gruppe je Scheibe oder Ziel
 * @param gruppeMax         größte Gruppe je Scheibe oder Ziel
 * @param maxScheiben       höchstens so viele Scheiben je Startgruppe
 * @param hinweis           Text für Wizard 1, z. B. "Nur Freizeitrunde", sonst null
 */
public record Runde(String schluessel, String name, Disziplin disziplin, Turniertyp grundform,
                    int standardDistanzen, int maxDistanzen, int pfeileProDistanz, int pfeileProPasse,
                    Entfernungseinheit einheit, Eingabeart eingabeart, int gruppeMin, int gruppeMax,
                    int maxScheiben, boolean finaleMoeglich, String hinweis) {

    /** Ziele statt Scheiben. */
    public boolean parcours() {
        return disziplin.parcours();
    }
}
