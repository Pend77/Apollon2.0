package de.apollon.server.ki;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Was die KI aus einem Dokument lesen soll (07 Aufgabe I1).
 *
 * @param anweisung Aufgabe in Worten, z. B. „Lies die Limitzahlen je Klasse.“
 * @param schema    JSON-Schema der Antwort. Jedes Objekt braucht {@code additionalProperties: false} und
 *                  {@code required}, Zahlengrenzen kennt die API nicht, die prüft der Aufrufer selbst.
 */
public record Zielschema(String anweisung, JsonNode schema) {
}
