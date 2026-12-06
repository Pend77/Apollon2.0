package de.apollon.domain.planung;

import de.apollon.domain.regelwerk.Disziplin;
import de.apollon.domain.regelwerk.Runde;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.ToIntFunction;

/**
 * Wo die Schießleitung an der Scheibenreihe steht (09 K6). Die Entfernungen liegen sortiert auf der Scheibenreihe, die
 * größte auf der Seite der Schießleitung, damit sie das ganze Feld einsieht.
 * <p>
 * Fundstelle: SpO 6.5.2.5 „Empfohlene Anlage des Wettkampffeldes“. Die Skizze zeigt den Stand des Schießleiters (8) am
 * Ende der Schießlinie auf der Seite der Scheiben mit der größten Entfernung (90 m). Ein Text dazu steht dort nicht.
 * WA Book 2 7.2.5.8 verlangt nur eine erhöhte Plattform mit freier Sicht auf Schützen, Scheiben und Kampfrichter. Dass
 * die Entfernungen über alle Scheiben sortiert liegen und dass die Schießleitung links oder rechts stehen kann, ist eine
 * Anforderung des Anwenders (09 K6). In der Halle wählbar und vorgeschlagen (04 Nr. 60).
 */
public enum Schiessleitung {
    /** Bei Scheibe 1: Scheibe 1 hat die größte Entfernung, danach fallen die Entfernungen. */
    LINKS("links bei Scheibe 1"),
    /** Bei der letzten Scheibe: Scheibe 1 hat die kleinste Entfernung, die letzte die größte. */
    RECHTS("rechts bei der letzten Scheibe"),
    /** Nicht sortieren, nur in der Halle wählbar (04 Nr. 60). */
    KEINE("nicht sortieren");

    private final String bezeichnung;

    Schiessleitung(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() {
        return bezeichnung;
    }

    /** Sortiert wird nur bei {@link #LINKS} und {@link #RECHTS}. */
    public boolean sortiert() {
        return this != KEINE;
    }

    /** Fragt W1 danach? Nur bei Runden mit Scheibenreihe, nicht bei Feld, Wald und 3D (09 K6 Punkt 1, 04 Nr. 60). */
    public static boolean gefragt(Runde runde) {
        return runde.disziplin() == Disziplin.SCHEIBE_FREI || runde.disziplin() == Disziplin.SCHEIBE_HALLE;
    }

    /** Was W1 anbietet: im Freien links oder rechts, in der Halle auch „nicht sortieren“ (04 Nr. 60). */
    public static List<Schiessleitung> wahl(Runde runde) {
        if (!gefragt(runde)) return List.of();
        return runde.disziplin() == Disziplin.SCHEIBE_HALLE ? List.of(LINKS, RECHTS, KEINE) : List.of(LINKS, RECHTS);
    }

    /** Vorschlag in W1: links, auch in der Halle (04 Nr. 60). Null, wenn W1 nicht fragt. */
    public static Schiessleitung vorschlag(Runde runde) {
        return gefragt(runde) ? LINKS : null;
    }

    /** Prüft eine Angabe aus W1 oder einer Vorlage. Nicht gefragt heißt null, ungültig heißt der Vorschlag. */
    public static Schiessleitung fuer(Runde runde, Schiessleitung angabe) {
        if (!gefragt(runde)) return null;
        return angabe != null && wahl(runde).contains(angabe) ? angabe : vorschlag(runde);
    }

    /**
     * Stabile Sortierung nach Entfernung (09 K6 Punkt 2): bei {@link #LINKS} absteigend, bei {@link #RECHTS}
     * aufsteigend. Gleiche Entfernungen und Einträge ohne Entfernung (negativ) behalten ihre Reihenfolge, die ohne
     * Entfernung kommen ans Ende. Bei {@link #KEINE} bleibt alles, wie es ist.
     */
    public <T> List<T> sortiere(List<T> eintraege, ToIntFunction<T> entfernung) {
        if (!sortiert()) return eintraege;
        Comparator<T> c = Comparator.comparingInt(e -> {
            int m = entfernung.applyAsInt(e);
            if (m < 0) return Integer.MAX_VALUE;
            return this == LINKS ? -m : m;
        });
        List<T> out = new ArrayList<>(eintraege);
        out.sort(c);
        return out;
    }

    /**
     * Liegen die Entfernungen der belegten Scheiben einer Startgruppe sortiert? Sonst eine Warnung mit der ersten
     * Stelle, an der die Reihe bricht (09 K6 Punkt 3 und 4). Kein Fehler, W3 bietet „Scheibenplan neu sortieren“ an.
     *
     * @param entfernungen Scheibennummer und Entfernung, Scheiben ohne Entfernung fehlen
     * @param einheit      „m“ oder „yd“
     */
    public Optional<String> pruefe(Map<Integer, Integer> entfernungen, String einheit) {
        if (!sortiert()) return Optional.empty();
        Integer vorige = null;
        Integer voriger = null;
        for (var e : new TreeMap<>(entfernungen).entrySet()) {
            int m = e.getValue();
            if (voriger != null && (this == LINKS ? m > voriger : m < voriger)) {
                return Optional.of("Scheibe " + e.getKey() + " mit " + m + " " + einheit + " liegt neben "
                        + "Scheibe " + vorige + " mit " + voriger + " " + einheit
                        + ". Die größte Entfernung soll " + (this == LINKS ? "bei Scheibe 1" : "bei der letzten Scheibe")
                        + " liegen, dort steht die Schießleitung.");
            }
            vorige = e.getKey();
            voriger = m;
        }
        return Optional.empty();
    }

    /**
     * Neue Nummern für „Scheibenplan neu sortieren“ (09 K6 Punkt 3): Wer zusammen auf einer Scheibe schießt, bleibt
     * zusammen. Die Scheiben tauschen nur ihre Nummern, die vorhandenen Nummern werden in der sortierten Reihenfolge
     * neu vergeben. Gleiche Entfernungen behalten ihre Reihenfolge.
     *
     * @return alte Nummer auf neue Nummer, nur Scheiben, die sich ändern
     */
    public Map<Integer, Integer> neueNummern(Map<Integer, Integer> entfernungen) {
        List<Integer> nummern = new ArrayList<>(new TreeMap<>(entfernungen).keySet());
        List<Integer> sortiert = sortiere(nummern, entfernungen::get);
        Map<Integer, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < sortiert.size(); i++) {
            if (!sortiert.get(i).equals(nummern.get(i))) out.put(sortiert.get(i), nummern.get(i));
        }
        return out;
    }
}
