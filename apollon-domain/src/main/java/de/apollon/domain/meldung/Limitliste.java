package de.apollon.domain.meldung;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Limitzahlen der nächsten Meisterschaft aus einer Tabelle einlesen (07 Aufgabe E2, 04_Offene_Fragen Nr. 44).
 * <p>
 * Die Spalten werden an der Kopfzeile erkannt und lassen sich von Hand zuordnen wie im Export-Wizard. Jede Zeile wird
 * einer Klasse des Turniers zugeordnet: über das Kürzel oder die Ziffer der Klasse, über die Nummer, über den Namen
 * oder über eine früher gemerkte Zuordnung. Was nicht eindeutig ist, bleibt offen und muss geklärt werden.
 */
public final class Limitliste {

    public enum Spalte {
        KLASSE("Klasse", List.of("klasse", "wettkampfklasse", "class", "bezeichnung", "altersklasse", "kategorie")),
        KUERZEL("Kürzel oder Nummer", List.of("kuerzel", "kürzel", "nummer", "nr", "nr.", "klassennummer", "ziffer",
                "spoziffer", "spo", "code", "kennziffer")),
        RINGE("Limitzahl", List.of("limit", "limitzahl", "ringe", "ringzahl", "quali", "qualiringe", "mindestringe",
                "qualifikation", "limitringe")),
        PLAETZE("Plätze", List.of("plaetze", "plätze", "anzahl", "startplaetze", "startplätze", "qualiplaetze"));

        private final String text;
        private final List<String> kopf;

        Spalte(String text, List<String> kopf) {
            this.text = text;
            this.kopf = kopf;
        }

        public String text() {
            return text;
        }
    }

    /** Eine Klasse des Turniers, der eine Zeile zugeordnet werden kann. */
    public record Kandidat(int nummer, String kuerzel, String name) {
    }

    public enum Grund {
        KUERZEL("über das Kürzel"), NUMMER("über die Nummer"), NAME("über den Namen"), GEMERKT("wie beim letzten Mal"),
        OFFEN("nicht erkannt");

        private final String text;

        Grund(String text) {
            this.text = text;
        }

        public String text() {
            return text;
        }
    }

    /**
     * @param text       Klassentext des Dokuments (Kürzel und Name zusammen), Schlüssel für die gemerkte Zuordnung
     * @param ringe      Limitzahl, null wenn leer
     * @param klasse     zugeordnete Klasse, null wenn offen
     * @param fehler     Grund, warum die Zeile nicht gelesen werden kann, sonst null
     */
    public record Zeile(int zeilennummer, String text, Integer ringe, Integer plaetze, Integer klasse, Grund grund,
                        String fehler) {
    }

    /** @param spalten erkannte oder vorgegebene Spalten mit Index */
    public record Ergebnis(List<String> kopf, Map<Spalte, Integer> spalten, List<Zeile> zeilen) {
    }

    private Limitliste() {
    }

    /** Erkennt die Spalten an der Kopfzeile. Unbekannte Spalten fehlen in der Antwort. */
    public static Map<Spalte, Integer> erkenne(List<String> kopf) {
        Map<Spalte, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < kopf.size(); i++) {
            String k = kopf.get(i).toLowerCase(Locale.GERMAN).replace(" ", "").replace("-", "");
            for (Spalte s : Spalte.values()) {
                if (!out.containsKey(s) && s.kopf.contains(k)) {
                    out.put(s, i);
                    break;
                }
            }
        }
        return out;
    }

    /**
     * @param tabelle  erste Zeile ist die Kopfzeile, leere Zeilen werden übersprungen
     * @param vorgabe  Spalten von Hand, null oder leer = an der Kopfzeile erkennen
     * @param gemerkt  frühere Zuordnung: normalisierter Text zu Klassennummer
     */
    public static Ergebnis lies(List<List<String>> tabelle, Map<Spalte, Integer> vorgabe, List<Kandidat> klassen,
                                Map<String, Integer> gemerkt) {
        if (tabelle.isEmpty()) throw new IllegalArgumentException("Die Datei ist leer.");
        List<String> kopf = tabelle.get(0);
        Map<Spalte, Integer> spalten = vorgabe == null || vorgabe.isEmpty() ? erkenne(kopf) : vorgabe;
        if (!spalten.containsKey(Spalte.RINGE)) {
            throw new IllegalArgumentException("In welcher Spalte steht die Limitzahl? Erkannt wurde: " + String.join(", ", kopf));
        }
        if (!spalten.containsKey(Spalte.KLASSE) && !spalten.containsKey(Spalte.KUERZEL)) {
            throw new IllegalArgumentException("In welcher Spalte steht die Klasse? Erkannt wurde: " + String.join(", ", kopf));
        }
        List<Zeile> zeilen = new ArrayList<>();
        for (int z = 1; z < tabelle.size(); z++) {
            List<String> w = tabelle.get(z);
            if (w.stream().allMatch(x -> x == null || x.isBlank())) continue;
            String name = wert(w, spalten.get(Spalte.KLASSE));
            String kuerzel = wert(w, spalten.get(Spalte.KUERZEL));
            String text = String.join(" ", java.util.stream.Stream.of(kuerzel, name).filter(x -> x != null).toList());
            if (text.isBlank()) continue;
            Integer ringe;
            Integer plaetze;
            try {
                ringe = zahl(wert(w, spalten.get(Spalte.RINGE)), "Limitzahl");
                plaetze = zahl(wert(w, spalten.get(Spalte.PLAETZE)), "Zahl der Plätze");
            } catch (IllegalArgumentException e) {
                zeilen.add(new Zeile(z + 1, text, null, null, null, Grund.OFFEN, e.getMessage()));
                continue;
            }
            var treffer = zuordnen(kuerzel, name, klassen, gemerkt.get(normal(text)));
            zeilen.add(new Zeile(z + 1, text, ringe, plaetze, treffer.map(Treffer::nummer).orElse(null),
                    treffer.map(Treffer::grund).orElse(Grund.OFFEN), null));
        }
        return new Ergebnis(kopf, spalten, zeilen);
    }

    private record Treffer(int nummer, Grund grund) {
    }

    /** Eindeutige Zuordnung oder leer. Die Reihenfolge ist Kürzel, Nummer, Name, gemerkte Zuordnung. */
    static Optional<Treffer> zuordnen(String kuerzel, String name, List<Kandidat> klassen, Integer gemerkt) {
        for (String s : java.util.Arrays.asList(kuerzel, name)) {
            if (s == null) continue;
            String n = normal(s);
            var k = eindeutig(klassen.stream().filter(c -> c.kuerzel() != null && normal(c.kuerzel()).equals(n)).toList());
            if (k.isPresent()) return Optional.of(new Treffer(k.get().nummer(), Grund.KUERZEL));
        }
        if (kuerzel != null && kuerzel.trim().matches("\\d+")) {
            int nr = Integer.parseInt(kuerzel.trim());
            var k = eindeutig(klassen.stream().filter(c -> c.nummer() == nr).toList());
            if (k.isPresent()) return Optional.of(new Treffer(nr, Grund.NUMMER));
        }
        for (String s : java.util.Arrays.asList(name, kuerzel)) {
            if (s == null) continue;
            String n = normal(s);
            var k = eindeutig(klassen.stream().filter(c -> c.name() != null && normal(c.name()).equals(n)).toList());
            if (k.isPresent()) return Optional.of(new Treffer(k.get().nummer(), Grund.NAME));
        }
        if (gemerkt != null && klassen.stream().anyMatch(c -> c.nummer() == gemerkt)) {
            return Optional.of(new Treffer(gemerkt, Grund.GEMERKT));
        }
        return Optional.empty();
    }

    private static Optional<Kandidat> eindeutig(List<Kandidat> l) {
        return l.size() == 1 ? Optional.of(l.get(0)) : Optional.empty();
    }

    /**
     * Ist die Limitzahl überhaupt erreichbar? Eine Limitzahl über dem höchsten möglichen Ergebnis ist ein Lesefehler,
     * etwa der KI oder einer verrutschten Spalte (07 I1 Punkt 5).
     *
     * @param hoechstens höchstes Ergebnis der Klasse, siehe {@code Rundenvorgabe.hoechstmoeglich}
     * @return Fehlertext oder null
     */
    public static String pruefeRinge(Integer ringe, int hoechstens) {
        if (ringe == null || hoechstens <= 0 || ringe <= hoechstens) return null;
        return "Die Limitzahl " + ringe + " ist höher als möglich (höchstens " + hoechstens + ").";
    }

    /** Klein, ohne Leerzeichen, Punkte, Bindestriche und Akzente, ß wird ss. Schlüssel für Vergleich und Merken. */
    public static String normal(String s) {
        String n = Normalizer.normalize(s.toLowerCase(Locale.GERMAN), Normalizer.Form.NFD)
                .replace("ß", "ss").replaceAll("\\p{M}", "");
        return n.replaceAll("[\\s.\\-_/]", "");
    }

    private static String wert(List<String> w, Integer i) {
        if (i == null || i < 0 || i >= w.size() || w.get(i) == null || w.get(i).isBlank()) return null;
        return w.get(i).trim();
    }

    private static Integer zahl(String s, String was) {
        if (s == null) return null;
        String t = s.trim();
        // Excel liefert ganze Zahlen manchmal als "280.0"
        if (t.matches("\\d+[.,]0+")) t = t.substring(0, t.indexOf(t.contains(".") ? '.' : ','));
        if (!t.matches("\\d+")) throw new IllegalArgumentException(was + " „" + s.trim() + "“ ist keine ganze Zahl.");
        return Integer.parseInt(t);
    }
}
