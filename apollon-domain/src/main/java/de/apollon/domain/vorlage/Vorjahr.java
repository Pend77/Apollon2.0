package de.apollon.domain.vorlage;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * „Turnier wie letztes Jahr anlegen“ (07 Aufgabe G1): Vorschläge für Datum, Name und Termine des neuen Turniers.
 * Keine Regel der SpO, nur Vorbelegung. Das Büro ändert alles im Wizard.
 */
public final class Vorjahr {

    /** „2026/27“ oder „2026/2027“ für Sportjahre über den Jahreswechsel. */
    private static final Pattern ZWEI_JAHRE = Pattern.compile("(?<!\\d)(\\d{4})/(\\d{2}|\\d{4})(?!\\d)");
    private static final Pattern JAHR = Pattern.compile("(?<!\\d)(\\d{4})(?!\\d)");

    private Vorjahr() {
    }

    /**
     * Gleicher Wochentag ein Jahr später (52 Wochen), bei älteren Turnieren so oft, bis der Tag nicht vor heute liegt.
     * Turniere liegen fast immer am Wochenende, deshalb zählt der Wochentag mehr als das Kalenderdatum.
     */
    public static LocalDate datum(LocalDate alt, LocalDate heute) {
        LocalDate neu = alt.plusWeeks(52);
        while (neu.isBefore(heute)) neu = neu.plusWeeks(52);
        return neu;
    }

    /**
     * Name mit dem neuen Jahr: „Kreismeisterschaft Halle 2026“ wird „Kreismeisterschaft Halle 2027“,
     * „Hallensaison 2026/27“ wird „Hallensaison 2027/28“. Nur Jahreszahlen des alten Turniers werden ersetzt.
     */
    public static String name(String alt, LocalDate altDatum, LocalDate neuDatum) {
        int diff = neuDatum.getYear() - altDatum.getYear();
        if (alt == null || diff == 0) return alt;
        int altJahr = altDatum.getYear();
        Matcher z = ZWEI_JAHRE.matcher(alt);
        StringBuilder s = new StringBuilder();
        while (z.find()) {
            int erstes = Integer.parseInt(z.group(1));
            String zweites = z.group(2);
            if (erstes != altJahr && erstes != altJahr - 1) {
                z.appendReplacement(s, Matcher.quoteReplacement(z.group()));
                continue;
            }
            int zweitesNeu = Integer.parseInt(zweites) + diff;
            String zweitesText = zweites.length() == 2 ? String.format("%02d", zweitesNeu % 100) : String.valueOf(zweitesNeu);
            z.appendReplacement(s, (erstes + diff) + "/" + zweitesText);
        }
        z.appendTail(s);
        Matcher j = JAHR.matcher(s.toString());
        StringBuilder out = new StringBuilder();
        while (j.find()) {
            int jahr = Integer.parseInt(j.group(1));
            boolean teilVonZwei = j.start() > 0 && s.charAt(j.start() - 1) == '/'
                    || j.end() < s.length() && s.charAt(j.end()) == '/';
            j.appendReplacement(out, jahr == altJahr && !teilVonZwei ? String.valueOf(jahr + diff) : j.group());
        }
        j.appendTail(out);
        return out.toString();
    }

    /** Wie viele Tage nach dem ersten Turniertag ein Tag liegt, nie negativ. */
    public static int tagVersatz(LocalDate tag, LocalDate beginn) {
        if (tag == null || beginn == null) return 0;
        return (int) Math.max(0, ChronoUnit.DAYS.between(beginn, tag));
    }
}
