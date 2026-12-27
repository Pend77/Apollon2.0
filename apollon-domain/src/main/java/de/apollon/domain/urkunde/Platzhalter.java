package de.apollon.domain.urkunde;

import java.util.Arrays;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Setzt Werte in den Text einer Urkunde ein. {@code {Name}} wird ersetzt. Was in eckigen Klammern steht, erscheint nur,
 * wenn alle Werte darin da sind: {@code [in {Ort} ]ausgetragen}. Sind alle Werte einer Zeile leer, entfällt die Zeile.
 */
public enum Platzhalter {
    NAME("Name", "Schütze oder Mannschaft"),
    VEREIN("Verein", "Verein, bei Mannschaftsmitgliedern die Mannschaft"),
    SCHUETZEN("Schützen", "Mitglieder einer Mannschaft"),
    KLASSE("Klasse", "Klasse, z. B. Recurve Herren"),
    PLATZ("Platz", "Zahl ohne Punkt"),
    RINGE("Ringe", "nur die Zahl"),
    ERGEBNIS("Ergebnis", "z. B. „mit 571 Ringen“ oder „im Finale“"),
    TITEL("Titel", "Meistertitel, nur für den Ersten einer Meisterschaft des DSB"),
    REKORD("Rekord", "Kürzel eines neuen Rekords, z. B. LR"),
    TURNIER("Turnier", "Name des Turniers"),
    MEISTERSCHAFT("Meisterschaft", "z. B. „Landesmeisterschaft“, sonst „Veranstaltung“ mit dem Namen"),
    WETTBEWERB("Wettbewerb", "z. B. Halle oder Feldrunde"),
    DATUM("Datum", "z. B. „vom 6. bis 8. März 2027“ oder „am 6. März 2027“"),
    TAG("Tag", "Datum des letzten Tages, z. B. 08.03.2027"),
    ORT("Ort", "Ort des Turniers"),
    VERANSTALTER("Veranstalter", "Ausrichter des Turniers");

    private static final Pattern FELD = Pattern.compile("\\{([^{}]*)}");
    private static final Pattern GRUPPE = Pattern.compile("\\[([^\\[\\]]*)]");

    private final String wort;
    private final String bedeutung;

    Platzhalter(String wort, String bedeutung) {
        this.wort = wort;
        this.bedeutung = bedeutung;
    }

    public String wort() {
        return wort;
    }

    public String bedeutung() {
        return bedeutung;
    }

    private static Platzhalter von(String wort) {
        return Arrays.stream(values()).filter(p -> p.wort.equalsIgnoreCase(wort.trim())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Den Platzhalter {" + wort + "} gibt es nicht. Möglich sind: "
                        + Arrays.stream(values()).map(p -> "{" + p.wort + "}").collect(Collectors.joining(", ")) + "."));
    }

    /** Meldet unbekannte Platzhalter schon beim Speichern. */
    public static void pruefe(String text) {
        FELD.matcher(text).results().forEach(m -> von(m.group(1)));
    }

    /** @return null, wenn die Zeile entfällt */
    public static String setzeEin(String text, Map<Platzhalter, String> werte) {
        pruefe(text);
        boolean felder = FELD.matcher(text).find();
        String s = GRUPPE.matcher(text).replaceAll(m -> Matcher.quoteReplacement(
                FELD.matcher(m.group(1)).results().allMatch(f -> da(werte, f.group(1))) ? m.group(1) : ""));
        boolean einer = FELD.matcher(s).results().anyMatch(f -> da(werte, f.group(1)));
        if (felder && !einer) return null;
        s = FELD.matcher(s).replaceAll(m -> Matcher.quoteReplacement(wert(werte, m.group(1))));
        return s.replaceAll(" {2,}", " ").trim();
    }

    private static boolean da(Map<Platzhalter, String> werte, String wort) {
        return !wert(werte, wort).isBlank();
    }

    private static String wert(Map<Platzhalter, String> werte, String wort) {
        String w = werte.get(von(wort));
        return w == null ? "" : w;
    }
}
