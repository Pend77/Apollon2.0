package de.apollon.domain;

import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.domain.protokoll.Begruendungspflicht;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.zettel.Aushangfrist;
import de.apollon.domain.zettel.Ergebnisstatus;
import de.apollon.domain.zettel.Zettelregel;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Papierzettel führt (07_Neue_Anforderungen D1, 04_Offene_Fragen Nr. 37 und 39). */
class ZettelTest {

    private static Runde runde(Regelwerksdefinition r, boolean parcours) {
        return r.runden().stream().filter(x -> x.parcours() == parcours).findFirst().orElseThrow();
    }

    /** WA Book 3, 12.4.1: niedrigere Zettelsumme gilt, höhere wird auf die Pfeilsumme berichtigt. */
    @Test
    void zettelregelWorldArchery() {
        Regelwerksdefinition wa = Regelwerk.WA.definition();
        Zettelregel r = wa.zettelregel(runde(wa, false));
        assertEquals(280, r.summe(280, 285));
        assertEquals(285, r.summe(290, 285));
    }

    /** DBSV WKO 1.6.7: Bei Unstimmigkeit gilt das niedrigere Gesamtergebnis. */
    @Test
    void zettelregelDbsv() {
        Regelwerksdefinition dbsv = Regelwerk.DBSV.definition();
        assertEquals(285, dbsv.zettelregel(runde(dbsv, false)).summe(290, 285));
        assertEquals(280, dbsv.zettelregel(runde(dbsv, true)).summe(280, 285));
    }

    /** DSB SpO 6.3.6.7.2: Additionsfehler wird berichtigt. Feld und 3D (6.6.7.5): das niedrigste Ergebnis. */
    @Test
    void zettelregelDsb() {
        Regelwerksdefinition dsb = Regelwerk.DSB.definition();
        Zettelregel halle = dsb.zettelregel(runde(dsb, false));
        assertEquals(285, halle.summe(280, 285));
        assertEquals(285, halle.summe(290, 285));
        assertEquals(280, dsb.zettelregel(runde(dsb, true)).summe(280, 285));
    }

    /** Ohne eingetippte Pfeile des Zettels gilt die Summe auf dem Zettel. */
    @Test
    void ohnePfeileGiltDieZettelsumme() {
        assertEquals(283, Zettelregel.PFEILSUMME.summe(283, null));
        assertEquals(283, Zettelregel.NIEDRIGERE_SUMME.summe(283, null));
    }

    /** Amtlich nur mit Zettel und beiden Unterschriften (04 Nr. 37). */
    @Test
    void status() {
        assertEquals(Ergebnisstatus.VORLAEUFIG, Ergebnisstatus.ermittle(false, true, true, false));
        assertEquals(Ergebnisstatus.ZETTEL_ERFASST, Ergebnisstatus.ermittle(true, true, false, false));
        assertEquals(Ergebnisstatus.ZETTEL_ERFASST, Ergebnisstatus.ermittle(true, false, true, false));
        assertEquals(Ergebnisstatus.AMTLICH, Ergebnisstatus.ermittle(true, true, true, false));
        assertEquals(Ergebnisstatus.BEANSTANDET, Ergebnisstatus.ermittle(true, true, true, true));
        assertTrue(Ergebnisstatus.BEANSTANDET.entschieden());
        assertFalse(Ergebnisstatus.ZETTEL_ERFASST.entschieden());
    }

    /** Frist je Regelwerk: DSB 6.3.6.1.7, WA Book 2 3.12.3.1, DBSV WKO 1.10.4, DFBV 9.6. */
    @Test
    void aushangfristJeRegelwerk() {
        assertEquals(Duration.ofMinutes(20), Regelwerk.DSB.definition().aushangfrist());
        assertEquals(Duration.ofMinutes(5), Regelwerk.WA.definition().aushangfrist());
        assertEquals(Duration.ofMinutes(15), Regelwerk.DBSV.definition().aushangfrist());
        assertEquals(Duration.ofMinutes(60), Regelwerk.IFAA.definition().aushangfrist());
    }

    /**
     * Stechen, Los, Finalgröße und Finale fallen nach dem amtlichen Aushang. Ihre Änderung braucht erst eine Begründung,
     * wenn danach eine Liste aushing (04 Nr. 34). Ergebnisse der Qualifikation wie bisher ab dem ersten Aushang.
     */
    @Test
    void entscheidungNachDerQualifikationZaehltErstAbSpaeteremAushang() {
        LocalDateTime aushang = LocalDateTime.of(2026, 12, 5, 14, 15);
        assertFalse(Begruendungspflicht.ausgehaengt(Aenderungsart.FINALE, aushang.plusMinutes(30), List.of(aushang)));
        assertTrue(Begruendungspflicht.ausgehaengt(Aenderungsart.FINALE, aushang.minusMinutes(5), List.of(aushang)));
        assertTrue(Begruendungspflicht.ausgehaengt(Aenderungsart.ERGEBNIS, aushang.plusMinutes(30), List.of(aushang)));
        assertFalse(Begruendungspflicht.ausgehaengt(Aenderungsart.STECHEN, null, List.of()));
    }

    /** Erst alle amtlich, dann Aushang, dann Ablauf der Frist (04 Nr. 39). */
    @Test
    void stechenUndFinaleErstNachDerFrist() {
        LocalDateTime aushang = LocalDateTime.of(2026, 12, 5, 14, 15);
        Duration frist = Duration.ofMinutes(20);
        assertEquals("Noch nicht alle Ergebnisse sind amtlich. Es fehlen erfasste und unterschriebene Zettel von "
                        + "Scheibe 3, Scheibe 5 und Scheibe 7.",
                Aushangfrist.sperre(List.of("Scheibe 3", "Scheibe 5", "Scheibe 7"), true, aushang, frist, aushang).orElseThrow());
        assertTrue(Aushangfrist.sperre(List.of(), false, null, frist, aushang).orElseThrow()
                .startsWith("Bitte erst die amtliche Ergebnisliste aushängen. Danach können 20 Minuten lang"));
        assertEquals("Einsprüche sind noch bis 14:35 Uhr möglich. Danach geht es weiter.",
                Aushangfrist.sperre(List.of(), true, aushang, frist, aushang.plusMinutes(19)).orElseThrow());
        assertTrue(Aushangfrist.sperre(List.of(), true, aushang, frist, aushang.plusMinutes(20)).isEmpty());
        // Frist 0: der Aushang allein reicht
        assertTrue(Aushangfrist.sperre(List.of(), true, aushang, Duration.ZERO, aushang).isEmpty());
    }
}
