package de.apollon.domain;

import de.apollon.domain.vorlage.Vorjahr;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Turnier wie letztes Jahr anlegen (07 Aufgabe G1). */
class VorjahrTest {

    private static final LocalDate ALT = LocalDate.of(2026, 1, 17); // Samstag

    /** Gleicher Wochentag ein Jahr später, bei älteren Turnieren das nächste Jahr ab heute. */
    @Test
    void datumGleicherWochentag() {
        LocalDate neu = Vorjahr.datum(ALT, LocalDate.of(2026, 12, 5));
        assertEquals(LocalDate.of(2027, 1, 16), neu);
        assertEquals(DayOfWeek.SATURDAY, neu.getDayOfWeek());
        assertEquals(LocalDate.of(2028, 1, 15), Vorjahr.datum(ALT, LocalDate.of(2027, 2, 1)));
    }

    /** Nur die Jahreszahlen des alten Turniers werden ersetzt. */
    @Test
    void nameMitNeuemJahr() {
        LocalDate neu = LocalDate.of(2027, 1, 16);
        assertEquals("Kreismeisterschaft Halle 2027", Vorjahr.name("Kreismeisterschaft Halle 2026", ALT, neu));
        assertEquals("Hallensaison 2026/27", Vorjahr.name("Hallensaison 2025/26", ALT, neu));
        assertEquals("Hallensaison 2026/2027", Vorjahr.name("Hallensaison 2025/2026", ALT, neu));
        assertEquals("1958 gegründet, Turnier 2027", Vorjahr.name("1958 gegründet, Turnier 2026", ALT, neu));
        assertEquals("Vereinsturnier", Vorjahr.name("Vereinsturnier", ALT, neu));
        assertEquals("Turnier 2026", Vorjahr.name("Turnier 2026", ALT, ALT.plusDays(7)));
    }

    @Test
    void tagVersatz() {
        assertEquals(0, Vorjahr.tagVersatz(ALT, ALT));
        assertEquals(1, Vorjahr.tagVersatz(ALT.plusDays(1), ALT));
        assertEquals(0, Vorjahr.tagVersatz(null, ALT));
    }
}
