package de.apollon.domain;

import de.apollon.domain.ablauf.Ablaufleiste;
import de.apollon.domain.ablauf.Ablaufleiste.Ampel;
import de.apollon.domain.ablauf.Ablaufleiste.Fortschritt;
import de.apollon.domain.ablauf.Station;
import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.model.Turniertyp;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AblaufTest {

    @Test
    void neuesTurnierSchlaegtTeilnehmerVor() {
        Ablaufleiste a = Ablaufleiste.berechne(Turniertyp.HALLE, true,
                Map.of(Station.TURNIER_ANLEGEN, Fortschritt.ERLEDIGT));
        assertEquals(8, a.stationen().size());
        assertEquals(Ampel.GRUEN, a.stationen().get(0).ampel());
        assertEquals(Ampel.GRAU, a.stationen().get(1).ampel());
        assertEquals(Station.TEILNEHMER, a.naechste().orElseThrow());
    }

    @Test
    void finaleWirdOhneFinaleAusgeblendet() {
        Ablaufleiste a = Ablaufleiste.berechne(Turniertyp.HALLE, false, Map.of());
        assertEquals(7, a.stationen().size());
        assertTrue(a.stationen().stream().noneMatch(e -> e.station() == Station.FINALE));
    }

    /** SpO 6.4.3.2 und 6.5.3.2: Finalrunden nur Halle und im Freien. */
    @Test
    void feldHatNieEinFinale() {
        Ablaufleiste a = Ablaufleiste.berechne(Turniertyp.FELD, true, Map.of());
        assertTrue(a.stationen().stream().noneMatch(e -> e.station() == Station.FINALE));
    }

    @Test
    void begonneneStationIstGelbUndBleibtNaechsterSchritt() {
        Ablaufleiste a = Ablaufleiste.berechne(Turniertyp.HALLE, false,
                Map.of(Station.TURNIER_ANLEGEN, Fortschritt.ERLEDIGT, Station.TEILNEHMER, Fortschritt.WARNUNG));
        assertEquals(Ampel.GELB, a.stationen().get(1).ampel());
        assertEquals(Station.TEILNEHMER, a.naechste().orElseThrow());
    }

    @Test
    void allesErledigtHatKeinenNaechstenSchritt() {
        Map<Station, Fortschritt> alle = new java.util.EnumMap<>(Station.class);
        for (Station s : Station.values()) alle.put(s, Fortschritt.ERLEDIGT);
        assertTrue(Ablaufleiste.berechne(Turniertyp.HALLE, true, alle).naechste().isEmpty());
    }

    /** SpO 0.7.2.2: bei Meisterschaften Mannschaften nach Sportordnung. */
    @Test
    void mannschaftsregelVorschlag() {
        assertEquals(Mannschaftsregel.SPO, Mannschaftsregel.vonSchluessel(Mannschaftsregel.vorschlag(true)));
        assertEquals(Mannschaftsregel.APOLLON, Mannschaftsregel.vonSchluessel(Mannschaftsregel.vorschlag(false)));
        assertThrows(IllegalArgumentException.class, () -> Mannschaftsregel.vonSchluessel("X"));
    }

    @Test
    void finalgroessen() {
        Finaltabelle.pruefeGroesse(0);
        Finaltabelle.pruefeGroesse(16);
        assertThrows(IllegalArgumentException.class, () -> Finaltabelle.pruefeGroesse(12));
        assertFalse(Finaltabelle.GROESSEN.contains(64));
    }

    /** 04_Offene_Fragen Nr. 12: größte passende Größe nach Teilnehmerzahl, höchstens die Obergrenze aus Wizard 1. */
    @Test
    void finalgroesseNachTeilnehmerzahl() {
        assertEquals(8, Finaltabelle.vorschlag(32, 11));
        assertEquals(16, Finaltabelle.vorschlag(32, 16));
        assertEquals(8, Finaltabelle.vorschlag(8, 30));
        assertEquals(4, Finaltabelle.vorschlag(32, 5));
        assertEquals(0, Finaltabelle.vorschlag(32, 3));
    }

    /** Nr. 11 und 12: Das Büro kann ändern. Bei 2 oder 3 Schützen muss es entscheiden (null). */
    @Test
    void finalgroesseEffektiv() {
        assertEquals(8, Finaltabelle.effektiv(32, null, 11));
        assertEquals(16, Finaltabelle.effektiv(32, 16, 11));
        assertEquals(0, Finaltabelle.effektiv(32, 0, 11));
        assertNull(Finaltabelle.effektiv(32, null, 3));
        assertEquals(4, Finaltabelle.effektiv(32, 4, 3));
        assertEquals(0, Finaltabelle.effektiv(0, null, 20));
        assertEquals(0, Finaltabelle.effektiv(32, null, 1));
    }

    /** Altes Apollon (14 M15): abgeschlossen, aber hier nie gedruckt. */
    @Test
    void abgeschlossenesTurnierHatKeinenNaechstenSchritt() {
        var leiste = Ablaufleiste.berechne(Turniertyp.HALLE, false, java.util.Map.of(Station.ABSCHLUSS, Ablaufleiste.Fortschritt.ERLEDIGT));
        assertTrue(leiste.naechste().isEmpty());
        assertEquals(Ablaufleiste.Ampel.GRAU, leiste.stationen().stream().filter(x -> x.station() == Station.DRUCKEN).findFirst().orElseThrow().ampel());
    }
}
