package de.apollon.domain.regelwerk;

/** Wie die Helfer am Tablet eingeben. */
public enum Eingabeart {
    /** Ein Wert je Pfeil, z. B. 10, 9, X, M. */
    PFEILWERTE,
    /**
     * Je Ziel: mit dem wievielten Pfeil welche Zone getroffen wurde, oder kein Treffer (DBSV Wald und 3D,
     * DFBV Tierbild und 3D). Der Fachkern rechnet daraus den Wert (Zonenwertung, Aufgabe B3).
     */
    TREFFER_NACH_PFEIL
}
