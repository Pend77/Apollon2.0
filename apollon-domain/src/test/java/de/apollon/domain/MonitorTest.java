package de.apollon.domain;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.monitor.Monitoransicht;
import de.apollon.domain.monitor.Platzverlauf;
import de.apollon.domain.planung.Rundenvorgabe;
import org.junit.jupiter.api.Test;

import static de.apollon.domain.monitor.Monitoransicht.*;
import java.util.List;
import java.util.Map;

import static de.apollon.domain.monitor.Platzverlauf.Trend;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** 07 Phase C: Liveanzeige. */
class MonitorTest {

    /** 07 C1: Vorlauf ohne Ergebnis, Ergebnisse ab dem ersten Pfeil, Finale solange es läuft. */
    @Test
    void ansichtWechseltSelbst() {
        assertEquals(VORLAUF, Monitoransicht.ermittle(null, false, false));
        assertEquals(ERGEBNISSE, Monitoransicht.ermittle(AUTOMATISCH, true, false));
        assertEquals(FINALE, Monitoransicht.ermittle(null, true, true));
    }

    /** 07 C1.3: Das Büro kann die Ansicht von Hand festlegen. */
    @Test
    void festgelegteAnsichtGehtVor() {
        assertEquals(ERGEBNISSE, Monitoransicht.ermittle(ERGEBNISSE, false, true));
        assertEquals(VORLAUF, Monitoransicht.ermittle(VORLAUF, true, false));
    }

    /** 07 C2: drei Schützen, nach Passe 2 überholt B den A. A runter, B hoch, C gleich. Neue ohne Vorstand ohne Zeichen. */
    @Test
    void positionswechselNachDerPasse() {
        Map<String, Integer> nachPasse1 = Map.of("A", 1, "B", 2, "C", 3);
        Map<String, Integer> nachPasse2 = new java.util.HashMap<>(Map.of("A", 2, "B", 1, "C", 3));
        nachPasse2.put("D", 4);
        var w = Platzverlauf.vergleiche(nachPasse1, nachPasse2);
        assertEquals(new Platzverlauf.Wechsel(Trend.RUNTER, 1), w.get("A"));
        assertEquals(new Platzverlauf.Wechsel(Trend.HOCH, 1), w.get("B"));
        assertEquals(new Platzverlauf.Wechsel(Trend.GLEICH, 0), w.get("C"));
        assertFalse(w.containsKey("D"));
    }

    /** 07 C2.2: Stand nach n Passen, über die Durchgänge gezählt. Halle: 30 Pfeile je Durchgang, 3 je Passe. */
    @Test
    void pfeileNachPassen() {
        Rundenvorgabe halle = Rundenvorgabe.fuer(Turniertyp.HALLE, 2, Bogenart.RECURVE, Altersklasse.HERREN, false, null);
        List<String> voll = java.util.Collections.nCopies(30, "9");
        Map<Integer, List<String>> pfeile = Map.of(1, voll, 2, List.of("10", "10", "10", "8"));
        assertEquals(11, Platzverlauf.vollstaendigePassen(halle, pfeile));
        assertEquals(Map.of(1, voll.subList(0, 6)), Platzverlauf.nachPassen(halle, pfeile, 2));
        assertEquals(Map.of(1, voll, 2, List.of("10", "10", "10")), Platzverlauf.nachPassen(halle, pfeile, 11));
        assertEquals(Map.of(), Platzverlauf.nachPassen(halle, pfeile, 0));
    }

    /** 07 C4.2: Rundennamen der Laufleiste. Bei 16 Schützen ist die erste Runde das Achtelfinale. */
    @Test
    void rundennamenDerLaufleiste() {
        assertEquals("Achtelfinale", de.apollon.domain.finale.Finalbaum.medaillenname(16, 1));
        assertEquals("1/16-Finale", de.apollon.domain.finale.Finalbaum.medaillenname(32, 1));
        assertEquals("Viertelfinale", de.apollon.domain.finale.Finalbaum.medaillenname(16, 2));
        assertEquals("Halbfinale", de.apollon.domain.finale.Finalbaum.medaillenname(16, 3));
        assertEquals("Gold", de.apollon.domain.finale.Finalbaum.medaillenname(16, 4));
        assertEquals("Bronze", de.apollon.domain.finale.Finalbaum.medaillenname(16, 0));
    }

    /** 07 C4.2: Texte der Laufleiste. */
    @Test
    void texteDerLaufleiste() {
        assertEquals("Recurve Herren: 1/16-Finale auf Scheibe 1 bis 16", de.apollon.domain.monitor.Laufleiste.finale(
                "Recurve Herren", "1/16-Finale", java.util.stream.IntStream.rangeClosed(1, 16).boxed().toList(), null, true));
        assertEquals("Recurve Herren: Halbfinale ab 15:10",
                de.apollon.domain.monitor.Laufleiste.finale("Recurve Herren", "Halbfinale", List.of(1, 2), java.time.LocalTime.of(15, 10, 33), false));
        assertEquals("Recurve Herren: Gold als Nächstes", de.apollon.domain.monitor.Laufleiste.finale("Recurve Herren", "Gold", List.of(), null, false));
        assertEquals("Als Nächstes: Samstag Nachmittag, Beginn 14:00 Uhr", de.apollon.domain.monitor.Laufleiste.naechsteStartgruppe(
                "Samstag Nachmittag", java.time.LocalDateTime.of(2026, 12, 12, 14, 0)));
        assertEquals("Scheibe 3", de.apollon.domain.monitor.Laufleiste.scheiben(List.of(3)));
        assertEquals("Scheiben 1, 3 und 5", de.apollon.domain.monitor.Laufleiste.scheiben(List.of(5, 1, 3)));
    }
}
