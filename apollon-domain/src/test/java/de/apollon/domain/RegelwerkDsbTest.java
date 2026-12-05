package de.apollon.domain;

import de.apollon.domain.klassen.KlassenKatalog;
import de.apollon.domain.klassen.Klassenermittlung;
import de.apollon.domain.klassen.Klassenschluessel;
import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe;
import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Klassenvorschlag;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.regelwerk.dsb.DsbRegelwerk;
import de.apollon.domain.wertung.Rangliste;
import de.apollon.domain.wertung.Wertungseintrag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 07 Aufgabe B1: DsbRegelwerk liefert genau das, was die DSB-Klassen bisher geliefert haben. */
class RegelwerkDsbTest {

    private final Regelwerksdefinition dsb = Regelwerk.DSB.definition();

    @Test
    void katalogWieKlassenKatalogStandard() {
        for (Turniertyp typ : Turniertyp.values()) {
            Runde r = DsbRegelwerk.runde(typ);
            for (boolean meisterschaft : new boolean[]{false, true}) {
                List<Klassenkennung> erwartet = KlassenKatalog.standard(typ, meisterschaft).stream()
                        .map(DsbRegelwerk::kennung).toList();
                List<Klassenkennung> neu = dsb.katalog(r, meisterschaft ? Ebene.KREIS : null).stream()
                        .map(k -> k.kennung()).toList();
                assertEquals(erwartet, neu, typ + " Meisterschaft " + meisterschaft);
            }
            KlassenKatalog.standard(typ).forEach(k -> {
                var w = dsb.klasse(r, DsbRegelwerk.kennung(k));
                assertEquals(k.bezeichnung(), w.name());
                assertEquals(k.spoZiffer(typ).orElse(null), w.nummer());
            });
        }
    }

    @Test
    void rundenWieTurniertypen() {
        assertEquals(Turniertyp.values().length, dsb.runden().size());
        for (Turniertyp typ : Turniertyp.values()) {
            Runde r = dsb.runde(typ.name());
            assertEquals(typ.pfeileProDistanz(), r.pfeileProDistanz());
            assertEquals(typ.maxDistanzen(), r.maxDistanzen());
            assertEquals(typ.finaleMoeglich(), r.finaleMoeglich());
            assertEquals(typ.maxSchuetzenProScheibe(), r.gruppeMax());
            assertEquals(typ, r.grundform());
        }
    }

    @Test
    void klassenvorschlagWieKlassenermittlung() {
        Runde halle = DsbRegelwerk.runde(Turniertyp.HALLE);
        Set<Klassenkennung> angeboten = Set.of(new Klassenkennung("RECURVE", "HERREN", Geschlecht.MAENNLICH));
        // Jugend ist nicht angeboten: nächsthöher Junioren auch nicht, also Herren (SpO 0.7.1.1)
        Klassenvorschlag v = dsb.klassenvorschlag(halle, "RECURVE", Geschlecht.MAENNLICH, LocalDate.of(2010, 5, 1),
                LocalDate.of(2026, 12, 4), false, null, angeboten);
        assertEquals("JUGEND", v.ermittelt().altersgruppe());
        assertEquals("HERREN", v.klasse().orElseThrow().altersgruppe());
        assertTrue(v.ausgewichen());
        assertEquals(Klassenermittlung.altersklasse(Klassenermittlung.alterImSportjahr(LocalDate.of(2010, 5, 1), 2027)).name(),
                dsb.altersgruppe(LocalDate.of(2010, 5, 1), LocalDate.of(2026, 12, 4), true).schluessel());
    }

    @Test
    void rundenvorgabeUndAuflagenWieWettkampfvorgabe() {
        for (Turniertyp typ : Turniertyp.values()) {
            Runde r = DsbRegelwerk.runde(typ);
            for (Bogenart b : Bogenart.values()) {
                if (!b.angeboten(typ)) continue;
                for (Altersklasse ak : Altersklasse.values()) {
                    Klassenkennung k = DsbRegelwerk.kennung(new Klassenschluessel(b, ak, Geschlecht.MAENNLICH));
                    assertEquals(Rundenvorgabe.fuer(typ, 2, b, ak, true, null), dsb.rundenvorgabe(r, 2, k, true, null));
                    if (typ == Turniertyp.HALLE || typ == Turniertyp.FREILUFT) {
                        assertEquals(Wettkampfvorgabe.wahl(typ, b, ak, false), dsb.auflagen(r, k, false));
                    } else {
                        assertTrue(dsb.auflagen(r, k, false).isEmpty());
                    }
                }
            }
        }
    }

    @Test
    void gleichstandsregelWieWertungsschema() {
        Random z = new Random(7);
        for (Turniertyp typ : Turniertyp.values()) {
            Gleichstandsregel g = dsb.gleichstand(DsbRegelwerk.runde(typ));
            assertEquals(typ.schema().zaehler1(), g.bezeichnung(1));
            assertEquals(typ.schema().zaehler2(), g.bezeichnung(2));
            List<Wertungseintrag> eintraege = new ArrayList<>();
            for (int i = 0; i < 300; i++) {
                Ergebnis a = new Ergebnis(z.nextInt(5), z.nextInt(3), z.nextInt(3));
                Ergebnis b = new Ergebnis(z.nextInt(5), z.nextInt(3), z.nextInt(3));
                assertEquals(Integer.signum(typ.schema().vergleiche(a, b)), Integer.signum(g.vergleiche(a, b)));
                eintraege.add(new Wertungseintrag("t" + i, a, z.nextInt(3), z.nextInt(3)));
            }
            assertEquals(Rangliste.berechne(typ.schema(), eintraege), Rangliste.berechne(g, eintraege));
        }
    }
}
