package de.apollon.domain;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Wertungsschema;
import de.apollon.domain.wertung.Laendervergleich;
import de.apollon.domain.wertung.Laendervergleich.Start;
import de.apollon.domain.wertung.Laendervergleich.Zeile;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 14 M16, 04 Nr. 79. */
class LaendervergleichTest {

    private static final Wertungsschema H = Wertungsschema.HALLE;
    /** WF schickt drei, NI zwei. */
    private static final List<Start> UNGLEICH = List.of(s("WF", 200, 1), s("NI", 280, 5), s("WF", 250, 2), s("NI", 270, 4), s("WF", 260, 3));

    private static Start s(String verband, int ringe, int zaehler) {
        return new Start(verband, new Ergebnis(ringe, zaehler, 0));
    }

    private static String kurz(List<Zeile> z) {
        return String.join(" ", z.stream().map(x -> x.platz() + x.verband() + x.summe().ringe()).toList());
    }

    @Test
    void dieBestenNJeVerbandZaehlen() {
        assertEquals(OptionalInt.of(2), Laendervergleich.vorschlag(UNGLEICH));
        List<Zeile> z = Laendervergleich.berechne(H, UNGLEICH, 2);
        assertEquals("1NI550 2WF510", kurz(z));
        assertEquals(3, z.get(1).schuetzen());
        assertEquals(2, z.get(1).gewertet());
    }

    @Test
    void alleRechnetWieDasAlteApollon() {
        assertEquals("1WF710 2NI550", kurz(Laendervergleich.berechne(H, UNGLEICH, null)));
    }

    @Test
    void zuWenigeSchuetzenStehenOhnePlatzAmEnde() {
        assertEquals("1WF710 nullNI550", kurz(Laendervergleich.berechne(H, UNGLEICH, 3)));
    }

    @Test
    void beiGleicherSummeZaehlerDannGeteilterPlatz() {
        List<Start> starts = Arrays.asList(s("A", 250, 1), s("B", 250, 2), s("C", 250, 1), s("D", 240, 9));
        assertEquals("1B250 2A250 2C250 4D240", kurz(Laendervergleich.berechne(H, starts, 1)));
    }

    @Test
    void ohneSchuetzenUndFalscheZahl() {
        assertEquals(OptionalInt.empty(), Laendervergleich.vorschlag(List.of()));
        assertEquals(List.of(), Laendervergleich.berechne(H, List.of(), 1));
        assertThrows(IllegalArgumentException.class, () -> Laendervergleich.berechne(H, UNGLEICH, 0));
    }
}
