package de.apollon.domain.meldung;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plätze je Klasse aus Scheiben und Startgruppen (11 L1, 04 Nr. 61 bis 64). Anforderung des Anwenders, keine Regel
 * einer Sportordnung.
 * <p>
 * Plätze sind etwas anderes als das Limit in Ringen für dieses Turnier ({@code klasse.zulassung_ringe}) und das Limit
 * der nächsten Meisterschaft ({@code klasse.quali_ringe}). Bei der Anlage gibt es noch keine Vorleistungen, also nur
 * Plätze (04 Nr. 42).
 * <ul>
 *     <li>Plätze gesamt = Summe über alle Startgruppen aus Scheiben mal Schützen je Scheibe. Die Scheibenzahl gilt für
 *     das ganze Turnier (04 Nr. 61), die Rechnung kann aber je Startgruppe verschiedene Zahlen.</li>
 *     <li>Verteilt wird nach Gewicht, z. B. den Meldungen des Vorjahres (04 Nr. 62), mit größten Resten wie
 *     {@link Limitrechner#scheibenVorschlag}. Die Summe stimmt immer.</li>
 *     <li>Eine Klasse mit fester Startgruppe bekommt nur Plätze aus dieser Startgruppe. Freie Klassen teilen sich den
 *     Rest.</li>
 *     <li>Verteilt werden Plätze, keine ganzen Scheiben, sonst reicht es bei 15 Scheiben und 40 Klassen nicht.</li>
 *     <li>Eine volle Klasse ist nur eine Warnung (04 Nr. 64).</li>
 * </ul>
 */
public final class Platzverteilung {

    /** Vorschlag für Schützen je Scheibe in Wizard 1. */
    public static final int SCHUETZEN_JE_SCHEIBE = 4;

    /** Vorschlag für die Mindestzahl an Schützen, damit eine Klasse angeboten wird (04 Nr. 63). */
    public static final int MINDESTZAHL = 3;

    /**
     * Eine Klasse für die Verteilung.
     *
     * @param gewicht     Anteil, z. B. Meldungen des Vorjahres, 0 = bekommt nichts
     * @param startgruppe feste Startgruppe (ab 1) oder null für frei
     */
    public record Klasse<K>(K kennung, int gewicht, Integer startgruppe) {
        public Klasse {
            if (gewicht < 0) throw new IllegalArgumentException("Das Gewicht darf nicht negativ sein.");
        }
    }

    /**
     * Stand der Verteilung.
     *
     * @param gesamt     Plätze im Turnier
     * @param verteilt   Summe der Plätze aller Klassen
     * @param zuViel     true, wenn mehr verteilt ist als da ist (nur Warnung)
     */
    public record Stand(int gesamt, int verteilt, boolean zuViel) {
    }

    private Platzverteilung() {
    }

    /** Plätze je Startgruppe, eine Zahl für das ganze Turnier (04 Nr. 61). */
    public static List<Integer> plaetzeJeStartgruppe(int scheiben, int startgruppen, int schuetzenJeScheibe) {
        pruefe(scheiben, schuetzenJeScheibe);
        if (startgruppen < 1) throw new IllegalArgumentException("Das Turnier braucht mindestens eine Startgruppe.");
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < startgruppen; i++) l.add(scheiben * schuetzenJeScheibe);
        return l;
    }

    /** Plätze je Startgruppe bei verschiedenen Scheibenzahlen je Startgruppe. */
    public static List<Integer> plaetzeJeStartgruppe(List<Integer> scheibenJeStartgruppe, int schuetzenJeScheibe) {
        List<Integer> l = new ArrayList<>();
        for (int s : scheibenJeStartgruppe) {
            pruefe(s, schuetzenJeScheibe);
            l.add(s * schuetzenJeScheibe);
        }
        return l;
    }

    public static int summe(List<Integer> plaetzeJeStartgruppe) {
        return plaetzeJeStartgruppe.stream().mapToInt(Integer::intValue).sum();
    }

    /**
     * Verteilt die Plätze auf die Klassen. Klassen mit fester Startgruppe bekommen ihren Anteil am Ganzen, aber
     * höchstens die Plätze ihrer Startgruppe. Was übrig ist, teilen sich die freien Klassen nach Gewicht. Die
     * Reihenfolge der Klassen bleibt erhalten.
     */
    public static <K> Map<K, Integer> vorschlag(List<Klasse<K>> klassen, List<Integer> plaetzeJeStartgruppe) {
        int gesamt = summe(plaetzeJeStartgruppe);
        int gewichtSumme = klassen.stream().mapToInt(Klasse::gewicht).sum();
        Map<K, Integer> ergebnis = new LinkedHashMap<>();
        klassen.forEach(k -> ergebnis.put(k.kennung(), 0));
        if (gewichtSumme == 0 || gesamt == 0) return ergebnis;

        int fest = 0;
        for (int n = 1; n <= plaetzeJeStartgruppe.size(); n++) {
            final int gruppe = n;
            Map<K, Integer> gewichte = new LinkedHashMap<>();
            klassen.stream().filter(k -> Integer.valueOf(gruppe).equals(k.startgruppe()))
                    .forEach(k -> gewichte.put(k.kennung(), k.gewicht()));
            if (gewichte.isEmpty()) continue;
            int anteil = gewichte.values().stream().mapToInt(Integer::intValue).sum();
            int soll = (int) Math.round((double) anteil / gewichtSumme * gesamt);
            int plaetze = Math.min(soll, plaetzeJeStartgruppe.get(n - 1));
            Limitrechner.scheibenVorschlag(gewichte, plaetze).forEach(ergebnis::put);
            fest += plaetze;
        }
        Map<K, Integer> frei = new LinkedHashMap<>();
        klassen.stream().filter(k -> k.startgruppe() == null || k.startgruppe() < 1 || k.startgruppe() > plaetzeJeStartgruppe.size())
                .forEach(k -> frei.put(k.kennung(), k.gewicht()));
        if (!frei.isEmpty()) Limitrechner.scheibenVorschlag(frei, Math.max(0, gesamt - fest)).forEach(ergebnis::put);
        return ergebnis;
    }

    /** Wie viel verteilt ist. Mehr als vorhanden ist erlaubt, aber eine Warnung. */
    public static Stand stand(int gesamt, Map<?, Integer> plaetze) {
        int verteilt = plaetze.values().stream().filter(p -> p != null).mapToInt(Integer::intValue).sum();
        return new Stand(gesamt, verteilt, verteilt > gesamt);
    }

    /** Ist die Klasse voll? Nur eine Warnung, gemeldet werden darf trotzdem (04 Nr. 64). */
    public static boolean voll(Integer plaetze, int gemeldet) {
        return plaetze != null && gemeldet >= plaetze;
    }

    /** Hat die Klasse zu wenige Meldungen, um angeboten zu werden (04 Nr. 63)? Ohne Mindestzahl nie. */
    public static boolean zuWenige(Integer mindestzahl, int gemeldet) {
        return mindestzahl != null && gemeldet > 0 && gemeldet < mindestzahl;
    }

    private static void pruefe(int scheiben, int schuetzenJeScheibe) {
        if (scheiben < 0) throw new IllegalArgumentException("Die Zahl der Scheiben darf nicht negativ sein.");
        if (schuetzenJeScheibe < 1) throw new IllegalArgumentException("Auf eine Scheibe muss mindestens ein Schütze schießen.");
    }
}
