package de.apollon.domain.liga;

import java.util.Collection;

/** Startnummern gelten die ganze Saison und werden am Köcher getragen (RSB-A 3.4, DSB 3.5). */
public enum Startnummern {
    /** Jede Mannschaft hat ihren 100er Bereich: 101, 102 für die erste, 801 für die achte. */
    BEREICH,
    /** In jeder Mannschaft von 1 an. */
    FORTLAUFEND;

    public static final int HOECHSTE = 9999;

    /** @param mannschaft Nummer der Mannschaft in dieser Saison, ihr Setzplatz beim Anlegen */
    public int erste(int mannschaft) {
        return this == BEREICH ? 100 * mannschaft + 1 : 1;
    }

    /** Die nächste freie Nummer der Mannschaft. */
    public int naechste(int mannschaft, Collection<Integer> vergeben) {
        int n = erste(mannschaft);
        while (vergeben.contains(n)) n++;
        return n;
    }
}
