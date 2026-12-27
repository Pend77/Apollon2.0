package de.apollon.domain.altdaten;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Datumsangaben des alten Apollon. Startzeiten, Titel und Rekorde sind dort freier Text, z. B. „Freitag 06.03.2026
 * 10:00 Uhr“, „Berlin, 06. - 08. März 2026“ oder „30.07.-01.08.21“.
 */
public final class Altdatum {

    private static final List<String> MONATE = List.of("januar", "februar", "märz", "april", "mai", "juni", "juli",
            "august", "september", "oktober", "november", "dezember");
    private static final Pattern ISO = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})(?:T.*)?");
    private static final Pattern VOLL = Pattern.compile("(?<!\\d)(\\d{1,2})[.,]\\s*(\\d{1,2})[.,]\\s*(\\d{4}|\\d{2})(?!\\d)");
    private static final Pattern MIT_MONAT = Pattern.compile(
            "(?<!\\d)(\\d{1,2})\\.\\s*(?:(?:-|–|bis|und|/)\\s*\\d{1,2}\\.\\s*)?(" + String.join("|", MONATE) + ")\\s+(\\d{4})",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern UHR = Pattern.compile("(?<!\\d)(\\d{1,2})[:.](\\d{2})\\s*(?:Uhr|$)", Pattern.CASE_INSENSITIVE);

    private Altdatum() {
    }

    /**
     * Der Tag in einem Text. Bei einem Zeitraum in Ziffern („08.-10.12.2023“) der letzte Tag, bei ausgeschriebenem Monat
     * („06. - 08. März 2026“) der erste, denn so beginnt ein Turnier.
     */
    public static Optional<LocalDate> tag(String text) {
        if (text == null) return Optional.empty();
        String t = text.trim();
        Matcher iso = ISO.matcher(t);
        if (iso.matches()) return datum(iso.group(3), iso.group(2), iso.group(1));
        Matcher monat = MIT_MONAT.matcher(t);
        if (monat.find()) {
            int m = MONATE.indexOf(monat.group(2).toLowerCase(java.util.Locale.GERMAN)) + 1;
            return datum(monat.group(1), String.valueOf(m), monat.group(3));
        }
        Matcher voll = VOLL.matcher(t);
        Optional<LocalDate> letzter = Optional.empty();
        while (voll.find()) letzter = datum(voll.group(1), voll.group(2), voll.group(3));
        return letzter;
    }

    /** Uhrzeit wie „10:00 Uhr“. */
    public static Optional<LocalTime> uhrzeit(String text) {
        if (text == null) return Optional.empty();
        Matcher m = UHR.matcher(text.trim());
        if (!m.find()) return Optional.empty();
        try {
            return Optional.of(LocalTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    /** true, wenn der Text genau ein Tag ist und kein Zeitraum. */
    static boolean genau(String text) {
        return text != null && (ISO.matcher(text.trim()).matches() || text.trim().matches("\\d{1,2}\\.\\d{1,2}\\.\\d{4}"));
    }

    private static Optional<LocalDate> datum(String tag, String monat, String jahr) {
        int j = Integer.parseInt(jahr);
        // Zweistellig nur bei Rekorden. Bogenrekorde vor 1970 gibt es dort nicht.
        if (jahr.length() == 2) j += j >= 70 ? 1900 : 2000;
        try {
            return Optional.of(LocalDate.of(j, Integer.parseInt(monat), Integer.parseInt(tag)));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }
}
