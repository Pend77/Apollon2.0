package de.apollon.server.ki;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Prüfung der KI-Antwort gegen ihr Schema (07 Aufgabe I1 Punkt 5). */
class SchemapruefungTest {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void typPflichtfelderUndWerte() throws Exception {
        JsonNode schema = json.readTree("""
                {"type":"object","additionalProperties":false,"required":["name","geschlecht"],
                 "properties":{"name":{"type":"string"},"ringe":{"type":["integer","null"]},
                   "geschlecht":{"type":"string","enum":["M","W"]}}}""");
        assertThat(Schemapruefung.pruefe(schema, json.readTree("{\"name\":\"A\",\"geschlecht\":\"W\",\"ringe\":null}"))).isEmpty();
        assertThat(Schemapruefung.pruefe(schema, json.readTree("{\"name\":\"A\"}"))).containsExactly("$.geschlecht fehlt");
        assertThat(Schemapruefung.pruefe(schema, json.readTree("{\"name\":1,\"geschlecht\":\"X\",\"alter\":3}")))
                .containsExactlyInAnyOrder("$.name hat den falschen Typ", "$.geschlecht hat einen unbekannten Wert",
                        "$.alter ist nicht vorgesehen");
        assertThat(Schemapruefung.pruefe(schema, json.readTree("[]"))).containsExactly("$ hat den falschen Typ");
    }

    /** Auswahl oder null als anyOf, wie die strukturierte Ausgabe es bei enum verlangt (11 L4 Punkt 6). */
    @Test
    void auswahlOderNull() throws Exception {
        JsonNode schema = json.readTree("""
                {"type":"object","additionalProperties":false,"required":["g"],
                 "properties":{"g":{"anyOf":[{"type":"string","enum":["m","w"]},{"type":"null"}],"description":"Geschlecht"}}}""");
        assertThat(Schemapruefung.pruefe(schema, json.readTree("{\"g\":\"w\"}"))).isEmpty();
        assertThat(Schemapruefung.pruefe(schema, json.readTree("{\"g\":null}"))).isEmpty();
        assertThat(Schemapruefung.pruefe(schema, json.readTree("{\"g\":\"x\"}"))).containsExactly("$.g hat einen unbekannten Wert");
        assertThat(Schemapruefung.pruefe(schema, json.readTree("{\"g\":3}"))).containsExactly("$.g hat einen unbekannten Wert");

        // So bauen KiTabelle und KiLesen jedes Feld mit Auswahl: anyOf, kein type daneben, null als eigener Zweig
        JsonNode tabelle = KiTabelle.schema(json, KiLesen.MELDUNG);
        JsonNode g = tabelle.path("properties").path("zeilen").path("items").path("properties").path("geschlecht");
        assertThat(g.has("type")).isFalse();
        assertThat(g.path("anyOf").toString()).isEqualTo("[{\"type\":\"string\",\"enum\":[\"m\",\"w\"]},{\"type\":\"null\"}]");
        assertThat(tabelle.toString()).doesNotContain("\"enum\":[\"m\",\"w\",null]");
    }
}
