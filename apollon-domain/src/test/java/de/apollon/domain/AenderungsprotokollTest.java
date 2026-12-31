package de.apollon.domain;

import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.domain.protokoll.Begruendungspflicht;
import de.apollon.domain.protokoll.Begruendungspflicht.Stufe;
import de.apollon.domain.protokoll.Pruefkette;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Änderungsprotokoll: Begründungspflicht und Prüfkette (07_Neue_Anforderungen A2). */
class AenderungsprotokollTest {

    @Test
    void ohneAushangKeineBegruendung() {
        assertEquals(Stufe.KEINE, Begruendungspflicht.stufe(Aenderungsart.ERGEBNIS, true, false, false));
    }

    @Test
    void korrekturNachAushangBrauchtBegruendung() {
        assertEquals(Stufe.BEGRUENDUNG, Begruendungspflicht.stufe(Aenderungsart.ERGEBNIS, true, true, false));
        assertEquals(Stufe.BEGRUENDUNG, Begruendungspflicht.stufe(Aenderungsart.STECHEN, true, true, false));
    }

    @Test
    void neueEingabeNachAushangBrauchtKeine() {
        assertEquals(Stufe.KEINE, Begruendungspflicht.stufe(Aenderungsart.ERGEBNIS, false, true, false));
    }

    @Test
    void startplatzStehtNichtAufDerListe() {
        assertEquals(Stufe.KEINE, Begruendungspflicht.stufe(Aenderungsart.STARTPLATZ, true, true, false));
        assertEquals(Stufe.KEINE, Begruendungspflicht.stufe(Aenderungsart.AUFLAGE, true, true, false));
    }

    @Test
    void nachAbschlussImmerBegruendungUndBestaetigung() {
        assertEquals(Stufe.BESTAETIGUNG, Begruendungspflicht.stufe(Aenderungsart.STARTPLATZ, false, false, true));
        assertThrows(Begruendungspflicht.Fehlt.class, () -> Begruendungspflicht.pruefe(Stufe.BESTAETIGUNG, "Tippfehler", false));
        assertThrows(Begruendungspflicht.Fehlt.class, () -> Begruendungspflicht.pruefe(Stufe.BESTAETIGUNG, " ", true));
        assertDoesNotThrow(() -> Begruendungspflicht.pruefe(Stufe.BESTAETIGUNG, "Tippfehler", true));
    }

    @Test
    void begruendungDarfNichtLeerSein() {
        var f = assertThrows(Begruendungspflicht.Fehlt.class, () -> Begruendungspflicht.pruefe(Stufe.BEGRUENDUNG, "", false));
        assertEquals(Stufe.BEGRUENDUNG, f.stufe());
        assertTrue(f.getMessage().contains(Begruendungspflicht.FRAGE));
        assertDoesNotThrow(() -> Begruendungspflicht.pruefe(Stufe.BEGRUENDUNG, "Zettel falsch abgetippt", false));
        assertDoesNotThrow(() -> Begruendungspflicht.pruefe(Stufe.KEINE, null, false));
    }

    @Test
    void heileKetteHatKeinenBruch() {
        assertEquals(-1, Pruefkette.ersterBruch(kette(3)));
        assertEquals(-1, Pruefkette.ersterBruch(List.of()));
    }

    /** 04 Nr. 67: Nach dem Löschen eines Namens ist die Kette heil, eine frühere Veränderung bleibt sichtbar. */
    @Test
    void ketteNachDemLoeschenNeuRechnen() {
        List<Pruefkette.Glied> alt = new ArrayList<>(kette(4));
        List<List<String>> neu = new ArrayList<>(alt.stream().map(Pruefkette.Glied::felder).toList());
        neu.set(1, List.of("Gelöschter Schütze"));
        assertEquals(-1, Pruefkette.ersterBruch(glieder(neu, Pruefkette.neuRechnen(alt, neu))));

        alt.set(2, new Pruefkette.Glied(List.of("gefälscht"), alt.get(2).pruefsumme()));
        neu.set(2, List.of("gefälscht"));
        assertEquals(2, Pruefkette.ersterBruch(glieder(neu, Pruefkette.neuRechnen(alt, neu))));
    }

    private static List<Pruefkette.Glied> glieder(List<List<String>> felder, List<String> summen) {
        List<Pruefkette.Glied> l = new ArrayList<>();
        for (int i = 0; i < felder.size(); i++) l.add(new Pruefkette.Glied(felder.get(i), summen.get(i)));
        return l;
    }

    @Test
    void geaenderterEintragBrichtDieKette() {
        List<Pruefkette.Glied> k = new ArrayList<>(kette(4));
        Pruefkette.Glied zwei = k.get(1);
        List<String> manipuliert = new ArrayList<>(zwei.felder());
        manipuliert.set(2, "300");
        k.set(1, new Pruefkette.Glied(manipuliert, zwei.pruefsumme()));
        assertEquals(1, Pruefkette.ersterBruch(k));
    }

    /** 13 B10: Fehlt der letzte Eintrag, ist die Kette heil, aber der gemerkte Stand passt nicht. */
    @Test
    void geloeschterLetzterEintragFaelltAuf() {
        List<Pruefkette.Glied> k = new ArrayList<>(kette(3));
        Pruefkette.Stand stand = new Pruefkette.Stand(3, k.getLast().pruefsumme());
        assertEquals(Pruefkette.Ende.PASST, Pruefkette.ende(k, stand));
        k.removeLast();
        assertEquals(-1, Pruefkette.ersterBruch(k));
        assertEquals(Pruefkette.Ende.EINTRAEGE_FEHLEN, Pruefkette.ende(k, stand));
        assertEquals(Pruefkette.Ende.EINTRAEGE_FEHLEN, Pruefkette.ende(List.of(), stand));
        // Ein anderer Eintrag an seiner Stelle, mehr Einträge als gemerkt oder ein gelöschter Stand
        k.add(new Pruefkette.Glied(List.of("neu"), Pruefkette.pruefsumme(k.getLast().pruefsumme(), List.of("neu"))));
        assertEquals(Pruefkette.Ende.VERAENDERT, Pruefkette.ende(k, stand));
        assertEquals(Pruefkette.Ende.VERAENDERT, Pruefkette.ende(kette(4), stand));
        assertEquals(Pruefkette.Ende.VERAENDERT, Pruefkette.ende(k, null));
        assertEquals(Pruefkette.Ende.PASST, Pruefkette.ende(List.of(), null));
    }

    @Test
    void geloeschterEintragBrichtDieKette() {
        List<Pruefkette.Glied> k = new ArrayList<>(kette(4));
        k.remove(1);
        assertEquals(1, Pruefkette.ersterBruch(k));
    }

    @Test
    void leerUndNullSindVerschieden() {
        assertNotEquals(Pruefkette.pruefsumme(null, java.util.Arrays.asList("a", null)), Pruefkette.pruefsumme(null, List.of("a", "")));
    }

    private static List<Pruefkette.Glied> kette(int n) {
        List<Pruefkette.Glied> out = new ArrayList<>();
        String vorher = null;
        for (int i = 0; i < n; i++) {
            List<String> felder = List.of("Ergebnis", "Durchgang 1", String.valueOf(280 + i), String.valueOf(281 + i));
            String p = Pruefkette.pruefsumme(vorher, felder);
            out.add(new Pruefkette.Glied(felder, p));
            vorher = p;
        }
        return out;
    }
}
