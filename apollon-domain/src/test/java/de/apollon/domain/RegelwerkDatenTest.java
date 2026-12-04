package de.apollon.domain;

import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 07 Aufgabe B2: Runden, Bogenklassen und Altersgruppen als Daten des Regelwerks. */
class RegelwerkDatenTest {

    private final Regelwerksdefinition dsb = Regelwerk.DSB.definition();

    @Test
    void bogenAusTextWieBisherImImport() {
        assertEquals("RECURVE", schluessel("Recurve"));
        assertEquals("RECURVE", schluessel("rc"));
        assertEquals("COMPOUND", schluessel("C"));
        assertEquals("BLANKBOGEN", schluessel("blank"));
        assertEquals("LANGBOGEN", schluessel("Langbogen"));
        assertEquals("TRADITIONELL", schluessel("trad"));
        assertEquals("RECURVE", schluessel("RECURVE"));
        assertTrue(dsb.bogenklasseAusText("Armbrust").isEmpty());
        assertTrue(dsb.bogenklasseAusText(" ").isEmpty());
    }

    @Test
    void rundeUeberSchluessel() {
        Runde r = dsb.runde("FREILUFT");
        assertEquals(Turniertyp.FREILUFT, r.grundform());
        assertThrows(IllegalArgumentException.class, () -> dsb.runde("QUATSCH"));
    }

    @Test
    void ersteAltersgruppeIstDieAllgemeineKlasse() {
        assertEquals("HERREN", dsb.altersgruppen().get(0).schluessel());
    }

    private String schluessel(String text) {
        Optional<de.apollon.domain.regelwerk.Bogenklasse> b = dsb.bogenklasseAusText(text);
        return b.orElseThrow().schluessel();
    }
}
