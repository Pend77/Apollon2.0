package de.apollon.domain.model;

import java.util.Comparator;

/**
 * Beschreibt, welche Zusatzzähler bei einer Disziplin erfasst werden, welche Werte sie haben
 * und in welcher Reihenfolge sie bei Ergebnisgleichheit entscheiden.
 *
 * @param zaehler1          Bezeichnung des ersten Zählers (z. B. "10er")
 * @param zaehler2          Bezeichnung des zweiten Zählers (z. B. "9er" oder "X")
 * @param maxProPfeil       höchster Wert eines Pfeils
 * @param wert1             Ringwert eines Pfeils im Zähler 1
 * @param wert2             Ringwert eines Pfeils im Zähler 2
 * @param zaehler2TeilVon1  true, wenn Zähler 2 eine Teilmenge von Zähler 1 ist (X sind auch 10er)
 * @param naechsterWert     höchster Wert, den ein Pfeil außerhalb der Zähler haben kann
 * @param zaehler2Zuerst    true, wenn bei Ergebnisgleichheit zuerst Zähler 2 entscheidet
 */
public record Wertungsschema(String zaehler1, String zaehler2, int maxProPfeil,
                             int wert1, int wert2, boolean zaehler2TeilVon1, int naechsterWert,
                             boolean zaehler2Zuerst) {

    /**
     * SpO 6.3.6.1: Bei Compound zählt in der Halle die äußere 10 als 9, die 10er sind also die Innen-10er.
     * SpO 6.4.3.1.1: Gleichheit entscheidet Anzahl 10er, dann 9er.
     */
    public static final Wertungsschema HALLE = new Wertungsschema("10er", "9er", 10, 10, 9, false, 8, false);
    /** SpO 6.5.3.1.1: zuerst Innen-10er (X), dann 10er einschließlich X. */
    public static final Wertungsschema FREILUFT = new Wertungsschema("10er", "X", 10, 10, 10, true, 9, true);
    /** SpO 6.6.7.6: zuerst 6er, dann 5er. */
    public static final Wertungsschema FELD = new Wertungsschema("6er", "5er", 6, 6, 5, false, 4, false);
    /** SpO 6.7.8.6: zuerst 11er, dann 10er. */
    public static final Wertungsschema DREI_D = new Wertungsschema("11er", "10er", 11, 11, 10, false, 8, false);

    /** Aufsteigender Vergleich nach Ringen und danach nach den Zählern in SpO-Reihenfolge. */
    public int vergleiche(Ergebnis a, Ergebnis b) {
        int c = Integer.compare(a.ringe(), b.ringe());
        if (c != 0) return c;
        int erst1 = zaehler2Zuerst ? a.zaehler2() : a.zaehler1();
        int erst2 = zaehler2Zuerst ? b.zaehler2() : b.zaehler1();
        c = Integer.compare(erst1, erst2);
        if (c != 0) return c;
        int dann1 = zaehler2Zuerst ? a.zaehler1() : a.zaehler2();
        int dann2 = zaehler2Zuerst ? b.zaehler1() : b.zaehler2();
        return Integer.compare(dann1, dann2);
    }

    /** Bester zuerst. */
    public Comparator<Ergebnis> besteZuerst() {
        return (a, b) -> vergleiche(b, a);
    }
}
