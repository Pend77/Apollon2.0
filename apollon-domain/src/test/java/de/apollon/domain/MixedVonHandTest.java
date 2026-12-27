package de.apollon.domain;

import de.apollon.domain.mannschaft.Mixedbildung;
import de.apollon.domain.mannschaft.Mixedbildung.Partner;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mixed-Teams von Hand: SpO 6.5.3.3.2, 07 H1 und 04 Nr. 71. */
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
    void vereinBogenUndAltersklasse() {
        assertEquals(List.of("Anna und Ben schießen nicht für denselben Verein."), mit(new Partner("Ben", "2", "RECURVE|HERREN", false)));
        assertEquals(1, mit(new Partner("Ben", null, "RECURVE|HERREN", false)).size());
        assertEquals(List.of("Anna und Ben brauchen dieselbe Bogenart und Altersklasse."), mit(new Partner("Ben", "1", "COMPOUND|HERREN", false)));
        assertEquals(1, mit(new Partner("Ben", "1", "RECURVE|MASTER", false)).size());
    }
}
