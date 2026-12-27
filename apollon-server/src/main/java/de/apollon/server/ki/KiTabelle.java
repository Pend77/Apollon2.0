package de.apollon.server.ki;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Tabellen, die die KI aus einem Dokument liest (07 Aufgabe I2). Die KI liefert Zeilen mit festen Feldern, daraus
 * wird eine Tabelle mit Kopfzeile wie aus einer CSV-Datei. So laufen Zuordnung und Prüfung durch dieselben Wege wie
 * beim Einlesen einer Datei, und die Oberfläche kann Spalten neu wählen, ohne die KI noch einmal zu fragen.
 */
public final class KiTabelle {

    /**
     * Ein Feld je Zeile.
     *
     * @param schluessel Name im JSON
     * @param kopf       Text der Kopfzeile, so dass die vorhandene Erkennung der Spalten ihn findet
     * @param zahl       ganze Zahl statt Text
     * @param werte      erlaubte Werte, null = frei
     */
    public record Feld(String schluessel, String kopf, String beschreibung, boolean zahl, List<String> werte) {

        public static Feld text(String schluessel, String kopf, String beschreibung) {
            return new Feld(schluessel, kopf, beschreibung, false, null);
        }

        public static Feld zahl(String schluessel, String kopf, String beschreibung) {
            return new Feld(schluessel, kopf, beschreibung, true, null);
        }
    }

    private KiTabelle() {
    }

    /** Schema {"zeilen": [ {Feld: Wert oder null, ...} ]}. Jedes Feld darf null sein. */
    public static ObjectNode schema(ObjectMapper json, List<Feld> felder) {
        ObjectNode zeile = json.createObjectNode();
        zeile.put("type", "object");
        zeile.put("additionalProperties", false);
        ObjectNode eig = zeile.putObject("properties");
        ArrayNode pflicht = zeile.putArray("required");
        for (Feld f : felder) {
            ObjectNode p = eig.putObject(f.schluessel());
            String typ = f.zahl() ? "integer" : "string";
            if (f.werte() != null) auswahlOderNull(p, typ, f.werte());
            else p.putArray("type").add(typ).add("null");
            if (f.beschreibung() != null) p.put("description", f.beschreibung());
            pflicht.add(f.schluessel());
        }
        ObjectNode schema = json.createObjectNode();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        schema.putArray("required").add("zeilen");
        ObjectNode zeilen = schema.putObject("properties").putObject("zeilen");
        zeilen.put("type", "array");
        zeilen.set("items", zeile);
        return schema;
    }

    /**
     * Auswahl oder null als {@code anyOf}: ein Zweig mit Typ und {@code enum}, ein Zweig {@code {"type": "null"}}. Bei
     * enum verlangt die Doku diese Form statt einer Typliste mit null (platform.claude.com/docs/en/build-with-claude/
     * structured-outputs/schema-rules, Nonstandard keywords, gelesen am 26.12.2026, 11 L4 Punkt 6). Neben anyOf stehen
     * nur Beschreibungen, kein type.
     */
    static void auswahlOderNull(ObjectNode feld, String typ, List<String> werte) {
        ArrayNode zweige = feld.putArray("anyOf");
        ObjectNode auswahl = zweige.addObject().put("type", typ);
        ArrayNode e = auswahl.putArray("enum");
        werte.forEach(e::add);
        zweige.addObject().put("type", "null");
    }

    /** Erste Zeile ist die Kopfzeile. Ein Datum als JJJJ-MM-TT wird zu TT.MM.JJJJ wie in deutschen Listen. */
    public static List<List<String>> tabelle(JsonNode antwort, List<Feld> felder) {
        List<List<String>> out = new ArrayList<>();
        out.add(felder.stream().map(Feld::kopf).toList());
        for (JsonNode z : antwort.path("zeilen")) {
            List<String> zeile = new ArrayList<>();
            for (Feld f : felder) zeile.add(text(z.get(f.schluessel())));
            if (zeile.stream().allMatch(String::isEmpty)) continue;
            out.add(zeile);
        }
        return out;
    }

    private static String text(JsonNode w) {
        if (w == null || w.isNull()) return "";
        String t = w.asText().trim().replace('\n', ' ');
        if (t.matches("\\d{4}-\\d{2}-\\d{2}")) return t.substring(8) + "." + t.substring(5, 7) + "." + t.substring(0, 4);
        return t;
    }

    /** CSV mit Semikolon, Felder mit Semikolon oder Anführungszeichen in Anführungszeichen. */
    public static String csv(List<List<String>> tabelle) {
        return tabelle.stream()
                .map(z -> z.stream().map(KiTabelle::zelle).collect(Collectors.joining(";")))
                .collect(Collectors.joining("\n", "", "\n"));
    }

    private static String zelle(String s) {
        if (s.contains(";") || s.contains("\"")) return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }
}
