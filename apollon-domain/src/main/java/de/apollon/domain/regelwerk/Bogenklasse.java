package de.apollon.domain.regelwerk;

/**
 * Bogenart eines Regelwerks (07 Aufgabe B2), z. B. DSB Recurve, DBSV Jb, DFBV BH-R.
 *
 * @param schluessel wird gespeichert (DSB: Name des Enums {@link de.apollon.domain.model.Bogenart})
 * @param kuerzel    für Klassenkürzel, z. B. "R" bei WA, "Rc" beim DBSV, "6" beim DFBV
 * @param gruppe     Gruppe im Regelwerk, z. B. DBSV "mit Visier", sonst null
 * @param visier     true für Bögen mit Visier
 */
public record Bogenklasse(String schluessel, String kuerzel, String name, String gruppe, boolean visier) {
}
