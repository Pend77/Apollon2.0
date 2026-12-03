package de.apollon.domain;

import de.apollon.domain.finale.Finalbaum;
import de.apollon.domain.finale.Finalbaum.Ziel;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.model.Bogenart;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FinalbaumTest {

    /** SpO 6.4.3.2.5/6: Compound kumulativ, alle anderen im Satzsystem. */
    @Test
    void formatJeBogen() {
        assertEquals(Matchformat.EINZEL_KUMULATIV, Finalbaum.einzelformat(Bogenart.COMPOUND));
        assertEquals(Matchformat.EINZEL_SATZ, Finalbaum.einzelformat(Bogenart.BLANKBOGEN));
    }

    /** Finalisten nach Finalplatz, die übrigen nach Qualifikation. Viertelfinal-Verlierer teilen sich Platz 5. */
    @Test
    void endplatzierungAusFinaleUndQuali() {
        java.util.List<de.apollon.domain.wertung.Platzierung> quali = new java.util.ArrayList<>();
        String[] ids = {"a", "b", "c", "d", "e"};
        for (int i = 0; i < ids.length; i++) {
            quali.add(new de.apollon.domain.wertung.Platzierung(
                    de.apollon.domain.wertung.Wertungseintrag.von(ids[i], new de.apollon.domain.model.Ergebnis(300 - i, 0, 0)),
                    i + 1, i + 1, false, ""));
        }
        var z = de.apollon.domain.finale.Endplatzierung.zusammenfuehren(quali,
                java.util.Map.of("a", 2, "b", 1, "c", 3, "d", 4));
        assertEquals(java.util.List.of("b", "a", "c", "d", "e"), z.stream().map(x -> x.quali().eintrag().id()).toList());
        assertEquals(5, z.get(4).platz());
        assertEquals(false, z.get(4).ausFinale());
    }

    /** 04_Offene_Fragen Nr. 14: Viertelfinal-Verlierer bekommen Platz 5 bis 8 nach ihrer Setzposition aus der Quali. */
    @Test
    void verliererEinerRundeNachQualiAufgeloest() {
        java.util.List<de.apollon.domain.wertung.Platzierung> quali = new java.util.ArrayList<>();
        String[] ids = {"a", "b", "c", "d", "e", "f", "g", "h", "i"};
        for (int i = 0; i < ids.length; i++) {
            quali.add(new de.apollon.domain.wertung.Platzierung(
                    de.apollon.domain.wertung.Wertungseintrag.von(ids[i], new de.apollon.domain.model.Ergebnis(300 - i, 0, 0)),
                    i + 1, i + 1, false, ""));
        }
        var finale = new java.util.HashMap<String, Integer>();
        finale.put("e", 1); finale.put("b", 2); finale.put("c", 3); finale.put("h", 4);
        finale.put("g", 5); finale.put("a", 5); finale.put("f", 5); finale.put("d", 5);
        var z = de.apollon.domain.finale.Endplatzierung.zusammenfuehren(quali, finale);
        assertEquals(java.util.List.of("e", "b", "c", "h", "a", "d", "f", "g", "i"),
                z.stream().map(x -> x.quali().eintrag().id()).toList());
        assertEquals(java.util.List.of(1, 2, 3, 4, 5, 6, 7, 8, 9), z.stream().map(x -> x.platz()).toList());
    }

    @Test
    void pfeileJePasse() {
        assertEquals(3, de.apollon.domain.model.Turniertyp.HALLE.pfeileProPasse());
        assertEquals(6, de.apollon.domain.model.Turniertyp.FREILUFT.pfeileProPasse());
        assertEquals(2, de.apollon.domain.model.Turniertyp.DREI_D.pfeileProPasse());
    }

    @Test
    void achterFeld() {
        assertEquals(3, Finalbaum.runden(8));
        assertEquals(4, Finalbaum.matches(8, 1));
        assertEquals("Viertelfinale", Finalbaum.rundenname(8, 1));
        assertEquals("Finale", Finalbaum.rundenname(8, 3));
        assertEquals(new Ziel(2, 1, Seite.A), Finalbaum.sieger(8, 1, 1));
        assertEquals(new Ziel(2, 2, Seite.B), Finalbaum.sieger(8, 1, 4));
        assertNull(Finalbaum.sieger(8, 3, 1));
        assertEquals(new Ziel(0, 1, Seite.B), Finalbaum.verlierer(8, 2, 2));
        assertNull(Finalbaum.verlierer(8, 1, 2));
        assertEquals(5, Finalbaum.platzVerlierer(8, 1));
        assertEquals(2, Finalbaum.platzVerlierer(8, 3));
        assertEquals(4, Finalbaum.platzVerlierer(8, 0));
    }
}
