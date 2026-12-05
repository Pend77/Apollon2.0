package de.apollon.domain.meldung;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Limitzahl der höheren Meisterschaft aus ihren Plätzen (04_Offene_Fragen Nr. 42).
 * <p>
 * Beispiel des Anwenders: 50 Scheiben, die Junioren haben etwa 10 Prozent der Meldungen, also 5 Scheiben. Bei 4
 * Schützen je Scheibe starten höchstens 20 Junioren. Die Limitzahl sind die Ringe des 20. Gemeldeten. Haben mehrere
 * genau diese Ringzahl, entscheidet der Verantwortliche: eine Scheibe mehr oder die Ringzahl eins höher. Der Rechner
 * zeigt beides. Wer verzichtet hat, wird vorher herausgenommen.
 */
public final class Limitrechner {

    /**
     * Vorschlag für eine Klasse.
     *
     * @param plaetze      Scheiben mal Schützen je Scheibe
     * @param ringe        Limitzahl, null wenn alle Meldungen einen Platz bekommen
     * @param zugelassen   so viele starten mit {@code ringe}
     * @param grenzfall    true, wenn mit {@code ringe} mehr starten als Plätze da sind
     * @param ringeHoeher  bei Grenzfall die Limitzahl eins höher, sonst null
     * @param zugelassenHoeher so viele starten mit {@code ringeHoeher}
     */
    public record Vorschlag(int plaetze, Integer ringe, int zugelassen, boolean grenzfall, Integer ringeHoeher,
                            int zugelassenHoeher) {
    }

    private Limitrechner() {
    }

    /**
     * Verteilt die Scheiben nach dem Anteil der Meldungen (größte Reste, die Summe stimmt immer). Jede Klasse mit
     * Meldungen bekommt mindestens eine Scheibe, solange genug Scheiben da sind (Annahme).
     *
     * @param meldungen Meldungen je Klasse ohne Verzichte, Reihenfolge bleibt erhalten
     */
    public static <K> Map<K, Integer> scheibenVorschlag(Map<K, Integer> meldungen, int scheibenGesamt) {
        if (scheibenGesamt < 0) throw new IllegalArgumentException("Die Zahl der Scheiben darf nicht negativ sein.");
        Map<K, Integer> ergebnis = new LinkedHashMap<>();
        meldungen.keySet().forEach(k -> ergebnis.put(k, 0));
        List<K> mitMeldungen = meldungen.entrySet().stream().filter(e -> e.getValue() > 0).map(Map.Entry::getKey).toList();
        int summe = mitMeldungen.stream().mapToInt(meldungen::get).sum();
        if (summe == 0 || scheibenGesamt == 0) return ergebnis;

        int frei = scheibenGesamt;
        if (scheibenGesamt >= mitMeldungen.size()) {
            for (K k : mitMeldungen) ergebnis.put(k, 1);
            frei -= mitMeldungen.size();
        }
        // Der Rest nach Anteil, gemessen an dem, was über die erste Scheibe hinaus fehlt
        Map<K, Double> soll = new LinkedHashMap<>();
        for (K k : mitMeldungen) {
            double anteil = (double) meldungen.get(k) / summe * scheibenGesamt - ergebnis.get(k);
            soll.put(k, Math.max(0, anteil));
        }
        double sollSumme = soll.values().stream().mapToDouble(Double::doubleValue).sum();
        if (sollSumme <= 0) return ergebnis;
        Map<K, Double> rest = new LinkedHashMap<>();
        int vergeben = 0;
        for (K k : mitMeldungen) {
            double genau = soll.get(k) / sollSumme * frei;
            int ganz = (int) Math.floor(genau + 1e-9);
            ergebnis.merge(k, ganz, Integer::sum);
            rest.put(k, Math.max(0, genau - ganz));
            vergeben += ganz;
        }
        List<K> nachRest = new ArrayList<>(mitMeldungen);
        nachRest.sort(Comparator.comparingDouble((K k) -> rest.get(k)).reversed());
        for (int i = 0; i < frei - vergeben; i++) ergebnis.merge(nachRest.get(i % nachRest.size()), 1, Integer::sum);
        return ergebnis;
    }

    /**
     * @param vorleistungen Ringe der Gemeldeten einer Klasse aus der unteren Meisterschaft, ohne Verzichte und ohne
     *                      Meldungen ohne Vorleistung
     * @param plaetze       Plätze der Klasse
     */
    public static Vorschlag limit(List<Integer> vorleistungen, int plaetze) {
        if (plaetze < 0) throw new IllegalArgumentException("Die Zahl der Plätze darf nicht negativ sein.");
        List<Integer> sortiert = new ArrayList<>(vorleistungen);
        sortiert.sort(Comparator.reverseOrder());
        if (sortiert.size() <= plaetze) return new Vorschlag(plaetze, null, sortiert.size(), false, null, 0);
        if (plaetze == 0) {
            int hoechste = sortiert.get(0) + 1;
            return new Vorschlag(0, hoechste, 0, false, null, 0);
        }
        int ringe = sortiert.get(plaetze - 1);
        int mit = mindestens(sortiert, ringe);
        if (mit == plaetze) return new Vorschlag(plaetze, ringe, mit, false, null, 0);
        return new Vorschlag(plaetze, ringe, mit, true, ringe + 1, mindestens(sortiert, ringe + 1));
    }

    /** Wie viele mit dieser Limitzahl starten. */
    public static int mindestens(List<Integer> vorleistungen, int ringe) {
        return (int) vorleistungen.stream().filter(v -> v >= ringe).count();
    }
}
