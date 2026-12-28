package de.apollon.domain.finale;

import de.apollon.domain.finale.Matchwertung.Seite;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Welche Matches eines Finalbaums ohne Gegner bleiben. Kann auf eine Seite niemand mehr kommen, ist das Match ein Freilos
 * für die andere, in jeder Runde und auch um Platz 3. Kann auf beide Seiten niemand kommen, entfällt es.
 * <p>
 * World Archery Book 2, 4.5.1.2: Ein Match mit Freilos findet nicht statt, weil Schützen fehlen, der Vorhandene kommt
 * weiter. Die SpO kennt Freilose nicht, dort gilt dasselbe (04_Offene_Fragen Nr. 11 und 87).
 * <p>
 * Das hängt nur davon ab, wer in Runde 1 steht. Ein Gegner, der noch nicht feststeht, ist deshalb nie ein Freilos.
 */
public final class Freilose {

    public enum Besetzung {
        /** Beide Seiten sind besetzt oder werden es noch. */
        SPIEL,
        /** Nur auf Seite A kommt jemand. */
        FREILOS_A,
        /** Nur auf Seite B kommt jemand. */
        FREILOS_B,
        /** Auf beide Seiten kommt niemand. */
        ENTFAELLT;

        /** Die Seite, die ohne Match weiterkommt, sonst null. */
        public Seite freilos() {
            return this == FREILOS_A ? Seite.A : this == FREILOS_B ? Seite.B : null;
        }

        private static Besetzung aus(boolean a, boolean b) {
            return a && b ? SPIEL : a ? FREILOS_A : b ? FREILOS_B : ENTFAELLT;
        }
    }

    public record Matchplatz(int runde, int nummer) {
    }

    /** Wer in einem Match der ersten Runde steht. */
    public record Erste(boolean a, boolean b) {
    }

    private Freilose() {
    }

    /**
     * @param groesse    Größe des Finalfelds
     * @param ersteRunde die Matches der Runde 1 nach Nummer
     * @return die Besetzung jedes Matches, auch die des Matches um Platz 3 (Runde 0)
     */
    public static Map<Matchplatz, Besetzung> berechne(int groesse, List<Erste> ersteRunde) {
        if (ersteRunde.size() != Finalbaum.matches(groesse, 1)) {
            throw new IllegalArgumentException("Ein Finale mit " + groesse + " Plätzen hat " + Finalbaum.matches(groesse, 1)
                    + " Matches in der ersten Runde.");
        }
        Map<Matchplatz, Besetzung> out = new HashMap<>();
        for (int n = 1; n <= ersteRunde.size(); n++) {
            Erste e = ersteRunde.get(n - 1);
            out.put(new Matchplatz(1, n), Besetzung.aus(e.a(), e.b()));
        }
        for (int r = 2; r <= Finalbaum.runden(groesse); r++) {
            for (int n = 1; n <= Finalbaum.matches(groesse, r); n++) {
                // Ein Sieger kommt aus jedem Match, das nicht entfällt
                List<Finalbaum.Ziel> v = Finalbaum.vorgaenger(groesse, r, n);
                out.put(new Matchplatz(r, n), Besetzung.aus(besetzung(out, v.get(0)) != Besetzung.ENTFAELLT,
                        besetzung(out, v.get(1)) != Besetzung.ENTFAELLT));
            }
        }
        List<Finalbaum.Ziel> halbfinals = Finalbaum.vorgaenger(groesse, 0, 1);
        if (!halbfinals.isEmpty()) {
            // Einen Verlierer gibt es nur, wo zwei gegeneinander antreten
            out.put(new Matchplatz(0, 1), Besetzung.aus(besetzung(out, halbfinals.get(0)) == Besetzung.SPIEL,
                    besetzung(out, halbfinals.get(1)) == Besetzung.SPIEL));
        }
        return out;
    }

    /** Besetzung eines Finalfelds, das erst noch erstellt wird, nach der Zahl der Schützen oder Teams. */
    public static Map<Matchplatz, Besetzung> berechne(int groesse, int teilnehmer) {
        return berechne(groesse, Finaltabelle.ersteRunde(groesse, teilnehmer).stream()
                .map(p -> new Erste(p.setzOben() != 0, p.setzUnten() != 0)).toList());
    }

    private static Besetzung besetzung(Map<Matchplatz, Besetzung> m, Finalbaum.Ziel z) {
        return m.get(new Matchplatz(z.runde(), z.nummer()));
    }
}
