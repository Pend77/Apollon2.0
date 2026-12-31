package de.apollon.domain;

import de.apollon.domain.finale.Teamkuerzel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 13 B1: Kürzel der Mitglieder im Team-Finale. */
class TeamkuerzelTest {

    @Test
    void anfangsbuchstabenVonVorUndNachname() {
        assertEquals(List.of("AB", "ÖM", "CD"), Teamkuerzel.fuer(List.of("Anna Berg", "Özlem Meyer-Schulz", "Carl von Dorn")));
        assertEquals(List.of("A", "?"), Teamkuerzel.fuer(List.of("Anna", " ")));
    }

    @Test
    void gleicheKuerzelBekommenEineZahl() {
        assertEquals(List.of("AB1", "CD", "AB2"), Teamkuerzel.fuer(List.of("Anna Berg", "Carl Dorn", "Arne Beck")));
    }
}
