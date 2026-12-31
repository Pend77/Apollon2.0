package de.apollon.domain.rekord;

import de.apollon.domain.meldung.Limitliste;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Altersgruppe;
import de.apollon.domain.regelwerk.Bogenklasse;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Rekordliste eines Verbands aus einer Tabelle einlesen (07 Aufgabe F1 Punkt 3). Wie bei den Limitzahlen (E2) werden
 * die Spalten an der Kopfzeile erkannt oder von Hand vorgegeben. Was für die ganze Datei gleich ist (Regelwerk, Ebene,
 * Gebiet, Runde), gibt das Büro einmal vor, eine Spalte der Datei geht vor.
 * <p>
 * Die Klasse steht entweder in einer Spalte („Recurve Herren“, auch mit „Mannschaft“) oder in den Spalten Bogen,
 * Altersklasse und Geschlecht. Erkannt wird über Schlüssel, Kürzel und Namen des Regelwerks. Eine Zeile, die sich nicht
 * eindeutig lesen lässt, bekommt einen Fehler und wird nicht übernommen.
 */
public final class Rekordliste {

    public enum Spalte {
        EBENE("Ebene", List.of("ebene", "rekordart", "art", "rekord")),
        GEBIET("Gebiet", List.of("gebiet", "verband", "kreis", "bezirk", "landesverband", "region")),
        RUNDE("Runde", List.of("runde", "wettbewerb", "disziplin", "rundenart")),
        KLASSE("Klasse", List.of("klasse", "wettkampfklasse", "class", "kategorie")),
        BOGEN("Bogen", List.of("bogen", "bogenart", "bogenklasse", "bow")),
        ALTERSKLASSE("Altersklasse", List.of("altersklasse", "alter", "altersgruppe", "age")),
        GESCHLECHT("Geschlecht", List.of("geschlecht", "mw", "sex", "gender")),
        MANNSCHAFT("Einzel oder Mannschaft", List.of("mannschaft", "einzelmannschaft", "einzel", "team", "typ")),
        RINGE("Ringe", List.of("ringe", "ergebnis", "rekordergebnis", "punkte", "score", "ringzahl")),
        INHABER("Inhaber", List.of("inhaber", "name", "schuetze", "schütze", "rekordhalter", "halter", "athlet")),
        VEREIN("Verein", List.of("verein", "club", "inhaberverein")),
        ORT("Ort", List.of("ort", "austragungsort", "wettkampfort", "veranstaltung")),
        DATUM("Datum", List.of("datum", "date", "tag", "jahr", "aufgestellt", "aufgestelltam"));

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

    /**
     * Was für alle Zeilen gilt, solange die Datei es nicht selbst sagt.
     *
     * @param ebene     null = muss in der Datei stehen
     * @param runde     Schlüssel der Runde, null = muss in der Datei stehen
     * @param distanzen Zahl der Durchgänge, null = gilt für jede Zahl
     */
    public record Vorgabe(Regelwerk regelwerk, Rekordebene ebene, String gebiet, String runde, Integer distanzen) {
    }

    /** @param rekord gelesener Rekord ohne id, null bei Fehler */
    public record Zeile(int zeilennummer, String text, Rekord rekord, String fehler) {
    }

    public record Ergebnis(List<String> kopf, Map<Spalte, Integer> spalten, List<Zeile> zeilen) {
    }

    private Rekordliste() {
    }

    /** Klein, ohne Leerzeichen, Punkte, Bindestriche und Akzente, wie bei den Limitzahlen. */
    public static String normal(String s) {
        return Limitliste.normal(s);
    }

    /** Erkennt die Spalten an der Kopfzeile. Jede Spalte der Datei höchstens einmal. */
    public static Map<Spalte, Integer> erkenne(List<String> kopf) {
        Map<Spalte, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < kopf.size(); i++) {
            String k = normal(kopf.get(i) == null ? "" : kopf.get(i));
            for (Spalte s : Spalte.values()) {
                if (!out.containsKey(s) && s.kopf.stream().map(Rekordliste::normal).anyMatch(k::equals)) {
                    out.put(s, i);
                    break;
                }
            }
        }
        return out;
    }

    /**
     * @param tabelle erste Zeile ist die Kopfzeile, leere Zeilen werden übersprungen
     * @param spaltenVonHand null oder leer = an der Kopfzeile erkennen
     */
    public static Ergebnis lies(List<List<String>> tabelle, Map<Spalte, Integer> spaltenVonHand, Vorgabe vorgabe) {
        if (tabelle.isEmpty()) throw new IllegalArgumentException("Die Datei ist leer.");
        List<String> kopf = tabelle.get(0);
        Map<Spalte, Integer> spalten = spaltenVonHand == null || spaltenVonHand.isEmpty() ? erkenne(kopf) : spaltenVonHand;
        if (!spalten.containsKey(Spalte.RINGE)) {
            throw new IllegalArgumentException("In welcher Spalte stehen die Ringe? Erkannt wurde: " + String.join(", ", kopf));
        }
        if (!spalten.containsKey(Spalte.KLASSE) && !spalten.containsKey(Spalte.BOGEN)) {
            throw new IllegalArgumentException("In welcher Spalte steht die Klasse? Erkannt wurde: " + String.join(", ", kopf));
        }
        Regelwerksdefinition def = vorgabe.regelwerk().definition();
        List<Zeile> zeilen = new ArrayList<>();
        for (int z = 1; z < tabelle.size(); z++) {
            List<String> w = tabelle.get(z);
            if (w.stream().allMatch(x -> x == null || x.isBlank())) continue;
            String text = String.join(", ", w.stream().filter(x -> x != null && !x.isBlank()).map(String::trim).toList());
            try {
                zeilen.add(new Zeile(z + 1, text, zeile(w, spalten, vorgabe, def), null));
            } catch (IllegalArgumentException e) {
                zeilen.add(new Zeile(z + 1, text, null, e.getMessage()));
            }
        }
        return new Ergebnis(kopf, spalten, zeilen);
    }

    private static Rekord zeile(List<String> w, Map<Spalte, Integer> s, Vorgabe v, Regelwerksdefinition def) {
        Integer ringe = zahl(wert(w, s.get(Spalte.RINGE)));
        if (ringe == null) throw new IllegalArgumentException("Die Ringe fehlen.");
        String ebeneText = wert(w, s.get(Spalte.EBENE));
        Rekordebene ebene = ebeneText == null ? v.ebene() : Rekordebene.ausText(ebeneText)
                .orElseThrow(() -> new IllegalArgumentException("Die Ebene „" + ebeneText + "“ ist unbekannt."));
        if (ebene == null) throw new IllegalArgumentException("Welche Ebene hat der Rekord?");
        String gebiet = wert(w, s.get(Spalte.GEBIET));
        if (gebiet == null) gebiet = v.gebiet();
        if (!ebene.mitGebiet() && ebene != Rekordebene.VEREIN) gebiet = null;

        String rundeText = wert(w, s.get(Spalte.RUNDE));
        String runde = rundeText == null ? v.runde() : runde(def, rundeText)
                .orElseThrow(() -> new IllegalArgumentException("Die Runde „" + rundeText + "“ ist unbekannt."));
        if (runde == null) throw new IllegalArgumentException("Zu welcher Runde gehört der Rekord?");

        String klasseText = wert(w, s.get(Spalte.KLASSE));
        boolean mannschaft = mannschaft(wert(w, s.get(Spalte.MANNSCHAFT)), klasseText);
        Klassenkennung klasse = klasse(def, klasseText, wert(w, s.get(Spalte.BOGEN)),
                wert(w, s.get(Spalte.ALTERSKLASSE)), wert(w, s.get(Spalte.GESCHLECHT)));

        String inhaber = wert(w, s.get(Spalte.INHABER));
        if (inhaber == null) throw new IllegalArgumentException("Wer hält den Rekord? Der Name fehlt.");
        return new Rekord(null, v.regelwerk(), runde, v.distanzen(), klasse, mannschaft, ebene, gebiet, ringe, inhaber,
                wert(w, s.get(Spalte.VEREIN)), wert(w, s.get(Spalte.ORT)), datum(wert(w, s.get(Spalte.DATUM))), null);
    }

    static Optional<String> runde(Regelwerksdefinition def, String text) {
        String t = normal(text);
        for (Runde r : def.runden()) {
            if (t.equals(normal(r.schluessel())) || t.equals(normal(r.name()))) return Optional.of(r.schluessel());
        }
        List<Runde> anfang = def.runden().stream().filter(r -> normal(r.name()).startsWith(t)).toList();
        return anfang.size() == 1 ? Optional.of(anfang.get(0).schluessel()) : Optional.empty();
    }

    private static final List<String> MANNSCHAFT_WOERTER = List.of("mannschaft", "team");

    static boolean mannschaft(String art, String klasseText) {
        if (art != null) {
            String a = normal(art);
            return MANNSCHAFT_WOERTER.stream().anyMatch(a::startsWith) || a.equals("m") || a.equals("ja") || a.equals("x");
        }
        if (klasseText == null) return false;
        String k = normal(klasseText);
        return MANNSCHAFT_WOERTER.stream().anyMatch(k::contains);
    }

    /** Klasse aus einer Spalte („Recurve Herren“, „Herren Recurve“) oder aus Bogen, Altersklasse und Geschlecht. */
    static Klassenkennung klasse(Regelwerksdefinition def, String klasseText, String bogenText, String alterText,
                                 String geschlechtText) {
        Bogenklasse bogen = null;
        String rest = null;
        if (klasseText != null) {
            String k = normal(klasseText);
            for (String wort : MANNSCHAFT_WOERTER) k = k.replace(wort, "");
            rest = k;
            List<Bogenklasse> nachLaenge = def.rekordBogenklassen().stream()
                    .sorted(Comparator.comparingInt((Bogenklasse b) -> normal(b.name()).length()).reversed()).toList();
            for (Bogenklasse b : nachLaenge) {
                String n = normal(b.name());
                if (k.startsWith(n)) {
                    bogen = b;
                    rest = k.substring(n.length());
                    break;
                }
                if (k.endsWith(n)) {
                    bogen = b;
                    rest = k.substring(0, k.length() - n.length());
                    break;
                }
            }
        }
        if (bogenText != null) {
            bogen = def.bogenklasseAusText(bogenText)
                    .orElseThrow(() -> new IllegalArgumentException("Der Bogen „" + bogenText + "“ ist unbekannt."));
        }
        if (bogen == null) throw new IllegalArgumentException("Welcher Bogen? In „" + klasseText + "“ ist keiner zu erkennen.");
        String alter = alterText != null ? normal(alterText) : rest;
        if (alter == null || alter.isEmpty()) throw new IllegalArgumentException("Welche Altersklasse? Sie fehlt.");
        Treffer t = altersgruppe(def, alter).orElseThrow(() -> new IllegalArgumentException(
                "Die Altersklasse „" + (alterText != null ? alterText : klasseText) + "“ ist unbekannt."));
        Geschlecht g = geschlechtText != null ? geschlecht(geschlechtText)
                .orElseThrow(() -> new IllegalArgumentException("Das Geschlecht „" + geschlechtText + "“ ist unbekannt."))
                : t.geschlecht() != null ? t.geschlecht()
                : t.gruppe().gemischt() ? Geschlecht.GEMISCHT : null;
        if (g == null) throw new IllegalArgumentException("Männlich oder weiblich? Das Geschlecht fehlt.");
        return new Klassenkennung(bogen.schluessel(), t.gruppe().schluessel(), g);
    }

    private record Treffer(Altersgruppe gruppe, Geschlecht geschlecht) {
    }

    /** Über den Namen der Klasse samt Geschlecht („Damen“, „U18 weiblich“), sonst über Schlüssel oder Kürzel. */
    private static Optional<Treffer> altersgruppe(Regelwerksdefinition def, String normalText) {
        List<Treffer> treffer = new ArrayList<>();
        for (Altersgruppe a : def.altersgruppen()) {
            boolean m = normal(a.nameM()).equals(normalText);
            boolean w = normal(a.nameW()).equals(normalText);
            if (m && w) treffer.add(new Treffer(a, null));
            else if (m) treffer.add(new Treffer(a, Geschlecht.MAENNLICH));
            else if (w) treffer.add(new Treffer(a, Geschlecht.WEIBLICH));
        }
        if (treffer.size() == 1) return Optional.of(treffer.get(0));
        if (!treffer.isEmpty()) return Optional.empty();
        List<Altersgruppe> genau = def.altersgruppen().stream().filter(a -> normalText.equals(normal(a.schluessel()))
                || (!a.kuerzel().isBlank() && normalText.equals(normal(a.kuerzel())))).toList();
        return genau.size() == 1 ? Optional.of(new Treffer(genau.get(0), null)) : Optional.empty();
    }

    static Optional<Geschlecht> geschlecht(String text) {
        String t = normal(text);
        if (List.of("m", "mannlich", "maennlich", "herren", "manner", "maenner", "h", "male", "men").contains(t)) {
            return Optional.of(Geschlecht.MAENNLICH);
        }
        if (List.of("w", "weiblich", "damen", "frauen", "d", "f", "female", "women").contains(t)) {
            return Optional.of(Geschlecht.WEIBLICH);
        }
        if (List.of("x", "mixed", "gemischt", "mix").contains(t)) return Optional.of(Geschlecht.GEMISCHT);
        return Optional.empty();
    }

    private static final List<DateTimeFormatter> DATUM = List.of(
            DateTimeFormatter.ofPattern("d.M.uuuu"), DateTimeFormatter.ofPattern("uuuu-MM-dd"),
            DateTimeFormatter.ofPattern("d.M.uu"), DateTimeFormatter.ofPattern("d/M/uuuu", Locale.ROOT));

    /** Tag als 16.01.2027, 16.1.27 oder 2027-01-16. Steht nur das Jahr da, gilt der 1. Januar. */
    static LocalDate datum(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.matches("\\d{4}")) return LocalDate.of(Integer.parseInt(t), 1, 1);
        for (DateTimeFormatter f : DATUM) {
            try {
                return LocalDate.parse(t, f);
            } catch (DateTimeParseException e) {
                // nächstes Format
            }
        }
        throw new IllegalArgumentException("Das Datum „" + t + "“ ist nicht lesbar. Bitte als 16.01.2027 schreiben.");
    }

    private static String wert(List<String> w, Integer i) {
        if (i == null || i < 0 || i >= w.size() || w.get(i) == null || w.get(i).isBlank()) return null;
        return w.get(i).trim();
    }

    private static Integer zahl(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.matches("\\d+[.,]0+")) t = t.substring(0, t.indexOf(t.contains(".") ? '.' : ','));
        if (!t.matches("\\d+")) throw new IllegalArgumentException("Die Ringe „" + s.trim() + "“ sind keine ganze Zahl.");
        return Integer.parseInt(t);
    }
}
