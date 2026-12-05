package de.apollon.domain.monitor;

import java.time.LocalTime;
import java.util.List;
import java.util.TreeSet;

/**
 * Texte der Laufleiste am unteren Rand des Monitors (07 C4). Keine Regel der SpO, sondern eine Anzeige.
 */
public final class Laufleiste {

    private Laufleiste() {
    }

    /**
     * „Recurve Herren: Achtelfinale auf Scheibe 1 bis 8“ für eine laufende Runde, „Recurve Herren: Halbfinale ab 15:10“
     * für die nächste Runde, wenn die vorige fertig ist.
     *
     * Ist die Zeit unbekannt (ältere Matches), heißt es „Halbfinale als Nächstes“.
     *
     * @param ab     ab wann die nächste Runde geschossen werden kann, null = unbekannt
     * @param laeuft true für eine laufende Runde
     */
    public static String finale(String name, String runde, List<Integer> scheiben, LocalTime ab, boolean laeuft) {
        if (!laeuft) return ab == null ? name + ": " + runde + " als Nächstes" : name + ": " + runde + " ab " + String.format("%02d:%02d", ab.getHour(), ab.getMinute());
        String s = scheiben(scheiben);
        return name + ": " + runde + (s.isEmpty() ? " läuft" : " auf " + s);
    }

    /** „Als Nächstes: 2. Startgruppe, Beginn 14:00 Uhr“ (07 C4.3). */
    public static String naechsteStartgruppe(String titel, java.time.LocalDateTime beginn) {
        return "Als Nächstes: " + titel + (beginn == null ? "" : ", Beginn " + String.format("%02d:%02d Uhr", beginn.getHour(), beginn.getMinute()));
    }

    /** „Scheibe 3“, „Scheibe 1 bis 16“, „Scheiben 1, 3 und 5“. Leer ohne Scheibe. */
    public static String scheiben(List<Integer> scheiben) {
        TreeSet<Integer> s = new TreeSet<>();
        scheiben.stream().filter(java.util.Objects::nonNull).forEach(s::add);
        if (s.isEmpty()) return "";
        if (s.size() == 1) return "Scheibe " + s.first();
        if (s.last() - s.first() == s.size() - 1) return "Scheibe " + s.first() + " bis " + s.last();
        List<String> t = s.stream().map(String::valueOf).toList();
        return "Scheiben " + String.join(", ", t.subList(0, t.size() - 1)) + " und " + t.getLast();
    }
}
