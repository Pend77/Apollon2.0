package de.apollon.domain.planung;

import de.apollon.domain.planung.Scheibenbelegung.Auflagenbild;
import de.apollon.domain.planung.Scheibenbelegung.Haelfte;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Auflagenplan für die Helfer (07 K3): wie viele Auflagen jeder Art gebraucht werden und wo zwischen zwei
 * Startgruppen umgebaut wird. Die Auflagen je Scheibe kommen aus {@link Scheibenbelegung#bilder}.
 */
public final class Auflagenplan {

    /** Eine Scheibe einer Startgruppe mit ihren Auflagen. */
    public record Scheibe(int nummer, List<Auflagenbild> bilder) {
    }

    public record Startgruppe(int nummer, List<Scheibe> scheiben) {
    }

    /**
     * Bedarf einer Auflagenart: Zahl je Startgruppe (in der Reihenfolge der Startgruppen) und der Höchstwert, den man
     * bereitlegen muss, wenn zwischen den Startgruppen nicht neu gekauft wird.
     */
    public record Bedarf(Auflage auflage, List<Integer> jeStartgruppe, int hoechstens) {
    }

    /** Umbau einer Scheibe nach einer Startgruppe, z. B. „rechts 2 × Spot gegen 2 × 40er tauschen“. */
    public record Umbau(int nachStartgruppe, int scheibe, String was) {
        public String text() {
            return "Scheibe " + scheibe + ": nach der " + nachStartgruppe + ". Startgruppe " + was;
        }
    }

    private Auflagenplan() {
    }

    public static List<Bedarf> bedarf(List<Startgruppe> gruppen) {
        Map<Auflage, int[]> zahl = new TreeMap<>();
        for (int g = 0; g < gruppen.size(); g++) {
            for (Scheibe s : gruppen.get(g).scheiben()) {
                for (Auflagenbild b : s.bilder()) zahl.computeIfAbsent(b.auflage(), k -> new int[gruppen.size()])[g] += b.anzahl();
            }
        }
        List<Bedarf> out = new ArrayList<>();
        zahl.forEach((a, z) -> {
            List<Integer> je = new ArrayList<>();
            int max = 0;
            for (int n : z) {
                je.add(n);
                max = Math.max(max, n);
            }
            out.add(new Bedarf(a, je, max));
        });
        return out;
    }

    /** Was sich auf jeder Scheibe zwischen zwei aufeinander folgenden Startgruppen ändert. */
    public static List<Umbau> umbau(List<Startgruppe> gruppen) {
        List<Umbau> out = new ArrayList<>();
        for (int g = 0; g + 1 < gruppen.size(); g++) {
            Map<Integer, List<Auflagenbild>> vorher = jeScheibe(gruppen.get(g));
            Map<Integer, List<Auflagenbild>> nachher = jeScheibe(gruppen.get(g + 1));
            TreeSet<Integer> nummern = new TreeSet<>(vorher.keySet());
            nummern.addAll(nachher.keySet());
            for (int nr : nummern) {
                String was = vergleiche(vorher.getOrDefault(nr, List.of()), nachher.getOrDefault(nr, List.of()));
                if (was != null) out.add(new Umbau(gruppen.get(g).nummer(), nr, was));
            }
        }
        return out;
    }

    private static Map<Integer, List<Auflagenbild>> jeScheibe(Startgruppe g) {
        Map<Integer, List<Auflagenbild>> m = new LinkedHashMap<>();
        for (Scheibe s : g.scheiben()) m.put(s.nummer(), s.bilder());
        return m;
    }

    /** null = nichts zu tun. */
    private static String vergleiche(List<Auflagenbild> vorher, List<Auflagenbild> nachher) {
        boolean ganz = ganz(vorher) || ganz(nachher);
        if (ganz) {
            String v = beschreibe(vorher);
            String n = beschreibe(nachher);
            if (Objects.equals(v, n)) return null;
            return aendern(v, n);
        }
        List<String> teile = new ArrayList<>();
        for (Haelfte h : Haelfte.values()) {
            String v = beschreibe(haelfte(vorher, h));
            String n = beschreibe(haelfte(nachher, h));
            if (Objects.equals(v, n)) continue;
            teile.add((h == Haelfte.LINKS ? "links " : "rechts ") + aendern(v, n));
        }
        return teile.isEmpty() ? null : String.join(", ", teile);
    }

    private static String aendern(String vorher, String nachher) {
        if (vorher == null) return nachher + " aufziehen";
        if (nachher == null) return vorher + " abnehmen";
        return vorher + " gegen " + nachher + " tauschen";
    }

    private static boolean ganz(List<Auflagenbild> bilder) {
        return bilder.stream().anyMatch(b -> b.haelfte() == null);
    }

    private static List<Auflagenbild> haelfte(List<Auflagenbild> bilder, Haelfte h) {
        return bilder.stream().filter(b -> b.haelfte() == h).toList();
    }

    /** „2 × 40er“, mehrere Arten mit „und“, null wenn leer. */
    private static String beschreibe(List<Auflagenbild> bilder) {
        if (bilder.isEmpty()) return null;
        Map<Auflage, Integer> zahl = new LinkedHashMap<>();
        for (Auflagenbild b : bilder) zahl.merge(b.auflage(), b.anzahl(), Integer::sum);
        List<String> t = new ArrayList<>();
        zahl.forEach((a, n) -> t.add(n + " × " + a.kurz()));
        return String.join(" und ", t);
    }
}
