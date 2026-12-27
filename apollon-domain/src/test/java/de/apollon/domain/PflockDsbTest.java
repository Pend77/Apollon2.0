package de.apollon.domain;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.planung.Startplatz;
import de.apollon.domain.planung.Umgruppierung;
import de.apollon.domain.planung.Umgruppierung.Eintrag;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Pflock;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** Pflöcke beim DSB nach SpO 6.6.1.1, 6.7.1.1 und 6.7.1.2 (14 M6). */
class PflockDsbTest {

    private final Regelwerksdefinition dsb = Regelwerk.DSB.definition();

    private Optional<Pflock> pflock(String runde, String bogen, String alter) {
        return dsb.pflock(dsb.runde(runde), new Klassenkennung(bogen, alter, Geschlecht.MAENNLICH));
    }

    private String einheit(String runde, String bogen, String alter) {
        return dsb.einheit(dsb.runde(runde), new Klassenkennung(bogen, alter, Geschlecht.MAENNLICH), false, null);
    }

    @Test
    void feld() {
        assertEquals(Optional.of(Pflock.GELB), pflock("FELD", "RECURVE", "SCHUELER_A"));
        assertEquals(Optional.of(Pflock.GELB), pflock("FELD", "BLANKBOGEN", "JUGEND"));
        assertEquals(Optional.of(Pflock.BLAU), pflock("FELD", "RECURVE", "JUGEND"));
        assertEquals(Optional.of(Pflock.BLAU), pflock("FELD", "COMPOUND", "JUGEND"));
        for (String alter : List.of("HERREN", "MASTER", "SENIOREN", "JUNIOREN")) {
            assertEquals(Optional.of(Pflock.BLAU), pflock("FELD", "BLANKBOGEN", alter));
            assertEquals(Optional.of(Pflock.ROT), pflock("FELD", "RECURVE", alter));
            assertEquals(Optional.of(Pflock.ROT), pflock("FELD", "COMPOUND", alter));
        }
    }

    /** 04 Nr. 68: Was die Tabelle nicht nennt, bekommt keinen Pflock und bleibt eine eigene Gruppe. */
    @Test
    void feldOhneAngabe() {
        assertEquals(Optional.empty(), pflock("FELD", "BLANKBOGEN", "SCHUELER_A"));
        assertEquals(Optional.empty(), pflock("FELD", "COMPOUND", "SCHUELER_A"));
        for (String bogen : List.of("RECURVE", "COMPOUND", "BLANKBOGEN")) {
            assertEquals(Optional.empty(), pflock("FELD", bogen, "SCHUELER_B"));
            assertEquals(Optional.empty(), pflock("FELD", bogen, "SCHUELER_C"));
        }
        assertNotEquals(einheit("FELD", "RECURVE", "SCHUELER_B"), einheit("FELD", "RECURVE", "SCHUELER_A"));
        assertEquals(List.of(Pflock.GELB, Pflock.BLAU, Pflock.ROT), dsb.pflockWahl(dsb.runde("FELD")));
    }

    @Test
    void dreiD() {
        for (String alter : List.of("HERREN", "JUGEND", "SCHUELER_B")) {
            assertEquals(Optional.of(Pflock.BLAU), pflock("DREI_D", "BLANKBOGEN", alter));
            assertEquals(Optional.of(Pflock.BLAU), pflock("DREI_D", "LANGBOGEN", alter));
            assertEquals(Optional.of(Pflock.BLAU), pflock("DREI_D", "TRADITIONELL", alter));
            assertEquals(Optional.of(Pflock.ROT), pflock("DREI_D", "RECURVE", alter));
            assertEquals(Optional.of(Pflock.ROT), pflock("DREI_D", "COMPOUND", alter));
        }
        assertEquals(List.of(), dsb.pflockWahl(dsb.runde("DREI_D")));
    }

    @Test
    void gleicherPflockGleicheGruppe() {
        assertEquals(einheit("FELD", "RECURVE", "HERREN"), einheit("FELD", "COMPOUND", "MASTER"));
        assertNotEquals(einheit("FELD", "RECURVE", "HERREN"), einheit("FELD", "BLANKBOGEN", "HERREN"));
        assertEquals(Optional.empty(), pflock("HALLE", "RECURVE", "HERREN"));
    }

    /** Zweiter Tag: Volle Gruppen je Klasse, wer übrig bleibt, schießt mit Schützen vom selben Pflock. */
    @Test
    void umgruppierenFuelltMitGleichemPflock() {
        Map<String, Startplatz> p = Umgruppierung.nachErgebnis(List.of(
                new Eintrag("r1", "ROT", "RC", new Ergebnis(300, 0, 0)),
                new Eintrag("r2", "ROT", "RC", new Ergebnis(290, 0, 0)),
                new Eintrag("r3", "ROT", "RC", new Ergebnis(280, 0, 0)),
                new Eintrag("b1", "BLAU", "BB", new Ergebnis(250, 0, 0)),
                new Eintrag("c1", "ROT", "CU", new Ergebnis(340, 0, 0))), 2, 1);
        assertEquals(new Startplatz(1, 'A'), p.get("r1"));
        assertEquals(new Startplatz(1, 'B'), p.get("r2"));
        assertEquals(new Startplatz(2, 'A'), p.get("r3"));
        assertEquals(new Startplatz(2, 'B'), p.get("c1"));
        assertEquals(new Startplatz(3, 'A'), p.get("b1"));
    }
}
