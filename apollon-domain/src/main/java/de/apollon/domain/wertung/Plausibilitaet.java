package de.apollon.domain.wertung;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.model.Wertungsschema;

import java.util.ArrayList;
import java.util.List;

/**
 * Prüft eine Ergebniseingabe sofort beim Tippen.
 * Die Meldungen sind für Helfer formuliert und erklären, was nicht stimmt.
 */
public final class Plausibilitaet {

    private Plausibilitaet() {
    }

    /**
     * Prüfung nach der Rundenvorgabe des Schützen (07 Aufgabe B3). Beim DSB wie bisher nach dem Wertungsschema.
     * Bei anderen Regelwerken: keine negativen Werte, höchstens Pfeile mal höchster Wert, kein Zähler über der
     * Pfeilzahl. Zähler, die das Programm selbst rechnet ({@link Gleichstandsregel.SummeAndererRunde}), prüft es nicht.
     */
    public static List<String> pruefe(Ergebnis e, int pfeile, Rundenvorgabe r) {
        if (r.schema() != null) return pruefe(e, pfeile, r.schema());
        if (e.ringe() < 0 || e.zaehler1() < 0 || e.zaehler2() < 0 || e.zaehler3() < 0) {
            return List.of("Negative Werte sind nicht möglich.");
        }
        List<String> m = new ArrayList<>(pruefeNurRinge(e.ringe(), pfeile, r));
        Gleichstandsregel g = r.gleichstand();
        for (Gleichstandsregel.Zaehler z : g.zaehler()) {
            if (z.kriterium() instanceof Gleichstandsregel.SummeAndererRunde) continue;
            if (e.zaehler(z.feld()) > pfeile) {
                m.add("Es gibt nur " + pfeile + " Pfeile, aber " + e.zaehler(z.feld()) + " " + z.bezeichnung() + ".");
            }
        }
        return m;
    }

    /** Nur die Ringe nach der Rundenvorgabe des Schützen. */
    public static List<String> pruefeNurRinge(int ringe, int pfeile, Rundenvorgabe r) {
        if (r.schema() != null) return pruefeNurRinge(ringe, pfeile, r.schema());
        if (ringe < 0) return List.of("Negative Werte sind nicht möglich.");
        int max = pfeile * r.maxProPfeil();
        return ringe > max ? List.of("Mit " + pfeile + " Pfeilen sind höchstens " + max + " Ringe möglich.") : List.of();
    }

    /** Option "Nur Ringe eingeben" (Funktionslandkarte 10.1): Zähler werden nicht erfasst, nur die Ringe geprüft. */
    public static List<String> pruefeNurRinge(int ringe, int pfeile, Wertungsschema s) {
        if (ringe < 0) return List.of("Negative Werte sind nicht möglich.");
        int max = pfeile * s.maxProPfeil();
        return ringe > max ? List.of("Mit " + pfeile + " Pfeilen sind höchstens " + max + " Ringe möglich.") : List.of();
    }

    public static List<String> pruefe(Ergebnis e, int pfeile, Wertungsschema s) {
        List<String> m = new ArrayList<>();
        if (e.ringe() < 0 || e.zaehler1() < 0 || e.zaehler2() < 0) {
            m.add("Negative Werte sind nicht möglich.");
            return m;
        }
        int max = pfeile * s.maxProPfeil();
        if (e.ringe() > max) {
            m.add("Mit " + pfeile + " Pfeilen sind höchstens " + max + " Ringe möglich.");
        }
        int min;
        int obergrenze;
        if (s.zaehler2TeilVon1()) {
            if (e.zaehler1() > pfeile) {
                m.add("Es gibt nur " + pfeile + " Pfeile, aber " + e.zaehler1() + " " + s.zaehler1() + ".");
            }
            if (e.zaehler2() > e.zaehler1()) {
                m.add("Es kann nicht mehr " + s.zaehler2() + " als " + s.zaehler1() + " geben.");
            }
            min = e.zaehler1() * s.wert1();
            obergrenze = min + Math.max(0, pfeile - e.zaehler1()) * s.naechsterWert();
        } else {
            if (e.zaehler1() + e.zaehler2() > pfeile) {
                m.add(s.zaehler1() + " und " + s.zaehler2() + " zusammen sind mehr als " + pfeile + " Pfeile.");
            }
            min = e.zaehler1() * s.wert1() + e.zaehler2() * s.wert2();
            obergrenze = min + Math.max(0, pfeile - e.zaehler1() - e.zaehler2()) * s.naechsterWert();
        }
        if (m.isEmpty() && e.ringe() < min) {
            m.add("Mit diesen " + s.zaehler1() + "/" + s.zaehler2() + " sind mindestens " + min + " Ringe nötig.");
        }
        if (m.isEmpty() && e.ringe() > obergrenze) {
            m.add("Mit nur diesen " + s.zaehler1() + "/" + s.zaehler2() + " sind höchstens " + obergrenze
                    + " Ringe möglich. Fehlen " + s.zaehler1() + " oder " + s.zaehler2() + "?");
        }
        return m;
    }
}
