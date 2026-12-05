package de.apollon.domain;

import de.apollon.domain.finale.Finalzettel;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.dbsv.DbsvRegelwerk;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 07 Aufgabe D2: Aufbau des Finalzettels nach dem Matchformat des Regelwerks. */
class FinalzettelTest {

    private final Regelwerksdefinition dsb = Regelwerk.DSB.definition();

    private Finalzettel dsb(String bogen, Wettbewerb w) {
        Matchformat f = dsb.matchformat(dsb.runde("FREILUFT"), bogen, w);
        return Finalzettel.fuer(f, false, w);
    }

    @Test
    void recurveEinzelFuenfSaetzeZuDreiFeldern() {
        Finalzettel z = dsb("RECURVE", Wettbewerb.EINZEL);
        assertEquals("Satz", z.zeilenwort());
        assertEquals(5, z.zeilen());
        assertEquals(3, z.pfeileJeZeile());
        assertTrue(z.satzsystem());
        assertFalse(z.kuerzel());
        assertEquals(1, z.stechenPfeile());
    }

    @Test
    void compoundFuenfPassenZuDreiFeldern() {
        Finalzettel z = dsb("COMPOUND", Wettbewerb.EINZEL);
        assertEquals("Passe", z.zeilenwort());
        assertEquals(5, z.zeilen());
        assertEquals(3, z.pfeileJeZeile());
        assertFalse(z.satzsystem());
    }

    @Test
    void recurveMannschaftVierSaetzeZuSechsFeldernMitKuerzel() {
        Finalzettel z = dsb("RECURVE", Wettbewerb.MANNSCHAFT);
        assertEquals(4, z.zeilen());
        assertEquals(6, z.pfeileJeZeile());
        assertTrue(z.kuerzel());
        assertEquals(3, z.stechenPfeile());
    }

    @Test
    void mixedVierFelder() {
        Finalzettel z = dsb("RECURVE", Wettbewerb.MIXED);
        assertEquals(4, z.pfeileJeZeile());
        assertTrue(z.kuerzel());
        assertEquals(2, z.stechenPfeile());
    }

    @Test
    void dbsvGesamtfinaleVierStaendeZuEinemFeld() {
        Regelwerksdefinition dbsv = Regelwerk.DBSV.definition();
        Matchformat f = dbsv.matchformat(dbsv.runde(DbsvRegelwerk.FELD), DbsvRegelwerk.RC, Wettbewerb.GESAMT);
        Finalzettel z = Finalzettel.fuer(f, false, Wettbewerb.GESAMT);
        assertEquals("Stand", z.zeilenwort());
        assertEquals(4, z.zeilen());
        assertEquals(1, z.pfeileJeZeile());
        assertFalse(z.kuerzel());
    }

    @Test
    void waFeldSechsZieleUndImFinaleVier() {
        assertEquals(6, Finalzettel.fuer(Matchformat.PARCOURS_FELD, false, Wettbewerb.EINZEL).zeilen());
        Finalzettel finale = Finalzettel.fuer(Matchformat.PARCOURS_FELD, true, Wettbewerb.EINZEL);
        assertEquals("Ziel", finale.zeilenwort());
        assertEquals(4, finale.zeilen());
        assertEquals(3, finale.pfeileJeZeile());
        assertEquals(2, Finalzettel.fuer(Matchformat.PARCOURS_3D, true, Wettbewerb.EINZEL).pfeileJeZeile());
    }

    @Test
    void papierBrauchtZweiExemplare() {
        assertEquals(2, Finalzettel.exemplare(true));
        assertEquals(1, Finalzettel.exemplare(false));
    }
}
