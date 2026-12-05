package de.apollon.domain;

import de.apollon.domain.model.Nationen;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 07 C5.4: IOC- und ISO-Kürzel weichen ab, die Tabelle ordnet zu. */
class NationenTest {

    @Test
    void iocZuIso() {
        assertEquals("de", Nationen.zu("GER").orElseThrow().iso());
        assertEquals("ch", Nationen.zu("sui").orElseThrow().iso());
        assertEquals("nl", Nationen.zu(" NED ").orElseThrow().iso());
        assertEquals("Österreich", Nationen.zu("AUT").orElseThrow().name());
    }

    @Test
    void isoWirdErkanntUndUnbekanntesNicht() {
        assertEquals("GER", Nationen.zu("DE").orElseThrow().ioc());
        assertTrue(Nationen.zu("XYZ").isEmpty());
        assertTrue(Nationen.zu("").isEmpty());
        assertNull(Nationen.zu("TPE").orElseThrow().iso());
    }

    @Test
    void alleNachNameSortiert() {
        assertEquals("Ägypten", Nationen.alle().getFirst().name());
    }
}
