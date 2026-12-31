package de.apollon.domain;

import de.apollon.domain.regelwerk.Wildcard;
import de.apollon.domain.regelwerk.Wildcard.Bewerber;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** DBSV WKO 1.11.2: Die beiden Besten einer nicht eröffneten Klasse. */
class WildcardTest {

    private static Bewerber b(long id, Integer ringe) {
        return new Bewerber(id, ringe, false);
    }

    private static Bewerber hat(long id, Integer ringe) {
        return new Bewerber(id, ringe, true);
    }

    @Test
    void dieBeidenBesten() {
        assertEquals(List.of(1L, 3L), Wildcard.berechtigt(List.of(b(1, 500), b(2, 400), b(3, 450))));
        // Gleich an der Grenze: beide kommen in Frage, das Büro entscheidet
        assertEquals(List.of(1L, 2L, 3L), Wildcard.berechtigt(List.of(b(1, 500), b(2, 450), b(3, 450))));
        // Ohne Vorleistung lässt sich nichts ausschließen
        assertEquals(List.of(1L, 2L), Wildcard.berechtigt(List.of(b(1, null), b(2, null))));
    }

    @Test
    void hoechstensZweiUndNiemandRuecktNach() {
        assertEquals(List.of(2L), Wildcard.berechtigt(List.of(hat(1, 500), b(2, 450), b(3, 400))));
        assertEquals(List.of(), Wildcard.berechtigt(List.of(hat(1, 500), hat(2, 450), b(3, 450))));
        assertEquals(List.of(1L), Wildcard.berechtigt(List.of(b(1, 500), hat(2, 450), b(3, 400))));
    }
}
