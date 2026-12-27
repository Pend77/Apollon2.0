package de.apollon.domain.wertung;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Ergebnisvergleich;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Ländervergleich einer Klasse (14 M16, 04 Nr. 79): Je Verband zählen die besten n Schützen, ihre Ergebnisse werden
 * addiert. Fundstelle: Handbuch des alten Apollon 13.1 („je Klasse und Land aufaddiert“), dort zählten immer alle. Eine
 * Sportordnung regelt den Vergleich nicht.
 * <p>
 * Bei gleicher Summe entscheiden die Zähler des Regelwerks, danach teilen sich die Verbände den Platz. Wer weniger als
 * n Schützen hat, steht ohne Platz am Ende.
 */
public final class Laendervergleich {

    /** @param verband Kürzel des Landesverbands oder der Nation */
    public record Start(String verband, Ergebnis ergebnis) {
    }

    /**
     * @param platz    null, wenn weniger als n Schützen da sind
     * @param schuetzen wie viele Ergebnisse der Verband in dieser Klasse hat
     * @param gewertet wie viele davon in der Summe stehen
     */
    public record Zeile(Integer platz, String verband, int schuetzen, int gewertet, Ergebnis summe) {
    }

    private Laendervergleich() {
    }

    /** Vorschlag für n: die kleinste Zahl an Schützen, die jeder Verband dieser Klasse hat. Leer ohne Schützen. */
    public static OptionalInt vorschlag(List<Start> starts) {
        return jeVerband(starts).values().stream().mapToInt(List::size).min();
    }

    /** @param n wie viele zählen, null = alle wie im alten Apollon */
    public static List<Zeile> berechne(Ergebnisvergleich schema, List<Start> starts, Integer n) {
        if (n != null && n < 1) throw new IllegalArgumentException("Mindestens ein Schütze je Klasse muss zählen.");
        List<Zeile> zeilen = new ArrayList<>();
        jeVerband(starts).forEach((verband, alle) -> {
            alle.sort(besteZuerst(schema));
            List<Ergebnis> gewertet = n == null ? alle : alle.subList(0, Math.min(n, alle.size()));
            Ergebnis summe = gewertet.stream().reduce(Ergebnis::plus).orElseThrow();
            zeilen.add(new Zeile(n == null || alle.size() >= n ? 1 : null, verband, alle.size(), gewertet.size(), summe));
        });
        Comparator<Ergebnis> beste = besteZuerst(schema);
        zeilen.sort(Comparator.comparing((Zeile z) -> z.platz() == null).thenComparing(Zeile::summe, beste).thenComparing(Zeile::verband));
        List<Zeile> out = new ArrayList<>();
        for (int i = 0; i < zeilen.size(); i++) {
            Zeile z = zeilen.get(i);
            Integer platz = z.platz() == null ? null
                    : i > 0 && beste.compare(zeilen.get(i - 1).summe(), z.summe()) == 0 ? out.get(i - 1).platz() : Integer.valueOf(i + 1);
            out.add(new Zeile(platz, z.verband(), z.schuetzen(), z.gewertet(), z.summe()));
        }
        return out;
    }

    private static Comparator<Ergebnis> besteZuerst(Ergebnisvergleich schema) {
        return Comparator.comparingInt(Ergebnis::ringe).reversed().thenComparing(schema.besteZuerst());
    }

    private static Map<String, List<Ergebnis>> jeVerband(List<Start> starts) {
        Map<String, List<Ergebnis>> m = new LinkedHashMap<>();
        for (Start s : starts) m.computeIfAbsent(s.verband(), v -> new ArrayList<>()).add(s.ergebnis());
        return m;
    }
}
