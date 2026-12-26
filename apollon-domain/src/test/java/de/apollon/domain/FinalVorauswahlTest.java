package de.apollon.domain;

import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Finalregel;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.regelwerk.dbsv.DbsvRegelwerk;
import de.apollon.domain.regelwerk.wa.WaRegelwerk;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Vorauswahl der Finalklassen in Wizard 1 (11 L2). Vorgabe des Anwenders, keine Regel einer Sportordnung:
 * Recurve und Compound Herren 16, Damen 8, alle anderen Klassen ohne Finale.
 */
class FinalVorauswahlTest {

    /** Klassen mit Finale und ihre Größe, Schlüssel "bogenklasse altersgruppe geschlecht". */
    private static Map<String, Integer> mitFinale(Regelwerksdefinition r, Runde runde) {
        Map<String, Integer> m = new TreeMap<>();
        for (var k : r.katalog(runde, null)) {
            int g = r.finalgroesseVorschlag(runde, k.kennung());
            if (g > 0) m.put(k.kennung().bogenklasse() + " " + k.kennung().altersgruppe() + " " + k.kennung().geschlecht(), g);
        }
        return m;
    }

    @Test
    void dsbHalleUndFreiluftNurVierKlassen() {
        var dsb = Regelwerk.DSB.definition();
        for (String s : new String[]{"HALLE", "FREILUFT"}) {
            Runde runde = dsb.runde(s);
            assertEquals(Map.of("COMPOUND HERREN MAENNLICH", 16, "COMPOUND HERREN WEIBLICH", 8,
                    "RECURVE HERREN MAENNLICH", 16, "RECURVE HERREN WEIBLICH", 8), mitFinale(dsb, runde), s);
            assertEquals(0, dsb.finalgroesseVorschlag(runde, new Klassenkennung("RECURVE", "MASTER", Geschlecht.MAENNLICH)));
            assertEquals(0, dsb.finalgroesseVorschlag(runde, new Klassenkennung("RECURVE", "JUNIOREN", Geschlecht.WEIBLICH)));
            assertEquals(0, dsb.finalgroesseVorschlag(runde, new Klassenkennung("BLANKBOGEN", "HERREN", Geschlecht.MAENNLICH)));
        }
    }

    @Test
    void waUndDbsvAufDerScheibeEbenso() {
        var wa = Regelwerk.WA.definition();
        for (Runde runde : wa.runden()) {
            var f = wa.finale(runde, Wettbewerb.EINZEL);
            if (f.isEmpty() || f.get().art() != Finalregel.Art.SETZLISTE) continue;
            assertEquals(Map.of("COMPOUND ALLGEMEIN MAENNLICH", 16, "COMPOUND ALLGEMEIN WEIBLICH", 8,
                    "RECURVE ALLGEMEIN MAENNLICH", 16, "RECURVE ALLGEMEIN WEIBLICH", 8), mitFinale(wa, runde), runde.schluessel());
        }
        var dbsv = Regelwerk.DBSV.definition();
        for (String s : new String[]{DbsvRegelwerk.R144, DbsvRegelwerk.HALLE_18}) {
            assertEquals(Map.of("CU ALLGEMEIN MAENNLICH", 16, "CU ALLGEMEIN WEIBLICH", 8,
                    "RC ALLGEMEIN MAENNLICH", 16, "RC ALLGEMEIN WEIBLICH", 8), mitFinale(dbsv, dbsv.runde(s)), s);
        }
    }

    @Test
    void waFeldNimmtDieKleinsteErlaubteGroesse() {
        var wa = Regelwerk.WA.definition();
        Runde feld = wa.runde(WaRegelwerk.FELD);
        assertTrue(wa.finale(feld, Wettbewerb.EINZEL).orElseThrow().groessen().stream().noneMatch(g -> g == 8));
        assertEquals(16, wa.finalgroesseVorschlag(feld, new Klassenkennung(WaRegelwerk.RECURVE, WaRegelwerk.ALLGEMEIN, Geschlecht.WEIBLICH)));
        assertEquals(16, wa.finalgroesseVorschlag(feld, new Klassenkennung(WaRegelwerk.COMPOUND, WaRegelwerk.ALLGEMEIN, Geschlecht.MAENNLICH)));
        assertEquals(0, wa.finalgroesseVorschlag(feld, new Klassenkennung(WaRegelwerk.BAREBOW, WaRegelwerk.ALLGEMEIN, Geschlecht.MAENNLICH)));
    }

    @Test
    void dbsvParcoursUnveraendert() {
        var dbsv = Regelwerk.DBSV.definition();
        Runde feld = dbsv.runde(DbsvRegelwerk.FELD);
        int vorschlag = dbsv.finale(feld, Wettbewerb.EINZEL).orElseThrow().vorschlag();
        for (var k : dbsv.katalog(feld, null)) {
            assertEquals(vorschlag, dbsv.finalgroesseVorschlag(feld, k.kennung()), k.name());
        }
    }

    @Test
    void ohneFinaleImmerNull() {
        var dsb = Regelwerk.DSB.definition();
        Runde feld = dsb.runde("FELD");
        assertEquals(0, dsb.finalgroesseVorschlag(feld, new Klassenkennung("RECURVE", "HERREN", Geschlecht.MAENNLICH)));
        var ifaa = Regelwerk.IFAA.definition();
        Runde r = ifaa.runden().get(0);
        for (var k : ifaa.katalog(r, null)) assertEquals(0, ifaa.finalgroesseVorschlag(r, k.kennung()));
    }
}
