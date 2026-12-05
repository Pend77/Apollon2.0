package de.apollon.server.teilnehmer;

import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.model.Geschlecht;
import de.apollon.server.teilnehmer.TeilnehmerService.Angaben;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Liest Teilnehmerlisten aus CSV (Wizard 2 "Datei importieren").
 * Trennzeichen (Semikolon, Komma, Tab) und Spalten werden an der Kopfzeile erkannt.
 * Excel-Dateien speichert man vorher als CSV. Freie Spaltenzuordnung kommt mit dem Export-Wizard.
 */
final class TeilnehmerImport {

    record Zeile(int nummer, Angaben angaben, String fehler) {
    }

    /** Spalte und die Kopfzeilen-Texte, an denen sie erkannt wird (klein geschrieben, ohne Leerzeichen). */
    private static final Map<String, List<String>> SPALTEN = new LinkedHashMap<>();

    static {
        SPALTEN.put("vorname", List.of("vorname", "firstname"));
        SPALTEN.put("nachname", List.of("nachname", "name", "familienname", "lastname"));
        SPALTEN.put("verein", List.of("verein", "club"));
        SPALTEN.put("bogen", List.of("bogen", "bogenart", "bogenklasse"));
        SPALTEN.put("geschlecht", List.of("geschlecht", "g", "m/w", "sex"));
        SPALTEN.put("geburtsdatum", List.of("geburtsdatum", "geboren", "geb", "geb.datum", "jahrgang"));
        SPALTEN.put("pass", List.of("passnummer", "pass", "pass-nr", "passnr", "pass-nr."));
        SPALTEN.put("durchgang", List.of("startgruppe", "durchgang", "gruppe"));
        SPALTEN.put("nation", List.of("nation", "land", "country", "nat", "ioc"));
        // Ringe aus der unteren Meisterschaft für den Limitrechner (04_Offene_Fragen Nr. 42)
        SPALTEN.put("vorleistung", List.of("vorleistung", "ringe", "qualiringe", "quali", "ergebnis", "meldeergebnis"));
        // Weitermeldung an die nächste Meisterschaft (07 E1), Ja oder Nein
        SPALTEN.put("weitermeldung", List.of("weitermeldung", "weitermelden"));
    }

    private static final DateTimeFormatter DEUTSCH = DateTimeFormatter.ofPattern("d.M.yyyy");

    private TeilnehmerImport() {
    }

    static List<Zeile> lies(String text, Regelwerksdefinition regeln) {
        List<String> zeilen = text.lines().filter(z -> !z.isBlank()).toList();
        if (zeilen.isEmpty()) throw new IllegalArgumentException("Die Datei ist leer.");
        char trenner = trennzeichen(zeilen.get(0));
        List<String> kopf = zerlege(zeilen.get(0), trenner);
        Map<String, Integer> spalte = new LinkedHashMap<>();
        for (int i = 0; i < kopf.size(); i++) {
            String k = kopf.get(i).toLowerCase(Locale.GERMAN).replace(" ", "");
            for (var e : SPALTEN.entrySet()) {
                if (!spalte.containsKey(e.getKey()) && e.getValue().contains(k)) {
                    spalte.put(e.getKey(), i);
                    break;
                }
            }
        }
        if (!spalte.containsKey("nachname") || !spalte.containsKey("vorname")) {
            throw new IllegalArgumentException("In der ersten Zeile werden die Spalten Vorname und Nachname gebraucht. "
                    + "Erkannt wurde: " + String.join(", ", kopf));
        }
        List<Zeile> out = new ArrayList<>();
        for (int z = 1; z < zeilen.size(); z++) {
            List<String> w = zerlege(zeilen.get(z), trenner);
            try {
                out.add(new Zeile(z + 1, new Angaben(
                        wert(w, spalte, "vorname"), wert(w, spalte, "nachname"), wert(w, spalte, "verein"),
                        bogen(wert(w, spalte, "bogen"), regeln), geschlecht(wert(w, spalte, "geschlecht")),
                        datum(wert(w, spalte, "geburtsdatum")), wert(w, spalte, "pass"), null,
                        durchgang(wert(w, spalte, "durchgang")), null, null, nation(wert(w, spalte, "nation")),
                        weitermeldung(wert(w, spalte, "weitermeldung")), vorleistung(wert(w, spalte, "vorleistung"))), null));
            } catch (IllegalArgumentException e) {
                out.add(new Zeile(z + 1, null, e.getMessage()));
            }
        }
        return out;
    }

    /** Ringe der Vorleistung, leer = keine. */
    static Integer vorleistung(String text) {
        if (text == null) return null;
        try {
            int r = Integer.parseInt(text.trim());
            if (r < 0) throw new NumberFormatException();
            return r;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Vorleistung „" + text.trim() + "“ ist keine Ringzahl.");
        }
    }

    /** Ja, J, X oder 1 heißt weitermelden, Nein, N oder 0 heißt verzichtet, leer = nicht gefragt. */
    static de.apollon.domain.meldung.Weitermeldung.Wunsch weitermeldung(String text) {
        if (text == null) return null;
        return switch (text.trim().toLowerCase(Locale.GERMAN)) {
            case "ja", "j", "x", "1", "yes", "y" -> de.apollon.domain.meldung.Weitermeldung.Wunsch.JA;
            case "nein", "n", "0", "no" -> de.apollon.domain.meldung.Weitermeldung.Wunsch.NEIN;
            default -> throw new IllegalArgumentException("Weitermeldung „" + text.trim() + "“: bitte Ja oder Nein.");
        };
    }

    /** Land nach IOC oder ISO, unbekannte Kürzel melden die Zeile (07 C5). */
    private static String nation(String text) {
        if (text == null || text.isBlank()) return null;
        return de.apollon.domain.model.Nationen.zu(text).map(de.apollon.domain.model.Nationen.Nation::ioc)
                .orElseThrow(() -> new IllegalArgumentException("Welches Land ist mit „" + text.trim() + "“ gemeint?"));
    }

    private static char trennzeichen(String kopf) {
        if (kopf.contains(";")) return ';';
        if (kopf.contains("\t")) return '\t';
        return ',';
    }

    /** Einfaches CSV mit Anführungszeichen. */
    static List<String> zerlege(String zeile, char trenner) {
        List<String> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inZitat = false;
        for (int i = 0; i < zeile.length(); i++) {
            char c = zeile.charAt(i);
            if (c == '"') {
                if (inZitat && i + 1 < zeile.length() && zeile.charAt(i + 1) == '"') { sb.append('"'); i++; }
                else inZitat = !inZitat;
            } else if (c == trenner && !inZitat) {
                out.add(sb.toString().trim());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        out.add(sb.toString().trim());
        return out;
    }

    private static String wert(List<String> w, Map<String, Integer> spalte, String name) {
        Integer i = spalte.get(name);
        if (i == null || i >= w.size() || w.get(i).isBlank()) return null;
        return w.get(i);
    }

    /** Schlüssel der Bogenklasse aus dem Text der Importzeile (07 Aufgabe B2). */
    static String bogen(String s, Regelwerksdefinition regeln) {
        if (s == null) return null;
        return regeln.bogenklasseAusText(s).map(b -> b.schluessel())
                .orElseThrow(() -> new IllegalArgumentException("Bogen \"" + s + "\" ist unbekannt."));
    }

    static Geschlecht geschlecht(String s) {
        if (s == null) return null;
        String g = s.toLowerCase(Locale.GERMAN);
        if (g.startsWith("m") || g.startsWith("h")) return Geschlecht.MAENNLICH;
        if (g.startsWith("w") || g.startsWith("d") || g.startsWith("f")) return Geschlecht.WEIBLICH;
        throw new IllegalArgumentException("Geschlecht \"" + s + "\" ist unbekannt.");
    }

    static LocalDate datum(String s) {
        if (s == null) return null;
        try {
            if (s.matches("\\d{4}-\\d{2}-\\d{2}")) return LocalDate.parse(s);
            return LocalDate.parse(s, DEUTSCH);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Geburtsdatum \"" + s + "\" ist kein Datum wie 31.12.2010.");
        }
    }

    private static Integer durchgang(String s) {
        if (s == null) return null;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Startgruppe \"" + s + "\" ist keine Zahl.");
        }
    }
}
