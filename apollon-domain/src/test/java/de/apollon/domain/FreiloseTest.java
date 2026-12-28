package de.apollon.domain;

import de.apollon.domain.finale.Finalbaum;
import de.apollon.domain.finale.Freilose;
import de.apollon.domain.finale.Freilose.Besetzung;
import de.apollon.domain.finale.Freilose.Erste;
import de.apollon.domain.finale.Freilose.Matchplatz;
import de.apollon.domain.finale.Matchstatus;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static de.apollon.domain.finale.Freilose.Besetzung.ENTFAELLT;
import static de.apollon.domain.finale.Freilose.Besetzung.FREILOS_A;
import static de.apollon.domain.finale.Freilose.Besetzung.FREILOS_B;
import static de.apollon.domain.finale.Freilose.Besetzung.SPIEL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Freilose in jeder Runde, auf jeder Seite und um Platz 3 (World Archery Book 2, 4.5.1.2). */
class FreiloseTest {

    private static List<Besetzung> runde(Map<Matchplatz, Besetzung> f, int groesse, int runde) {
        return IntStream.rangeClosed(1, Finalbaum.matches(groesse, runde)).mapToObj(n -> f.get(new Matchplatz(runde, n))).toList();
    }

    @Test
    void viererfeld() {
        var vier = Freilose.berechne(4, 4);
        assertEquals(4, vier.size());
        vier.values().forEach(b -> assertEquals(SPIEL, b));

        var drei = Freilose.berechne(4, 3);
        assertEquals(List.of(FREILOS_A, SPIEL), runde(drei, 4, 1));
        assertEquals(List.of(SPIEL), runde(drei, 4, 2));
        // Nur das zweite Halbfinale hat einen Verlierer, er steht auf Seite B
        assertEquals(List.of(FREILOS_B), runde(drei, 4, 0));

        var zwei = Freilose.berechne(4, 2);
        assertEquals(List.of(SPIEL), runde(zwei, 4, 2));
        assertEquals(List.of(ENTFAELLT), runde(zwei, 4, 0));
    }

    @Test
    void achterfeld() {
        var drei = Freilose.berechne(8, 3);
        assertEquals(List.of(FREILOS_A, ENTFAELLT, FREILOS_A, FREILOS_A), runde(drei, 8, 1));
        assertEquals(List.of(FREILOS_A, SPIEL), runde(drei, 8, 2));
        assertEquals(List.of(FREILOS_B), runde(drei, 8, 0));

        for (int n = 4; n <= 8; n++) {
            var f = Freilose.berechne(8, n);
            assertEquals(List.of(SPIEL, SPIEL), runde(f, 8, 2), n + " Schützen");
            assertEquals(List.of(SPIEL), runde(f, 8, 0), n + " Schützen");
        }
    }

    @Test
    void fuenfImSechzehnerfeld() {
        var f = Freilose.berechne(16, 5);
        assertEquals(List.of(FREILOS_A, ENTFAELLT, FREILOS_A, FREILOS_A, FREILOS_A, ENTFAELLT, ENTFAELLT, FREILOS_A), runde(f, 16, 1));
        assertEquals(List.of(FREILOS_A, SPIEL, FREILOS_A, FREILOS_B), runde(f, 16, 2));
        assertEquals(List.of(SPIEL, SPIEL), runde(f, 16, 3));
        assertEquals(List.of(SPIEL), runde(f, 16, 0));
    }

    /** Fehlt auf Seite A jemand, gilt dasselbe spiegelbildlich. */
    @Test
    void seiteASpiegelbildlich() {
        var f = Freilose.berechne(4, List.of(new Erste(true, true), new Erste(false, true)));
        assertEquals(FREILOS_B, f.get(new Matchplatz(1, 2)));
        assertEquals(FREILOS_A, f.get(new Matchplatz(0, 1)));
        assertEquals(SPIEL, f.get(new Matchplatz(2, 1)));
    }

    /** Ein Baum für 2 hat kein Match um Platz 3, die Zahl der Matches muss zur Größe passen. */
    @Test
    void randfaelle() {
        assertEquals(1, Freilose.berechne(2, List.of(new Erste(true, true))).size());
        assertThrows(IllegalArgumentException.class, () -> Freilose.berechne(8, List.of(new Erste(true, true))));
    }

    /** Der Dritte ohne Gegner ist erst amtlich, wenn sein Halbfinale es ist. */
    @Test
    void statusRichtetSichNachDerHerkunft() {
        assertEquals(Matchstatus.OFFEN, Matchstatus.freilos(Matchstatus.LAEUFT, false));
        assertEquals(Matchstatus.VORLAEUFIG, Matchstatus.freilos(Matchstatus.VORLAEUFIG, true));
        assertEquals(Matchstatus.VORLAEUFIG, Matchstatus.freilos(Matchstatus.ZETTEL_ERFASST, true));
        assertEquals(Matchstatus.VORLAEUFIG, Matchstatus.freilos(Matchstatus.BEANSTANDET, true));
        assertEquals(Matchstatus.AMTLICH, Matchstatus.freilos(Matchstatus.AMTLICH, true));
        assertEquals(Matchstatus.AMTLICH, Matchstatus.freilos(null, true));
    }
}
