package de.apollon.domain.wertung;

/**
 * Zeile einer Ergebnisliste.
 *
 * @param platz         Platz in der Ergebnisliste oder null ohne Ergebnis. Gleichwertige Schützen teilen den Platz
 *                      (SpO 6.4.3.1.1 und 6.5.3.1.1).
 * @param setzposition  eindeutige Position für die Finaltabelle (Auswahltabelle). Hier entscheidet bei
 *                      Gleichwertigkeit das Los. Null ohne Ergebnis.
 * @param gleichstand   true, wenn ein anderer Schütze denselben Platz hat
 * @param kennzeichen   "S" bei Stechen, "L" bei Los, sonst leer (wie in Apollon)
 */
public record Platzierung(Wertungseintrag eintrag, Integer platz, Integer setzposition, boolean gleichstand, String kennzeichen) {
}
