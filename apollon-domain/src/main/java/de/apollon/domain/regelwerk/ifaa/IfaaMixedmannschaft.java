package de.apollon.domain.regelwerk.ifaa;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mixed Mannschaft der DFBV (Sportordnung 7.1.3, Daten in docs/08_Regelwerke.md Abschnitt 3): 5 Schützen eines
 * Vereins, mindestens 3 Stilarten und beide Visierstile. Jedes Einzelergebnis wird mit dem Multiplikator seiner
 * Wettbewerbsklasse gewichtet: Mittelwert der ersten 5 Plätze der besten Klasse geteilt durch den Mittelwert der ersten
 * 5 Plätze der eigenen Klasse, auf 2 Nachkommastellen.
 * <p>
 * Annahmen: kaufmännisch gerundet. Hat eine Klasse weniger als 5 Schützen, zählt der Mittelwert der vorhandenen.
 * "Beste Klasse" ist die mit dem höchsten Mittelwert. Profis zählen zu den Erwachsenen.
 */
public final class IfaaMixedmannschaft {

    public static final int GROESSE = 5;
    public static final int MINDESTENS_STILE = 3;

    private static final Set<String> JUGEND = Set.of(IfaaRegelwerk.SCHUELER, IfaaRegelwerk.JUNIOREN);

    /** Ein Mitglied: Stilart, Altersklasse und Wettbewerbsklasse (für den Multiplikator). */
    public record Mitglied(String stil, String altersgruppe, String klasse) {
    }

    private IfaaMixedmannschaft() {
    }

    /** Mittelwert der ersten 5 Ergebnisse einer Klasse. */
    static BigDecimal mittelwert(List<Integer> ergebnisse) {
        List<Integer> beste = ergebnisse.stream().sorted(Comparator.reverseOrder()).limit(GROESSE).toList();
        if (beste.isEmpty()) return BigDecimal.ZERO;
        int summe = beste.stream().mapToInt(Integer::intValue).sum();
        return BigDecimal.valueOf(summe).divide(BigDecimal.valueOf(beste.size()), 10, RoundingMode.HALF_UP);
    }

    /**
     * Multiplikator je Wettbewerbsklasse.
     *
     * @param ergebnisse je Klasse die Ergebnisse aller Schützen
     */
    public static Map<String, BigDecimal> multiplikatoren(Map<String, List<Integer>> ergebnisse) {
        Map<String, BigDecimal> mittel = new HashMap<>();
        ergebnisse.forEach((k, e) -> mittel.put(k, mittelwert(e)));
        BigDecimal bester = mittel.values().stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        Map<String, BigDecimal> out = new HashMap<>();
        mittel.forEach((k, m) -> out.put(k, m.signum() == 0 ? BigDecimal.ONE.setScale(2)
                : bester.divide(m, 2, RoundingMode.HALF_UP)));
        return out;
    }

    /** Gewichtetes Ergebnis eines Schützen, auf 2 Nachkommastellen. */
    public static BigDecimal gewichtet(int ergebnis, BigDecimal multiplikator) {
        return multiplikator.multiply(BigDecimal.valueOf(ergebnis)).setScale(2, RoundingMode.HALF_UP);
    }

    /** Prüft die Zusammensetzung. Leer, wenn alles passt. */
    public static List<String> pruefe(List<Mitglied> mitglieder) {
        List<String> fehler = new ArrayList<>();
        if (mitglieder.size() != GROESSE) {
            fehler.add("Die Mixed Mannschaft braucht " + GROESSE + " Schützen, gemeldet sind " + mitglieder.size() + ".");
        }
        if (mitglieder.stream().map(Mitglied::stil).distinct().count() < MINDESTENS_STILE) {
            fehler.add("Die Mixed Mannschaft braucht mindestens " + MINDESTENS_STILE + " Stilarten.");
        }
        var bogen = IfaaRegelwerk.INSTANZ;
        long visier = mitglieder.stream().map(m -> bogen.bogenklasse(m.stil()).visier()).distinct().count();
        if (!mitglieder.isEmpty() && visier < 2) {
            fehler.add("Die Mixed Mannschaft braucht Schützen mit und ohne Visier.");
        }
        long stufen = mitglieder.stream().map(m -> JUGEND.contains(m.altersgruppe())).distinct().count();
        if (stufen > 1) {
            fehler.add("Schüler und Junioren bilden eigene Mixed Mannschaften, ältere Schützen ebenso.");
        }
        return fehler;
    }
}
