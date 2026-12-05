package de.apollon.domain;

import de.apollon.domain.meldung.Weitermeldung;
import de.apollon.domain.meldung.Weitermeldung.Eintrag;
import de.apollon.domain.meldung.Weitermeldung.Status;
import de.apollon.domain.meldung.Weitermeldung.Wunsch;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Weitermeldung nur nach Ringen (07 E1, 04_Offene_Fragen Nr. 41). */
class WeitermeldungTest {

    private static Eintrag e(String id, Integer platz, int ringe, Wunsch wunsch) {
        return new Eintrag(id, platz, ringe, true, wunsch);
    }

    private static List<Status> status(List<Eintrag> liste, Integer limit) {
        return Weitermeldung.ermittle(liste, limit).stream().map(Weitermeldung.Meldung::status).toList();
    }

    /** Limit 280, Platz 3 verzichtet, zwei Schützen mit genau 280 Ringen sind beide qualifiziert. */
    @Test
    void nurNachRingenUndGleichstandBeideQualifiziert() {
        List<Eintrag> liste = List.of(
                e("A", 1, 295, Wunsch.JA),
                e("B", 2, 290, null),
                e("C", 3, 288, Wunsch.NEIN),
                e("D", 4, 280, Wunsch.JA),
                e("E", 4, 280, Wunsch.JA),
                e("F", 6, 279, Wunsch.JA));
        assertEquals(List.of(Status.QUALIFIZIERT, Status.QUALIFIZIERT, Status.VERZICHTET, Status.QUALIFIZIERT,
                Status.QUALIFIZIERT, Status.UNTER_LIMIT), status(liste, 280));
    }

    /** Ohne Limitzahl wird jeder gemeldet, der nicht verzichtet. */
    @Test
    void ohneLimitAlleGemeldetAusserVerzicht() {
        List<Eintrag> liste = List.of(e("A", 1, 295, null), e("B", 2, 200, Wunsch.NEIN), e("C", 3, 100, Wunsch.JA));
        assertEquals(List.of(Status.GEMELDET, Status.VERZICHTET, Status.GEMELDET), status(liste, null));
    }

    /** Unvollständige oder nicht gewertete Ergebnisse werden nie gemeldet, auch nicht mit hohen Ringen. */
    @Test
    void ohneErgebnisNichtGemeldet() {
        List<Eintrag> liste = List.of(new Eintrag("A", 1, 300, false, Wunsch.JA), e("B", null, 300, Wunsch.JA));
        assertEquals(List.of(Status.OHNE_ERGEBNIS, Status.OHNE_ERGEBNIS), status(liste, 250));
        assertFalse(Status.OHNE_ERGEBNIS.weiter());
        assertTrue(Status.QUALIFIZIERT.weiter());
        assertTrue(Status.GEMELDET.weiter());
        assertFalse(Status.VERZICHTET.weiter());
    }
}
