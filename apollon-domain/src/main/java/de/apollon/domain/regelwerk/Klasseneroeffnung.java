package de.apollon.domain.regelwerk;

/**
 * Ab wie vielen Meldungen eine Klasse bei einer Meisterschaft gewertet wird.
 *
 * @param mindestens       Mindestzahl Meldungen, 0 = jede Klasse wird eröffnet
 * @param mindestensJugend Mindestzahl für die Jugendklassen
 * @param mannschaften     Mindestzahl Mannschaften für eine Mannschaftswertung, 0 = keine Grenze
 */
public record Klasseneroeffnung(int mindestens, int mindestensJugend, int mannschaften) {

    /** Jede Klasse wird eröffnet (DSB, WA, DFBV). */
    public static final Klasseneroeffnung KEINE = new Klasseneroeffnung(0, 0, 0);

    public boolean aktiv() {
        return mindestens > 0 || mindestensJugend > 0;
    }
}
