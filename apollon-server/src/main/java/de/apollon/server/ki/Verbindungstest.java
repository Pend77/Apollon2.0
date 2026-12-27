package de.apollon.server.ki;

import java.util.List;

/**
 * Ergebnis von „Verbindung testen“ in den Einstellungen (11 Aufgabe L4 Punkt 5): vier Schritte, jeder mit eigenem
 * Ergebnis. Nach dem ersten Fehler werden die übrigen ausgelassen.
 *
 * @param bereit alle Schritte sind gelungen
 */
public record Verbindungstest(boolean bereit, List<Schritt> schritte) {

    public enum Ergebnis { JA, NEIN, AUSGELASSEN }

    /**
     * @param frage    was geprüft wurde, als Frage für die Oberfläche
     * @param ergebnis Ausgang des Schritts
     * @param text     Erklärung in Klartext. Bei einem Fehler mit HTTP-Code und der Meldung des Anbieters, damit sich
     *                 die Ursache belegen lässt. Nie mit Schlüssel oder Dokumentinhalt
     */
    public record Schritt(String frage, Ergebnis ergebnis, String text) {
    }
}
