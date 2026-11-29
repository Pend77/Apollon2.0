package de.apollon.domain.wertung;

import de.apollon.domain.model.Wertungsschema;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Berechnet die Rangliste einer Klasse nach SpO Teil 6.
 *
 * Reihenfolge: Ringe, Stechen um den letzten Finalplatz, Zähler in der Reihenfolge des {@link Wertungsschema}.
 * Danach sind Schützen gleichwertig und teilen den Platz. Nur für die Setzposition in der Finaltabelle
 * entscheidet zusätzlich das Los.
 */
public final class Rangliste {

    private Rangliste() {
    }

    /** Vergleich ohne Los. Ergebnis 0 bedeutet gleichwertig. */
    public static Comparator<Wertungseintrag> ohneLos(Wertungsschema schema) {
        return (a, b) -> {
            if (a.hatErgebnis() != b.hatErgebnis()) return a.hatErgebnis() ? -1 : 1;
            if (!a.hatErgebnis()) return 0;
            int c = Integer.compare(b.ergebnis().ringe(), a.ergebnis().ringe());
            if (c != 0) return c;
            c = Integer.compare(b.stechen(), a.stechen());
            if (c != 0) return c;
            return schema.vergleiche(b.ergebnis(), a.ergebnis());
        };
    }

    public static Comparator<Wertungseintrag> mitLos(Wertungsschema schema) {
        return ohneLos(schema).thenComparing((a, b) -> Integer.compare(b.los(), a.los()));
    }

    public static List<Platzierung> berechne(Wertungsschema schema, List<Wertungseintrag> eintraege) {
        Comparator<Wertungseintrag> ohne = ohneLos(schema);
        List<Wertungseintrag> sortiert = new ArrayList<>(eintraege);
        sortiert.sort(mitLos(schema));
        Integer[] plaetze = new Integer[sortiert.size()];
        for (int i = 0; i < sortiert.size(); i++) {
            if (!sortiert.get(i).hatErgebnis()) continue;
            boolean gleichWieVorher = i > 0 && ohne.compare(sortiert.get(i - 1), sortiert.get(i)) == 0;
            plaetze[i] = gleichWieVorher ? plaetze[i - 1] : i + 1;
        }
        List<Platzierung> out = new ArrayList<>();
        for (int i = 0; i < sortiert.size(); i++) {
            Wertungseintrag e = sortiert.get(i);
            Integer p = plaetze[i];
            boolean gleich = p != null && ((i > 0 && p.equals(plaetze[i - 1]))
                    || (i + 1 < plaetze.length && p.equals(plaetze[i + 1])));
            String kz = e.stechen() > 0 ? "S" : (gleich && e.los() > 0) ? "L" : "";
            out.add(new Platzierung(e, p, p == null ? null : i + 1, gleich, kz));
        }
        return out;
    }
}
