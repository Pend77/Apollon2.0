package de.apollon.domain;

import de.apollon.domain.mannschaft.Mixedbildung;
import de.apollon.domain.mannschaft.Mixedbildung.Partner;
import de.apollon.domain.regelwerk.Regelwerk;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mixed-Teams auf Antrag: SpO 6.5.3.3.2, 04 Nr. 71 und 89. */
class MixedVonHandTest {

    private static final Partner FRAU = new Partner("Anna", "1", "RECURVE|HERREN", true);

    private static List<String> mit(Partner p) {
        return Mixedbildung.pruefe(List.of(FRAU, p));
    }

    @Test
    void frauUndMannDesselbenVereins() {
        assertTrue(mit(new Partner("Ben", "1", "RECURVE|HERREN", false)).isEmpty());
        assertEquals(1, mit(new Partner("Berta", "1", "RECURVE|HERREN", true)).size());
        assertEquals(1, Mixedbildung.pruefe(List.of(FRAU)).size());
    }

    @Test
    void bogenUndAltersklasseAberNichtDerVerein() {
        assertTrue(mit(new Partner("Ben", "2", "RECURVE|HERREN", false)).isEmpty());
        assertTrue(mit(new Partner("Ben", null, "RECURVE|HERREN", false)).isEmpty());
        assertEquals(List.of("Anna und Ben brauchen dieselbe Bogenart und Altersklasse."), mit(new Partner("Ben", "1", "COMPOUND|HERREN", false)));
        assertEquals(1, mit(new Partner("Ben", "1", "RECURVE|MASTER", false)).size());
        assertEquals(1, mit(new Partner("Ben", "2", "RECURVE|MASTER", false)).size());
    }

    /** SpO 0.7.2.2: Hinweis nur bei einer Meisterschaft nach DSB, gesperrt wird nichts. */
    @Test
    void hinweisBeiMeisterschaftNachDsb() {
        List<Partner> zwei = List.of(FRAU, new Partner("Ben", "2", "RECURVE|HERREN", false));
        assertTrue(Mixedbildung.hinweis(zwei, Regelwerk.DSB, true).orElseThrow().contains("SpO 0.7.2.2"));
        assertTrue(Mixedbildung.hinweis(List.of(FRAU, new Partner("Ben", null, "RECURVE|HERREN", false)), Regelwerk.DSB, true).isPresent());
        assertTrue(Mixedbildung.hinweis(zwei, Regelwerk.DSB, false).isEmpty());
        assertTrue(Mixedbildung.hinweis(zwei, Regelwerk.WA, true).isEmpty());
        assertTrue(Mixedbildung.hinweis(List.of(FRAU, new Partner("Ben", "1", "RECURVE|HERREN", false)), Regelwerk.DSB, true).isEmpty());
    }

    @Test
    void vereineNebeneinander() {
        assertEquals("SV Nord / SV Süd", Mixedbildung.vereine(Arrays.asList("SV Nord", "SV Süd")));
        assertEquals("SV Nord", Mixedbildung.vereine(Arrays.asList("SV Nord", "SV Nord")));
        assertEquals("SV Süd", Mixedbildung.vereine(Arrays.asList(null, "SV Süd")));
        assertNull(Mixedbildung.vereine(Arrays.asList(null, null)));
    }
}
