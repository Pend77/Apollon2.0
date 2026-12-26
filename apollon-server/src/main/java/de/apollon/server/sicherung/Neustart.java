package de.apollon.server.sicherung;

import de.apollon.server.ApollonApplication;
import org.springframework.stereotype.Component;

/**
 * Startet Apollon im selben Programm neu (14 M1, Anwender am 26.12.2026: „Apollon startet sich selbst wieder“).
 * Fenster und Konsole bleiben, deshalb verhalten sich {@code start.cmd} und das installierte Programm gleich.
 */
@Component
public class Neustart {

    /** @return false, wenn Apollon nicht über {@code main} gestartet wurde (Tests), dann startet nichts neu */
    public boolean ausloesen() {
        return ApollonApplication.neuStarten();
    }
}
