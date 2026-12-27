package de.apollon.server.ki;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Prüft eine Antwort der KI gegen ihr JSON-Schema (07 Aufgabe I1 Punkt 5). Die API hält sich bei strukturierter
 * Ausgabe schon daran, geprüft wird trotzdem, weil eine abgelehnte oder abgeschnittene Antwort davon abweichen kann.
 * Kennt nur, was die Schemata in Apollon brauchen: type (auch als Liste mit "null"), properties, required,
 * additionalProperties, items, enum und anyOf.
 */
public final class Schemapruefung {

    private Schemapruefung() {
    }

    /** @return gefundene Abweichungen mit Pfad, leer wenn alles passt */
    public static List<String> pruefe(JsonNode schema, JsonNode wert) {
        List<String> fehler = new ArrayList<>();
        pruefe(schema, wert, "$", fehler);
        return fehler;
    }

    private static void pruefe(JsonNode schema, JsonNode wert, String pfad, List<String> fehler) {
        if (wert == null || wert.isMissingNode()) {
            fehler.add(pfad + " fehlt");
            return;
        }
        if (schema.has("anyOf")) {
            // Gilt, wenn ein Zweig ohne Abweichung passt (11 L4 Punkt 6: Auswahl oder null)
            for (JsonNode zweig : schema.get("anyOf")) {
                List<String> f = new ArrayList<>();
                pruefe(zweig, wert, pfad, f);
                if (f.isEmpty()) return;
            }
            fehler.add(pfad + (wert.isNull() ? " darf nicht leer sein" : " hat einen unbekannten Wert"));
            return;
        }
        if (!typPasst(schema.get("type"), wert)) {
            fehler.add(pfad + " hat den falschen Typ");
            return;
        }
        if (schema.has("enum") && !wert.isNull()) {
            boolean drin = false;
            for (JsonNode e : schema.get("enum")) drin |= e.equals(wert);
            if (!drin) fehler.add(pfad + " hat einen unbekannten Wert");
        }
        if (wert.isObject()) {
            JsonNode eigenschaften = schema.path("properties");
            for (JsonNode r : schema.path("required")) {
                if (!wert.has(r.asText())) fehler.add(pfad + "." + r.asText() + " fehlt");
            }
            Set<String> bekannt = new HashSet<>();
            eigenschaften.fieldNames().forEachRemaining(bekannt::add);
            wert.fieldNames().forEachRemaining(f -> {
                if (bekannt.contains(f)) pruefe(eigenschaften.get(f), wert.get(f), pfad + "." + f, fehler);
                else if (schema.path("additionalProperties").isBoolean() && !schema.get("additionalProperties").asBoolean()) {
                    fehler.add(pfad + "." + f + " ist nicht vorgesehen");
                }
            });
        }
        if (wert.isArray() && schema.has("items")) {
            for (int i = 0; i < wert.size(); i++) pruefe(schema.get("items"), wert.get(i), pfad + "[" + i + "]", fehler);
        }
    }

    private static boolean typPasst(JsonNode typ, JsonNode wert) {
        if (typ == null) return true;
        if (typ.isArray()) {
            for (JsonNode t : typ) if (typPasst(t, wert)) return true;
            return false;
        }
        return switch (typ.asText()) {
            case "object" -> wert.isObject();
            case "array" -> wert.isArray();
            case "string" -> wert.isTextual();
            case "integer" -> wert.isIntegralNumber();
            case "number" -> wert.isNumber();
            case "boolean" -> wert.isBoolean();
            case "null" -> wert.isNull();
            default -> true;
        };
    }
}
