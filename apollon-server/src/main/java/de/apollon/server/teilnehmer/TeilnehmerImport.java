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
 * Liest Teilnehmerlisten aus einer Tabelle (Wizard 2 „Datei importieren“, 14 M5). Die Tabelle kommt aus CSV oder Excel
 * über {@link de.apollon.server.datei.Tabellendatei}. Die Kopfzeile darf unter Titelzeilen stehen. Spalten werden an ihr
 * erkannt oder von Hand zugeordnet.
 */
final class TeilnehmerImport {

    /**
     * @param meldeklasse Klasse, in der die untere Meisterschaft meldet (14 M9), null ohne Angabe
     * @param hinweis     Hinweis der unteren Meisterschaft, z. B. zum neuen Sportjahr
     */
    record Zeile(int nummer, Angaben angaben, String fehler, String meldeklasse, String hinweis) {
        Zeile(int nummer, Angaben angaben, String fehler) {
            this(nummer, angaben, fehler, null, null);
        }
    }

    /**
     * @param kopfzeile   Nummer der Kopfzeile in der Datei
     * @param spalten     Spalte (Schlüssel aus {@link #NAMEN}) zu Index im Kopf
     * @param fehlt       welche Spalte das Büro noch zeigen muss, null = alles da
     * @param herkunft    von welcher Meisterschaft die Datei kommt (14 M9), null ohne Angabe
     * @param stand       wann sie geschrieben wurde, null ohne Angabe
     * @param zweistellig Beispiel für ein zweistelliges Geburtsjahr, das noch bestätigt werden muss, sonst null
     */
    record Ergebnis(int kopfzeile, List<String> kopf, Map<String, Integer> spalten, String fehlt, String zweistellig,
                    List<Zeile> zeilen, String herkunft, java.time.LocalDateTime stand) {
    }

    /** So viele Zeilen von oben kann die Kopfzeile stehen. */
    private static final int KOPF_SUCHE = 10;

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
        // Meldekette (14 M9): Klasse der nächsten Meisterschaft, Herkunft und Stand der Datei
        SPALTEN.put("meldeklasse", List.of("meldeklasse", "gemeldet als"));
        SPALTEN.put("meldehinweis", List.of("hinweis zur meldung"));
        SPALTEN.put("herkunft", List.of("herkunft"));
        SPALTEN.put("dateistand", List.of("stand der datei"));
    }

    private static final DateTimeFormatter DEUTSCH = DateTimeFormatter.ofPattern("d.M.yyyy");

    private TeilnehmerImport() {
    }

    /** Namen der Spalten für die Zuordnung von Hand. */
    static final Map<String, String> NAMEN = new LinkedHashMap<>();

    static {
        NAMEN.put("vorname", "Vorname");
        NAMEN.put("nachname", "Nachname");
        NAMEN.put("verein", "Verein");
        NAMEN.put("bogen", "Bogen");
        NAMEN.put("geschlecht", "Geschlecht");
        NAMEN.put("geburtsdatum", "Geburtsdatum");
        NAMEN.put("pass", "Passnummer");
        NAMEN.put("durchgang", "Startgruppe");
        NAMEN.put("nation", "Land");
        NAMEN.put("vorleistung", "Vorleistung");
        NAMEN.put("weitermeldung", "Weitermeldung");
        NAMEN.put("meldeklasse", "Meldeklasse");
    }

    /**
     * @param vonHand     Spalten von Hand, null oder leer = an der Kopfzeile erkennen
     * @param jahr        Jahr des Turniers, danach richtet sich das Jahrhundert zweistelliger Jahre
     * @param zweistellig true = das Büro hat die zweistelligen Geburtsjahre bestätigt
     */
    static Ergebnis lies(List<List<String>> tabelle, Map<String, Integer> vonHand, Regelwerksdefinition regeln, int jahr,
                         boolean zweistellig) {
        int k = kopfzeile(tabelle);
        List<String> kopf = tabelle.get(k);
        Map<String, Integer> spalte = vonHand == null || vonHand.isEmpty() ? erkenne(kopf) : vonHand;
        List<String> fehlen = java.util.stream.Stream.of("vorname", "nachname").filter(s -> !spalte.containsKey(s)).map(NAMEN::get).toList();
        if (!fehlen.isEmpty()) {
            return new Ergebnis(k + 1, kopf, spalte, "In welcher Spalte steht der " + String.join(" und in welcher der ", fehlen) + "?",
                    null, List.of(), null, null);
        }
        String frage = null;
        String herkunft = null;
        java.time.LocalDateTime stand = null;
        List<Zeile> out = new ArrayList<>();
        for (int z = k + 1; z < tabelle.size(); z++) {
            List<String> w = tabelle.get(z);
            if (leer(w)) continue;
            if (herkunft == null) herkunft = wert(w, spalte, "herkunft");
            if (stand == null) stand = zeitpunkt(wert(w, spalte, "dateistand"));
            try {
                String geboren = wert(w, spalte, "geburtsdatum");
                String voll = vierstellig(geboren, jahr);
                if (voll != null) {
                    if (frage == null) frage = geboren + " wird " + voll;
                    if (!zweistellig) {
                        throw new IllegalArgumentException("Das Geburtsjahr in „" + geboren + "“ hat nur zwei Ziffern. Ist " + voll + " gemeint?");
                    }
                    geboren = voll;
                }
                out.add(new Zeile(z + 1, new Angaben(
                        wert(w, spalte, "vorname"), wert(w, spalte, "nachname"), wert(w, spalte, "verein"),
                        bogen(wert(w, spalte, "bogen"), regeln), geschlecht(wert(w, spalte, "geschlecht")),
                        datum(geboren), wert(w, spalte, "pass"), null,
                        durchgang(wert(w, spalte, "durchgang")), null, null, nation(wert(w, spalte, "nation")),
                        weitermeldung(wert(w, spalte, "weitermeldung")), vorleistung(wert(w, spalte, "vorleistung"))), null,
                        wert(w, spalte, "meldeklasse"), wert(w, spalte, "meldehinweis")));
            } catch (IllegalArgumentException e) {
                out.add(new Zeile(z + 1, null, e.getMessage()));
            }
        }
        return new Ergebnis(k + 1, kopf, spalte, null, frage, out, herkunft, stand);
    }

    static final DateTimeFormatter STAND = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    /** Stand der Datei, wie ihn die Meldedatei schreibt. Unlesbar heißt ohne Angabe, daran hängt nichts. */
    private static java.time.LocalDateTime zeitpunkt(String s) {
        if (s == null) return null;
        try {
            return java.time.LocalDateTime.parse(s.trim(), STAND);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Spalten an der Kopfzeile erkennen, jede höchstens einmal. */
    private static Map<String, Integer> erkenne(List<String> kopf) {
        Map<String, Integer> spalte = new LinkedHashMap<>();
        for (int i = 0; i < kopf.size(); i++) {
            String k = normal(kopf.get(i));
            for (var e : SPALTEN.entrySet()) {
                if (!spalte.containsKey(e.getKey()) && e.getValue().stream().anyMatch(x -> normal(x).equals(k))) {
                    spalte.put(e.getKey(), i);
                    break;
                }
            }
        }
        return spalte;
    }

    private static String normal(String s) {
        return s.toLowerCase(Locale.GERMAN).replaceAll("[\\s.:*-]", "");
    }

    /**
     * Die Zeile unter den ersten zehn mit den meisten erkannten Spalten, bei Gleichstand die obere. Wird nichts erkannt,
     * ist es die erste Zeile mit mehr als einem Feld, denn ein Titel steht allein in seiner Zeile.
     */
    private static int kopfzeile(List<List<String>> tabelle) {
        int beste = -1;
        int meiste = 0;
        int ersteBreite = -1;
        int erste = -1;
        for (int z = 0, gelesen = 0; z < tabelle.size() && gelesen < KOPF_SUCHE; z++) {
            List<String> w = tabelle.get(z);
            if (leer(w)) continue;
            gelesen++;
            if (erste < 0) erste = z;
            if (ersteBreite < 0 && w.stream().filter(x -> !x.isBlank()).count() > 1) ersteBreite = z;
            int n = erkenne(w).size();
            if (n > meiste) {
                meiste = n;
                beste = z;
            }
        }
        if (erste < 0) throw new IllegalArgumentException("Die Datei ist leer.");
        return beste >= 0 && meiste > 1 ? beste : ersteBreite >= 0 ? ersteBreite : erste;
    }

    private static boolean leer(List<String> w) {
        return w.stream().allMatch(String::isBlank);
    }

    /**
     * Ein Datum mit zweistelligem Jahr als TT.MM.JJJJ, sonst null. Das Jahrhundert ist das letzte, mit dem die Person
     * beim Turnier schon geboren ist.
     */
    static String vierstellig(String s, int jahr) {
        if (s == null || !s.matches("\\d{1,2}\\.\\d{1,2}\\.\\d{2}")) return null;
        int punkt = s.lastIndexOf('.');
        int kurz = Integer.parseInt(s.substring(punkt + 1));
        int voll = jahr / 100 * 100 + kurz;
        return s.substring(0, punkt + 1) + (voll > jahr ? voll - 100 : voll);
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
        // 3/4/2012 kann der 3. April oder der 4. März sein, darum nie raten (14 M5)
        if (s.matches("\\d{1,2}/\\d{1,2}/\\d{2,4}")) {
            throw new IllegalArgumentException("Welcher Tag ist mit „" + s + "“ gemeint? Bitte als Tag.Monat.Jahr schreiben, z. B. 31.12.2010.");
        }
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
