package de.apollon.domain;

import de.apollon.domain.monitor.Monitoransicht;
import org.junit.jupiter.api.Test;

import static de.apollon.domain.monitor.Monitoransicht.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** 07 Phase C: Liveanzeige. */
class MonitorTest {

    /** 07 C1: Vorlauf ohne Ergebnis, Ergebnisse ab dem ersten Pfeil, Finale solange es läuft. */
    @Test
    void ansichtWechseltSelbst() {
        assertEquals(VORLAUF, Monitoransicht.ermittle(null, false, false));
        assertEquals(ERGEBNISSE, Monitoransicht.ermittle(AUTOMATISCH, true, false));
        assertEquals(FINALE, Monitoransicht.ermittle(null, true, true));
    }

    /** 07 C1.3: Das Büro kann die Ansicht von Hand festlegen. */
    @Test
    void festgelegteAnsichtGehtVor() {
        assertEquals(ERGEBNISSE, Monitoransicht.ermittle(ERGEBNISSE, false, true));
        assertEquals(VORLAUF, Monitoransicht.ermittle(VORLAUF, true, false));
    }
}
