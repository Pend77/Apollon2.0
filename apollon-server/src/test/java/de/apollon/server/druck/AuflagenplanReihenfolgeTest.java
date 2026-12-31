package de.apollon.server.druck;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 13 B8: Steht die Schießleitung rechts, liegt die letzte Scheibe oben rechts, vier je Reihe. */
class AuflagenplanReihenfolgeTest {

    @Test
    void vonDerSchiessleitungAus() {
        List<Integer> sechs = List.of(1, 2, 3, 4, 5, 6);
        assertEquals(sechs, AuflagenplanPdf.reihenfolge(sechs, false));
        assertEquals(Arrays.asList(3, 4, 5, 6, null, null, 1, 2), AuflagenplanPdf.reihenfolge(sechs, true));
        assertEquals(List.of(1, 2, 3, 4), AuflagenplanPdf.reihenfolge(List.of(1, 2, 3, 4), true));
        assertEquals(Arrays.asList(null, null, null, 1), AuflagenplanPdf.reihenfolge(List.of(1), true));
        assertEquals(List.of(), AuflagenplanPdf.reihenfolge(List.of(), true));
    }
}
