package de.apollon.domain.liga;

import de.apollon.domain.wertung.Pfeilwertung;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Ein Match der Liga: bis zu fünf Sätze mit sechs Pfeilen, zwei Satzpunkte für den gewonnenen, je einer für den
 * geteilten Satz, Ende bei sechs Satzpunkten (DSB 2.5, 8.1.2). Anders als im Finale gibt es ein Unentschieden und kein
 * Stechen (DSB 2.2, 8.1.3).
 */
public final class Ligamatch {

    /** Wie ein Match gewertet wird. */
    public enum Wertung {
        /** Beide haben geschossen. */
        GESCHOSSEN,
        /** Mannschaft A verliert ohne zu schießen, die andere bekommt 2:0 und 6:0 (DSB 2.4). */
        A_VERLIERT,
        B_VERLIERT,
        /** Beide sind nicht oder nicht vollständig angetreten, keine bekommt etwas gutgeschrieben (DSB 2.4). */
        BEIDE_VERLIEREN
    }

    /** Warum eine Mannschaft kampflos verliert. Nur das Nichtantreten führt zum Ausschluss (RSB 5.2.1 c). */
    public enum Grund {
        NICHT_ANGETRETEN("nicht angetreten"),
        UNVOLLSTAENDIG("nicht vollständig"),
        NICHT_STARTBERECHTIGT("nicht startberechtigter Schütze"),
        REGELVERSTOSS("Entscheidung des Kampfrichters");

        private final String bezeichnung;

        Grund(String bezeichnung) {
            this.bezeichnung = bezeichnung;
        }

        public String bezeichnung() { return bezeichnung; }
    }

    /**
     * Ein Satz mit den Ringen der sechs Pfeile. Ein Abzug (DSB 10.1, 10.2) gehört zum Satz und zählt beim Satzgewinn.
     *
     * @param abzugA abgezogene Ringe, 0 oder ein Vielfaches von 10
     */
    public record Satz(int ringeA, int ringeB, int abzugA, int abzugB) {
        public Satz(int ringeA, int ringeB) {
            this(ringeA, ringeB, 0, 0);
        }

        public Satz {
            pruefe(ringeA, abzugA);
            pruefe(ringeB, abzugB);
        }

        private static void pruefe(int ringe, int abzug) {
            if (ringe < 0 || ringe > 10 * Ligaregel.PFEILE) {
                throw new IllegalArgumentException("Ein Satz hat 0 bis " + 10 * Ligaregel.PFEILE + " Ringe.");
            }
            if (abzug < 0 || abzug % Ligaregel.RINGABZUG != 0) {
                throw new IllegalArgumentException("Abgezogen werden je Verstoß " + Ligaregel.RINGABZUG + " Ringe.");
            }
        }

        public int gewertetA() { return ringeA - abzugA; }

        public int gewertetB() { return ringeB - abzugB; }
    }

    /**
     * @param saetze      gewertete Sätze
     * @param fertig      true, wenn nichts mehr geschossen wird
     * @param matchpunkteA 0, solange das Match läuft
     */
    public record Stand(int saetze, int satzpunkteA, int satzpunkteB, boolean fertig, int matchpunkteA, int matchpunkteB) {
    }

    /** Werte der Dreifachauflage (DSB 2.5): 10 bis 6, alles andere ist ein Fehlschuss. */
    private static final Set<String> WERTE = Set.of("X", "10", "9", "8", "7", "6", "M");

    private Ligamatch() {
    }

    public static Stand werte(Wertung wertung, List<Satz> saetze) {
        switch (wertung) {
            case A_VERLIERT: return new Stand(0, 0, Ligaregel.SATZPUNKTE_SIEG, true, 0, 2);
            case B_VERLIERT: return new Stand(0, Ligaregel.SATZPUNKTE_SIEG, 0, true, 2, 0);
            case BEIDE_VERLIEREN: return new Stand(0, 0, 0, true, 0, 0);
            default: break;
        }
        int a = 0;
        int b = 0;
        for (int i = 0; i < saetze.size(); i++) {
            if (i == Ligaregel.SAETZE) throw new IllegalArgumentException("Ein Match hat höchstens " + Ligaregel.SAETZE + " Sätze.");
            if (a >= Ligaregel.SATZPUNKTE_SIEG || b >= Ligaregel.SATZPUNKTE_SIEG) {
                throw new IllegalArgumentException("Das Match ist nach Satz " + i + " entschieden. Weitere Sätze werden nicht geschossen.");
            }
            Satz s = saetze.get(i);
            int v = Integer.compare(s.gewertetA(), s.gewertetB());
            a += v > 0 ? 2 : v == 0 ? 1 : 0;
            b += v < 0 ? 2 : v == 0 ? 1 : 0;
        }
        // Nach dem fünften Satz ohne sechs Satzpunkte steht es 5:5, dann werden die Matchpunkte geteilt (DSB 8.1.3)
        boolean fertig = a >= Ligaregel.SATZPUNKTE_SIEG || b >= Ligaregel.SATZPUNKTE_SIEG || saetze.size() == Ligaregel.SAETZE;
        int ma = !fertig ? 0 : a > b ? 2 : a == b ? 1 : 0;
        return new Stand(saetze.size(), a, b, fertig, ma, fertig ? 2 - ma : 0);
    }

    /** Ringe eines Satzes aus seinen Pfeilen. */
    public static int ringe(List<String> pfeile) {
        List<String> norm = new ArrayList<>();
        for (String p : pfeile) {
            String w = p == null ? "" : p.trim().toUpperCase(java.util.Locale.ROOT);
            if (!WERTE.contains(w)) throw new IllegalArgumentException("Eine " + w + " gibt es hier nicht. Erlaubt sind 10 bis 6 und M.");
            norm.add(w);
        }
        if (norm.size() != Ligaregel.PFEILE) throw new IllegalArgumentException("Ein Satz hat " + Ligaregel.PFEILE + " Pfeile je Mannschaft.");
        return norm.stream().mapToInt(Pfeilwertung::ringe).sum();
    }
}
