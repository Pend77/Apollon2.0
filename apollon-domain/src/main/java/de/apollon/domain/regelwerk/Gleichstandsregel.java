package de.apollon.domain.regelwerk;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Ergebnisvergleich;
import de.apollon.domain.model.Wertungsschema;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Wie ein Regelwerk bei gleicher Ringzahl entscheidet. Ersetzt die festen Zähler des {@link Wertungsschema}.
 * Die Zähler werden in der Reihenfolge der Liste verglichen. Jeder Zähler steht in einem Feld 1 bis 3 von
 * {@link Ergebnis}, damit gespeicherte Ergebnisse gleich bleiben (DSB im Freien: Feld 1 sind die 10er, Feld 2 die X,
 * verglichen wird zuerst Feld 2).
 *
 * @param zaehler            Zähler in der Reihenfolge, in der sie entscheiden
 * @param stechenVorZaehlern true, wenn ein Stechen gleich nach den Ringen entscheidet (DSB: Stechen um den letzten
 *                           Finalplatz, SpO 6.4.3.1.1). false, wenn es erst nach allen Zählern kommt (DFBV 7.1.4)
 * @param sonderverfahren    was nach den Zählern noch entscheidet, bevor die Schützen gleichwertig sind
 */
public record Gleichstandsregel(List<Zaehler> zaehler, boolean stechenVorZaehlern, Sonderverfahren sonderverfahren)
        implements Ergebnisvergleich {

    /** Was nach allen Zählern noch entscheidet. */
    public enum Sonderverfahren {
        /** Danach sind die Schützen gleichwertig, nur für die Setzliste entscheidet das Los. */
        KEINS,
        /** DFBV 7.2: K.O.-Runde mit einer Passe auf Spot, danach Stechen. W6 führt sie wie ein Stechen. */
        KO_RUNDE
    }

    /**
     * Ein Zähler für den Gleichstand.
     *
     * @param bezeichnung Name in Listen und Eingabe, z. B. "10er"
     * @param feld        Feld 1 bis 3 in {@link Ergebnis}
     */
    public record Zaehler(String bezeichnung, int feld, Kriterium kriterium) {
        public Zaehler {
            if (feld < 1 || feld > 3) throw new IllegalArgumentException("Zähler 1 bis 3");
        }
    }

    /** Was ein Zähler zählt. */
    public sealed interface Kriterium permits Anzahl, AnzahlTreffer, SummeAndererRunde {
    }

    /**
     * Anzahl der Pfeile mit einem dieser Werte, z. B. DSB Halle {"10"}, DBSV Feld {"5", "6"}.
     *
     * @param nurDistanz nur in dieser Distanz zählen (DBSV 3D: 15er der Waldrunde), 0 = alle
     */
    public record Anzahl(Set<String> werte, int nurDistanz) implements Kriterium {
        public Anzahl(Set<String> werte) {
            this(werte, 0);
        }

        public Anzahl {
            werte = Set.copyOf(werte.stream().map(w -> w.toUpperCase(Locale.ROOT)).toList());
        }
    }

    /** Anzahl der getroffenen Pfeile, also alle außer M (DFBV 7.1.4). */
    public record AnzahlTreffer() implements Kriterium {
    }

    /** Ringe einer anderen Distanz des Turniers, z. B. DBSV 3D: die Jagdrunde (WKO 10.7.4). */
    public record SummeAndererRunde(int distanz) implements Kriterium {
    }

    public Gleichstandsregel {
        zaehler = List.copyOf(zaehler);
        if (zaehler.stream().map(Zaehler::feld).distinct().count() != zaehler.size()) {
            throw new IllegalArgumentException("Jedes Feld nur einmal");
        }
    }

    public static Gleichstandsregel von(List<Zaehler> zaehler) {
        return new Gleichstandsregel(zaehler, true, Sonderverfahren.KEINS);
    }

    /** Dieselbe Reihenfolge wie das {@link Wertungsschema} der SpO. */
    public static Gleichstandsregel aus(Wertungsschema s) {
        Zaehler z1 = new Zaehler(s.zaehler1(), 1, new Anzahl(werte(s, true)));
        Zaehler z2 = new Zaehler(s.zaehler2(), 2, new Anzahl(werte(s, false)));
        return von(s.zaehler2Zuerst() ? List.of(z2, z1) : List.of(z1, z2));
    }

    /** Werte, die ein Zähler des Schemas zählt. Im Freien sind X auch 10er, und der zweite Zähler zählt nur X. */
    private static Set<String> werte(Wertungsschema s, boolean erster) {
        if (s.zaehler2TeilVon1()) return erster ? Set.of("X", String.valueOf(s.wert1())) : Set.of("X");
        return Set.of(String.valueOf(erster ? s.wert1() : s.wert2()));
    }

    /**
     * Zähler einer Distanz aus den einzelnen Pfeilen (07 Aufgabe B3). Zähler, die nur in einer anderen Distanz
     * zählen, bleiben 0. So ergibt die Summe über alle Distanzen den Wert für die Rangliste.
     *
     * @param distanz Nummer der Distanz ab 1
     * @param pfeile  Pfeilwerte wie gespeichert, z. B. "10", "X", "15X", "M"
     * @param ringe   Ringe dieser Distanz (für {@link SummeAndererRunde})
     * @return Zähler für die Felder 1 bis 3 (Index 0 bis 2)
     */
    public int[] zaehle(int distanz, List<String> pfeile, int ringe) {
        int[] z = new int[3];
        for (Zaehler x : zaehler) {
            z[x.feld() - 1] = switch (x.kriterium()) {
                case Anzahl a -> a.nurDistanz() != 0 && a.nurDistanz() != distanz ? 0
                        : (int) pfeile.stream().map(p -> p.trim().toUpperCase(Locale.ROOT)).filter(a.werte()::contains).count();
                case AnzahlTreffer t -> (int) pfeile.stream().filter(p -> !p.trim().equalsIgnoreCase("M")).count();
                case SummeAndererRunde s -> s.distanz() == distanz ? ringe : 0;
            };
        }
        return z;
    }

    /**
     * Füllt bei der Eingabe nur der Summen die Zähler, die das Programm selbst kennt ({@link SummeAndererRunde}).
     * Die übrigen Zähler bleiben wie eingegeben.
     */
    public Ergebnis ergaenze(int distanz, Ergebnis e) {
        int[] z = {e.zaehler1(), e.zaehler2(), e.zaehler3()};
        for (Zaehler x : zaehler) {
            if (x.kriterium() instanceof SummeAndererRunde s) z[x.feld() - 1] = s.distanz() == distanz ? e.ringe() : 0;
        }
        return new Ergebnis(e.ringe(), z[0], z[1], z[2]);
    }

    /** true, wenn der Zähler in diesem Feld vom Helfer eingegeben wird (nicht vom Programm gerechnet). */
    public boolean eingegeben(int feld) {
        return zaehler.stream().anyMatch(z -> z.feld() == feld && !(z.kriterium() instanceof SummeAndererRunde));
    }

    /** Bezeichnung des Zählers in Feld 1 bis 3 oder null, wenn das Feld nicht belegt ist. */
    public String bezeichnung(int feld) {
        return zaehler.stream().filter(z -> z.feld() == feld).map(Zaehler::bezeichnung).findFirst().orElse(null);
    }

    @Override
    public int vergleiche(Ergebnis a, Ergebnis b) {
        int c = Integer.compare(a.ringe(), b.ringe());
        if (c != 0) return c;
        return vergleicheZaehler(a, b);
    }

    /** Nur die Zähler, ohne Ringe. */
    public int vergleicheZaehler(Ergebnis a, Ergebnis b) {
        for (Zaehler z : zaehler) {
            int c = Integer.compare(a.zaehler(z.feld()), b.zaehler(z.feld()));
            if (c != 0) return c;
        }
        return 0;
    }
}
