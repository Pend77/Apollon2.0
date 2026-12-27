package de.apollon.domain.regelwerk.dbsv;

import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.regelwerk.Gleichstandsregel.Anzahl;
import de.apollon.domain.regelwerk.Gleichstandsregel.SummeAndererRunde;
import de.apollon.domain.regelwerk.Gleichstandsregel.Zaehler;
import de.apollon.domain.wertung.Zonenwertung;

import java.util.List;
import java.util.Set;

/**
 * Wertung und Gleichstand des DBSV (WKO 2026-1, Daten in docs/08_Regelwerke.md Abschnitt 2).
 * Bei "Treffer nach Pfeil" zählt der erste Treffer, danach wird auf das Ziel nicht mehr geschossen.
 */
public final class DbsvWertung {

    private DbsvWertung() {
    }

    /** Zonen der Waldrunde und des 3D von innen nach außen. */
    public static final List<String> ZONEN = List.of("Innere Killzone", "Äußere Killzone", "Körper");

    /** Waldrunde (WKO 8.5): 1. Pfeil 15X, 15, 12. 2. Pfeil 10X, 10, 7. 3. Pfeil 5X, 5, 2. X nur für den Gleichstand. */
    public static final Zonenwertung WALD = new Zonenwertung(ZONEN, List.of(
            List.of("15X", "15", "12"),
            List.of("10X", "10", "7"),
            List.of("5X", "5", "2")));

    /** 3D Waldrunde (WKO 10.5): wie die Waldrunde, aber ohne X. Innere und äußere Killzone zählen gleich. */
    public static final Zonenwertung DREI_D_WALD = new Zonenwertung(ZONEN, List.of(
            List.of("15", "15", "12"),
            List.of("10", "10", "7"),
            List.of("5", "5", "2")));

    /** 3D Jagdrunde (WKO 10.5): 1 Pfeil, innere Killzone 15, äußere 12, Körper 7. */
    public static final Zonenwertung DREI_D_JAGD = new Zonenwertung(ZONEN, List.of(
            List.of("15", "12", "7")));

    /** Feld (WKO 7.4.5): mehr 5er und 6er zusammen, dann mehr 6er, dann gleichrangig. */
    public static final Gleichstandsregel GLEICHSTAND_FELD = Gleichstandsregel.von(List.of(
            new Zaehler("5er und 6er", 1, new Anzahl(Set.of("5", "6"))),
            new Zaehler("6er", 2, new Anzahl(Set.of("6")))));

    /** Waldrunde (WKO 8.5.5): mehr 15er einschließlich 15X, dann mehr X, dann gleichrangig. */
    public static final Gleichstandsregel GLEICHSTAND_WALD = Gleichstandsregel.von(List.of(
            new Zaehler("15er", 1, new Anzahl(Set.of("15", "15X"))),
            new Zaehler("X", 2, new Anzahl(Set.of("15X", "10X", "5X")))));

    /** Distanz der Waldrunde im 3D, die Jagdrunde ist die zweite (WKO 1.12.2: beide Runden desselben Turniers). */
    public static final int DREI_D_WALDRUNDE = 1;
    public static final int DREI_D_JAGDRUNDE = 2;

    /**
     * 3D (WKO 10.7.4): höhere Punktzahl der Jagdrunde, dann mehr 15er der Waldrunde, dann gleichrangig.
     * Die 15er der Jagdrunde zählen nicht mit.
     */
    public static final Gleichstandsregel GLEICHSTAND_3D = Gleichstandsregel.von(List.of(
            new Zaehler("Jagdrunde", 1, new SummeAndererRunde(DREI_D_JAGDRUNDE)),
            new Zaehler("15er Wald", 2, new Anzahl(Set.of("15"), DREI_D_WALDRUNDE))));

    /**
     * Wald- und Jagdrunde an zwei Tagen (14 M20). Die Felder sind dieselben wie bei {@link #GLEICHSTAND_3D}, die Summe beider
     * Tage entscheidet deshalb nach WKO 10.7.4. Was erst am anderen Tag geschossen wird, bleibt 0 (Distanz 0 gibt es nicht).
     */
    public static final Gleichstandsregel GLEICHSTAND_3D_WALD = Gleichstandsregel.von(List.of(
            new Zaehler("Jagdrunde", 1, new SummeAndererRunde(0)),
            new Zaehler("15er Wald", 2, new Anzahl(Set.of("15")))));
    public static final Gleichstandsregel GLEICHSTAND_3D_JAGD = Gleichstandsregel.von(List.of(
            new Zaehler("Jagdrunde", 1, new SummeAndererRunde(1)),
            new Zaehler("15er Wald", 2, new SummeAndererRunde(0))));

    /** Scheibe im Freien, 144er, 720er, 900er (WKO 3.7, 5.7, 6.7): mehr 10er einschließlich X, dann mehr X. */
    public static final Gleichstandsregel GLEICHSTAND_SCHEIBE = Gleichstandsregel.von(List.of(
            new Zaehler("10er", 1, new Anzahl(Set.of("10", "X"))),
            new Zaehler("X", 2, new Anzahl(Set.of("X")))));

    /** Halle (WKO 4.7): mehr 10er, dann mehr 9er. */
    public static final Gleichstandsregel GLEICHSTAND_HALLE = Gleichstandsregel.von(List.of(
            new Zaehler("10er", 1, new Anzahl(Set.of("10"))),
            new Zaehler("9er", 2, new Anzahl(Set.of("9")))));
}
