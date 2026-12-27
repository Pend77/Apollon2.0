package de.apollon.server.ki;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Bringt ein Zielschema in die Form, die ein Anbieter erlaubt (11 L5 Punkt 9). Das Original bleibt unverändert, jede
 * Antwort prüft {@link Schemapruefung} weiter gegen das Original.
 */
final class Schemaform {

    private Schemaform() {
    }

    /**
     * Strenge Form für OpenAI ({@code strict: true}, developers.openai.com/api/docs/guides/structured-outputs, gelesen am
     * 26.12.2026): jedes Objekt mit {@code additionalProperties: false}, alle Felder in {@code required}. Ein Feld, das
     * vorher nicht Pflicht war, darf dafür null sein. Die Wurzel muss ein Objekt sein.
     */
    static JsonNode streng(JsonNode schema) {
        JsonNode kopie = schema.deepCopy();
        if (kopie instanceof ObjectNode o) streng(o);
        return kopie;
    }

    private static void streng(ObjectNode s) {
        JsonNode eig = s.get("properties");
        if (eig instanceof ObjectNode props) {
            s.put("additionalProperties", false);
            Set<String> pflicht = new HashSet<>();
            if (s.get("required") instanceof ArrayNode r) r.forEach(x -> pflicht.add(x.asText()));
            ArrayNode alle = s.putArray("required");
            for (Iterator<Map.Entry<String, JsonNode>> it = props.fields(); it.hasNext(); ) {
                Map.Entry<String, JsonNode> e = it.next();
                alle.add(e.getKey());
                if (e.getValue() instanceof ObjectNode feld) {
                    if (!pflicht.contains(e.getKey())) nullErlauben(feld);
                    streng(feld);
                }
            }
        }
        if (s.get("items") instanceof ObjectNode items) streng(items);
        for (String k : new String[]{"anyOf", "oneOf"}) {
            if (s.get(k) instanceof ArrayNode zweige) zweige.forEach(z -> {
                if (z instanceof ObjectNode zo) streng(zo);
            });
        }
    }

    private static void nullErlauben(ObjectNode feld) {
        if (feld.get("enum") instanceof ArrayNode werte) {
            boolean da = false;
            for (JsonNode x : werte) da |= x.isNull();
            if (!da) werte.addNull();
        }
        JsonNode typ = feld.get("type");
        if (typ != null && typ.isTextual()) {
            if (!typ.asText().equals("null")) feld.putArray("type").add(typ.asText()).add("null");
        } else if (typ instanceof ArrayNode a) {
            boolean da = false;
            for (JsonNode x : a) da |= x.asText().equals("null");
            if (!da) a.add("null");
        } else if (feld.get("anyOf") instanceof ArrayNode zweige) {
            boolean da = false;
            for (JsonNode z : zweige) da |= "null".equals(z.path("type").asText());
            if (!da) zweige.addObject().put("type", "null");
        }
    }
}
