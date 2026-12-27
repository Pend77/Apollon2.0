package de.apollon.domain.liga;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tabelle einer Liga (DSB 2.3, RSB-A 2.3): Matchpunkte, dann Satzpunktdifferenz, dann der direkte Vergleich der gleichen
 * Mannschaften, zuletzt das Stechen am letzten Wettkampftag. Welche Wettkampftage im direkten Vergleich zählen, sagt die
 * {@link Ausschreibung}.
 */
public final class Ligatabelle {

    /**
     * @param setzplatz  Setzplatz vom Saisonbeginn, ordnet nur Mannschaften mit gleichem Platz in der Anzeige
     * @param abzug      abgezogene Satzpunkte (DSB 10.6)
     * @param stechen    Rang im Stechen, 1 ist der Sieger, null ohne Stechen
     * @param gestrichen ausgetreten oder ausgeschlossen, alle Ergebnisse mit ihr zählen nicht (RSB 3.9, 5.2.1 c)
     */
    public record Mannschaft(long id, int setzplatz, int abzug, Integer stechen, boolean gestrichen) {
    }

    /** Eine beendete Begegnung. */
    public record Begegnung(int tag, long a, long b, Ligamatch.Stand stand) {
    }

    /**
     * @param platz   gleiche Mannschaften teilen sich den Platz, Gestrichene stehen mit null am Ende
     * @param gleich  true, wenn nur noch ein Stechen den Platz entscheiden kann
     */
    public record Zeile(Integer platz, long id, int matches, int matchpunkte, int gegenMatchpunkte, int satzpunkte,
                        int gegenSatzpunkte, int differenz, boolean gleich, boolean gestrichen) {
    }

    private static final class Summe {
        int matches;
        int mp;
        int gegenMp;
        int sp;
        int gegenSp;

        void dazu(int m, int gm, int s, int gs) {
            matches++;
            mp += m;
            gegenMp += gm;
            sp += s;
            gegenSp += gs;
        }

        int differenz() { return sp - gegenSp; }
    }

    private Ligatabelle() {
    }

    /** @param wettkampftage so viele hat die Saison, am letzten zählen im direkten Vergleich immer alle */
    public static List<Zeile> berechne(List<Mannschaft> mannschaften, List<Begegnung> begegnungen, Ausschreibung ausschreibung, int wettkampftage) {
        List<Mannschaft> aktiv = mannschaften.stream().filter(m -> !m.gestrichen()).toList();
        // Aktuell ist der letzte Tag, an dem schon ein Match zu Ende ist. Ein neuer Spielplan allein ändert die Tabelle nicht.
        int aktuell = begegnungen.stream().filter(b -> b.stand().fertig()).mapToInt(Begegnung::tag).max().orElse(0);
        List<Begegnung> fuerVergleich = ausschreibung.vergleichNurAktuellerTag(aktuell, wettkampftage)
                ? begegnungen.stream().filter(b -> b.tag() == aktuell).toList() : begegnungen;
        Map<Long, Summe> gesamt = summen(aktiv, begegnungen);
        aktiv.forEach(m -> gesamt.get(m.id()).sp -= m.abzug());
        Comparator<Mannschaft> punkte = Comparator.comparingInt((Mannschaft m) -> -gesamt.get(m.id()).mp)
                .thenComparingInt(m -> -gesamt.get(m.id()).differenz());

        List<Zeile> out = new ArrayList<>();
        List<Mannschaft> sortiert = aktiv.stream().sorted(punkte.thenComparingInt(Mannschaft::setzplatz)).toList();
        for (int i = 0; i < sortiert.size(); ) {
            int bis = i;
            while (bis < sortiert.size() && punkte.compare(sortiert.get(i), sortiert.get(bis)) == 0) bis++;
            List<Mannschaft> gleiche = sortiert.subList(i, bis);
            // Direkter Vergleich: kleine Tabelle nur aus den Begegnungen der gleichen Mannschaften (DSB 2.3 c, RSB-A 2.3 c)
            Map<Long, Summe> direkt = summen(gleiche, fuerVergleich);
            Comparator<Mannschaft> vergleich = Comparator.comparingInt((Mannschaft m) -> -direkt.get(m.id()).mp)
                    .thenComparingInt(m -> -direkt.get(m.id()).differenz())
                    .thenComparing(Mannschaft::stechen, Comparator.nullsLast(Comparator.naturalOrder()));
            List<Mannschaft> geordnet = gleiche.stream().sorted(vergleich.thenComparingInt(Mannschaft::setzplatz)).toList();
            for (int k = 0; k < geordnet.size(); k++) {
                Mannschaft m = geordnet.get(k);
                int erster = k;
                while (erster > 0 && vergleich.compare(geordnet.get(erster - 1), m) == 0) erster--;
                boolean gleich = geordnet.stream().anyMatch(o -> o != m && vergleich.compare(o, m) == 0);
                Summe s = gesamt.get(m.id());
                out.add(new Zeile(i + erster + 1, m.id(), s.matches, s.mp, s.gegenMp, s.sp, s.gegenSp, s.differenz(), gleich, false));
            }
            i = bis;
        }
        mannschaften.stream().filter(Mannschaft::gestrichen).sorted(Comparator.comparingInt(Mannschaft::setzplatz))
                .forEach(m -> out.add(new Zeile(null, m.id(), 0, 0, 0, 0, 0, 0, false, true)));
        return out;
    }

    private static Map<Long, Summe> summen(List<Mannschaft> dabei, List<Begegnung> begegnungen) {
        Map<Long, Summe> s = new HashMap<>();
        dabei.forEach(m -> s.put(m.id(), new Summe()));
        for (Begegnung b : begegnungen) {
            if (!b.stand().fertig() || !s.containsKey(b.a()) || !s.containsKey(b.b())) continue;
            Ligamatch.Stand x = b.stand();
            s.get(b.a()).dazu(x.matchpunkteA(), x.matchpunkteB(), x.satzpunkteA(), x.satzpunkteB());
            s.get(b.b()).dazu(x.matchpunkteB(), x.matchpunkteA(), x.satzpunkteB(), x.satzpunkteA());
        }
        return s;
    }

    /**
     * Mannschaften in der Reihenfolge ihrer Setzplätze (DSB 1.3, 1.4): am ersten Tag nach dem Setzplatz der Saison, danach
     * nach der aktuellen Tabelle. Gestrichene fehlen, der letzte Setzplatz bleibt dann frei und sein Gegner ist spielfrei.
     */
    public static List<Long> setzliste(List<Mannschaft> mannschaften, List<Begegnung> begegnungen, Ausschreibung ausschreibung, int wettkampftage) {
        return berechne(mannschaften, begegnungen, ausschreibung, wettkampftage).stream().filter(z -> !z.gestrichen()).map(Zeile::id).toList();
    }
}
