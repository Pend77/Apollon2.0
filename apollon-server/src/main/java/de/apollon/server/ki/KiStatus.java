package de.apollon.server.ki;

/**
 * Kann die KI gerade helfen? Die Oberfläche graut die KI-Knöpfe sonst aus (07 Aufgabe I1 Punkt 3).
 *
 * @param eingerichtet ein Schlüssel ist gespeichert
 * @param erreichbar   die KI hat eben geantwortet und den Schlüssel angenommen
 * @param hinweis      warum es nicht geht, als Satz für die Oberfläche, sonst null
 */
public record KiStatus(boolean eingerichtet, boolean erreichbar, String modell, String hinweis) {
}
