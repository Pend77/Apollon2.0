package de.apollon.domain.wertung;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.model.Wertungsschema;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Eingabe Pfeil für Pfeil (Wizard 5, elektronische Erfassung). Passensummen, Gesamtsumme und die Zähler
 * für die Gleichstandsregel rechnet das Programm aus den einzelnen Pfeilen.
 * "M" ist ein Fehlschuss (0 Ringe). "X" ist im Freien die Innenzehn: sie zählt 10 Ringe, als 10er und als X.
 */
public final class Pfeilwertung {

    public record Auswertung(Ergebnis ergebnis, List<Integer> passen, int anzahl) {
    }

    private Pfeilwertung() {
    }

    /**
     * Erlaubte Werte in der Reihenfolge der Tastatur.
     * Halle 10 bis 1 (SpO 6.3.6.1, bei Compound zählt nur die Innenzehn als 10), im Freien zusätzlich X,
     * Feld 6 bis 1, 3D 11, 10, 8, 5.
     */
    public static List<String> werte(Turniertyp typ) {
        List<String> w = new ArrayList<>();
        switch (typ) {
            case HALLE -> { for (int i = 10; i >= 1; i--) w.add(String.valueOf(i)); }
            case FREILUFT -> { w.add("X"); for (int i = 10; i >= 1; i--) w.add(String.valueOf(i)); }
            case FELD -> { for (int i = 6; i >= 1; i--) w.add(String.valueOf(i)); }
            case DREI_D -> w.addAll(List.of("11", "10", "8", "5"));
        }
        w.add("M");
        return w;
    }

    /** Ringwert eines Pfeils. */
    public static int ringe(String pfeil) {
        String p = pfeil.trim().toUpperCase(Locale.ROOT);
        if (p.equals("M")) return 0;
        if (p.equals("X")) return 10;
        return Integer.parseInt(p);
    }

    /** Prüft die Pfeile einer Distanz. Leere Liste ist erlaubt (noch nichts geschossen). */
    public static List<String> pruefe(Turniertyp typ, List<String> pfeile, int pfeileProDistanz) {
        List<String> m = new ArrayList<>();
        List<String> erlaubt = werte(typ);
        if (pfeile.size() > pfeileProDistanz) {
            m.add("Ein Durchgang hat " + pfeileProDistanz + " Pfeile, eingegeben sind " + pfeile.size() + ".");
        }
        for (int i = 0; i < pfeile.size(); i++) {
            String p = pfeile.get(i) == null ? "" : pfeile.get(i).trim().toUpperCase(Locale.ROOT);
            if (!erlaubt.contains(p)) {
                m.add("Pfeil " + (i + 1) + ": \"" + pfeile.get(i) + "\" gibt es hier nicht. Erlaubt: " + String.join(", ", erlaubt) + ".");
            }
        }
        return m;
    }

    /**
     * Rechnet Ringe, Zähler und Passensummen. Zähler nach {@link Wertungsschema}:
     * Halle 10er und 9er, im Freien 10er (einschließlich X) und X, Feld 6er und 5er, 3D 11er und 10er.
     */
    public static Auswertung werte(Turniertyp typ, List<String> pfeile) {
        Wertungsschema s = typ.schema();
        int ringe = 0;
        int z1 = 0;
        int z2 = 0;
        List<Integer> passen = new ArrayList<>();
        int proPasse = typ.pfeileProPasse();
        int passe = 0;
        for (int i = 0; i < pfeile.size(); i++) {
            String p = pfeile.get(i).trim().toUpperCase(Locale.ROOT);
            int r = ringe(p);
            ringe += r;
            passe += r;
            if (typ == Turniertyp.FREILUFT) {
                if (r == 10) z1++;
                if (p.equals("X")) z2++;
            } else {
                if (r == s.wert1()) z1++;
                if (r == s.wert2()) z2++;
            }
            if ((i + 1) % proPasse == 0 || i == pfeile.size() - 1) {
                passen.add(passe);
                passe = 0;
            }
        }
        return new Auswertung(new Ergebnis(ringe, z1, z2), passen, pfeile.size());
    }
}
