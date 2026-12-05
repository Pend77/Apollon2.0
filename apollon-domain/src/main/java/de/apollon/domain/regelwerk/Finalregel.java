package de.apollon.domain.regelwerk;

import java.util.List;

/**
 * Ob und wie ein Finale geschossen wird.
 *
 * @param art        Ablauf des Finales
 * @param groessen   erlaubte Größen des Finalfelds
 * @param vorschlag  Obergrenze, die Wizard 1 vorschlägt
 * @param mindestens so viele Teilnehmer bzw. Mannschaften braucht ein Finale mindestens
 */
public record Finalregel(Art art, List<Integer> groessen, int vorschlag, int mindestens) {

    public enum Art {
        /** Finalbaum je Klasse nach Setzliste (DSB, WA und DBSV auf der Scheibe). */
        SETZLISTE,
        /** WA Feld und 3D: Elimination der besten 24, Halbfinale und Medaillen über 4 Ziele (Book 2, 4.5.2.5). */
        WA_PARCOURS,
        /** DBSV Feld, Wald, FeWa, 3D: über alle Bogenklassen mit Bogenfaktor, die besten 16 (WKO 7.5). */
        DBSV_PARCOURS
    }

    public Finalregel {
        groessen = List.copyOf(groessen);
    }
}
