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
}
