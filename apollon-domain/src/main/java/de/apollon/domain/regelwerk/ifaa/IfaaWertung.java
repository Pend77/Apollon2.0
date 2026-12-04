package de.apollon.domain.regelwerk.ifaa;

import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.regelwerk.Gleichstandsregel.Anzahl;
import de.apollon.domain.regelwerk.Gleichstandsregel.AnzahlTreffer;
import de.apollon.domain.regelwerk.Gleichstandsregel.Sonderverfahren;
import de.apollon.domain.regelwerk.Gleichstandsregel.Zaehler;
import de.apollon.domain.wertung.Zonenwertung;

import java.util.List;
import java.util.Set;

/**
 * Wertung und Gleichstand der IFAA nach der DFBV-Sportordnung (September 2026, Daten in docs/08_Regelwerke.md
 * Abschnitt 3). Auf Feld- und Hallenauflagen ist die Mitte "5X": Sie zählt 5 und für den Gleichstand als X.
 */
public final class IfaaWertung {

    private IfaaWertung() {
    }

    /**
     * Tierbild bekannt (DFBV 6.7.6, IFAA Book of Rules): Kill 20, 16, 12, Wound 18, 14, 10 für den 1., 2., 3. Pfeil.
     * Annahme: Das Bild in 6.7.6.7 ist im PDF nicht lesbar, die Werte stammen aus dem Text in 08 (IFAA).
     */
    public static final Zonenwertung TIERBILD = new Zonenwertung(List.of("Kill", "Wound"), List.of(
            List.of("20", "18"),
            List.of("16", "14"),
            List.of("12", "10")));

    /** 3D Drei-Pfeil (DFBV 6.7.8): Kill 20, 14, 8. Vital 18, 12, 6. Wound 16, 10, 4 für den 1., 2., 3. Pfeil. */
    public static final Zonenwertung DREI_PFEIL = new Zonenwertung(List.of("Kill", "Vital", "Wound"), List.of(
            List.of("20", "18", "16"),
            List.of("14", "12", "10"),
            List.of("8", "6", "4")));

    /**
     * Halle, Feld und Jagd (DFBV 7.1.4): mehr getroffene Pfeile, dann mehr X, dann mehr 5er, dann K.O.-Runde (7.2).
     * Annahme: Die 5er zählen das X mit, weil das X eine 5 ist.
     */
    public static final Gleichstandsregel GLEICHSTAND_SCHEIBE = new Gleichstandsregel(List.of(
            new Zaehler("Treffer", 1, new AnzahlTreffer()),
            new Zaehler("X", 2, new Anzahl(Set.of("5X"))),
            new Zaehler("5er", 3, new Anzahl(Set.of("5", "5X")))), false, Sonderverfahren.KO_RUNDE);

    /**
     * Bowhunter im Tierbild (DFBV 7.1.4): mehr getroffene Pfeile, dann mehr Kill, dann K.O.-Runde.
     * Annahme: Vital gibt es auf der Tierbildauflage nicht, der dritte Zähler entfällt.
     */
    public static final Gleichstandsregel GLEICHSTAND_TIERBILD = new Gleichstandsregel(List.of(
            new Zaehler("Treffer", 1, new AnzahlTreffer()),
            new Zaehler("Kill", 2, new Anzahl(Set.of("20", "16", "12")))), false, Sonderverfahren.KO_RUNDE);

    /** Bowhunter in der Hunter-Runde (DFBV 7.1.4.3, Werte 6.7.9 nach IFAA Book of Rules): Treffer, Kill 20, Vital 16. */
    public static final Gleichstandsregel GLEICHSTAND_HUNTER = new Gleichstandsregel(List.of(
            new Zaehler("Treffer", 1, new AnzahlTreffer()),
            new Zaehler("Kill", 2, new Anzahl(Set.of("20"))),
            new Zaehler("Vital", 3, new Anzahl(Set.of("16")))), false, Sonderverfahren.KO_RUNDE);

    /** Bowhunter in der Doppelhunter-Runde (DFBV 7.1.4.3 und 6.7.10): Treffer, Kill 10, Vital 8. */
    public static final Gleichstandsregel GLEICHSTAND_DOPPELHUNTER = new Gleichstandsregel(List.of(
            new Zaehler("Treffer", 1, new AnzahlTreffer()),
            new Zaehler("Kill", 2, new Anzahl(Set.of("10"))),
            new Zaehler("Vital", 3, new Anzahl(Set.of("8")))), false, Sonderverfahren.KO_RUNDE);

    /** Bowhunter im 3D Drei-Pfeil (DFBV 7.1.4): mehr getroffene Pfeile, dann mehr Kill, dann mehr Vital, dann K.O.-Runde. */
    public static final Gleichstandsregel GLEICHSTAND_DREI_PFEIL = new Gleichstandsregel(List.of(
            new Zaehler("Treffer", 1, new AnzahlTreffer()),
            new Zaehler("Kill", 2, new Anzahl(Set.of("20", "14", "8"))),
            new Zaehler("Vital", 3, new Anzahl(Set.of("18", "12", "6")))), false, Sonderverfahren.KO_RUNDE);
}
