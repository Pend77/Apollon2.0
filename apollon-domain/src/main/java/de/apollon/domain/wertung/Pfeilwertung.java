package de.apollon.domain.wertung;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.model.Wertungsschema;
import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.regelwerk.Eingabeart;
import de.apollon.domain.regelwerk.Gleichstandsregel;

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
     * Wert eines Pfeils bzw. eines Ziels. M ist kein Treffer, X allein ist die Innenzehn (10).
     * Sonst zählt die Zahl am Anfang: "15X" ist 15 (DBSV Wald, X nur für den Gleichstand, 07 Aufgabe B3).
     */
    public static int ringe(String pfeil) {
        String p = pfeil.trim().toUpperCase(Locale.ROOT);
        if (p.equals("M")) return 0;
        if (p.equals("X")) return 10;
        int i = 0;
        while (i < p.length() && Character.isDigit(p.charAt(i))) i++;
        if (i == 0) throw new IllegalArgumentException("Den Wert " + pfeil + " gibt es nicht.");
        return Integer.parseInt(p.substring(0, i));
    }

    /**
     * Prüft die Pfeile einer Distanz gegen die Rundenvorgabe des Schützen (Pfeilzahl und erlaubte Werte je Auflage,
     * siehe {@link Rundenvorgabe#werte()}). Leere Liste ist erlaubt (noch nichts geschossen).
     */
    public static List<String> pruefe(Rundenvorgabe r, List<String> pfeile) {
        List<String> m = new ArrayList<>();
        List<String> erlaubt = r.werte();
        if (pfeile.size() > r.pfeileProDistanz()) {
            String was = r.eingabeart() == Eingabeart.TREFFER_NACH_PFEIL ? " Ziele" : " Pfeile";
            m.add("Ein Durchgang hat " + r.pfeileProDistanz() + was + ", eingegeben sind " + pfeile.size() + ".");
        }
        for (int i = 0; i < pfeile.size(); i++) {
            String p = pfeile.get(i) == null ? "" : pfeile.get(i).trim().toUpperCase(Locale.ROOT);
            if (!erlaubt.contains(p)) {
                String wo = r.auflage() == null ? "hier" : "auf der Auflage " + r.auflage().kurz();
                m.add("Pfeil " + (i + 1) + ": Eine " + pfeile.get(i) + " gibt es " + wo + " nicht. Erlaubt: "
                        + String.join(", ", erlaubt) + ".");
            }
        }
        return m;
    }

    /**
     * Rechnet Ringe, Zähler und Passensummen einer Distanz nach der Rundenvorgabe des Schützen (07 Aufgabe B3).
     * Die Zähler zählt die {@link Gleichstandsregel} der Runde, z. B. DBSV Wald 15er und X, DFBV Treffer.
     *
     * @param distanz Nummer der Distanz ab 1 (für Zähler, die nur in einer Distanz gelten)
     */
    public static Auswertung werte(Rundenvorgabe r, int distanz, List<String> pfeile) {
        r = r.distanz(distanz);
        int ringe = 0;
        int passe = 0;
        List<Integer> passen = new ArrayList<>();
        for (int i = 0; i < pfeile.size(); i++) {
            int w = ringe(pfeile.get(i));
            ringe += w;
            passe += w;
            if ((i + 1) % r.pfeileProPasse() == 0 || i == pfeile.size() - 1) {
                passen.add(passe);
                passe = 0;
            }
        }
        int[] z = r.gleichstand().zaehle(distanz, pfeile, ringe);
        return new Auswertung(new Ergebnis(ringe, z[0], z[1], z[2]), passen, pfeile.size());
    }

    /**
     * Rechnet Ringe, Zähler und Passensummen nach dem Turniertyp des DSB. Zähler nach {@link Wertungsschema}:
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
