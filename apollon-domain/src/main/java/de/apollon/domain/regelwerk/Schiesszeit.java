package de.apollon.domain.regelwerk;

import java.time.Duration;

/**
 * Schießzeit je Passe, nur wo das Regelwerk sie mit Fundstelle nennt (11 L3).
 *
 * @param pfeile     Pfeile je Passe
 * @param zeit       Zeit für die Passe
 * @param fundstelle z. B. „SpO 6.4.3.1“
 */
public record Schiesszeit(int pfeile, Duration zeit, String fundstelle) {

    /** „3 Pfeile in 2 Minuten (SpO 6.4.3.1)“ */
    public String text() {
        long min = zeit.toMinutes();
        return pfeile + " Pfeile in " + min + (min == 1 ? " Minute" : " Minuten") + " (" + fundstelle + ")";
    }
}
