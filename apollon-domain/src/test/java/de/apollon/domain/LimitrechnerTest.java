package de.apollon.domain;

import de.apollon.domain.meldung.Limitrechner;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Limitzahl aus Scheiben und Anteil (04_Offene_Fragen Nr. 42). */
class LimitrechnerTest {

    /** Beispiel des Anwenders: 50 Scheiben, Junioren 10 Prozent der Meldungen, also 5 Scheiben. */
    @Test
    void scheibenNachAnteil() {
        Map<String, Integer> meldungen = new LinkedHashMap<>();
        meldungen.put("Junioren", 23);
        meldungen.put("Herren", 140);
        meldungen.put("Damen", 67);
        meldungen.put("Leer", 0);
        Map<String, Integer> scheiben = Limitrechner.scheibenVorschlag(meldungen, 50);
        assertEquals(5, scheiben.get("Junioren"));
        assertEquals(30, scheiben.get("Herren"));
        assertEquals(15, scheiben.get("Damen"));
        assertEquals(0, scheiben.get("Leer"));
        assertEquals(50, scheiben.values().stream().mapToInt(Integer::intValue).sum());
    }

    /** Eine kleine Klasse bekommt trotzdem eine Scheibe, die Summe bleibt gleich. */
    @Test
    void kleineKlasseMindestensEineScheibe() {
        Map<String, Integer> meldungen = new LinkedHashMap<>();
        meldungen.put("Herren", 200);
        meldungen.put("Schueler", 1);
        Map<String, Integer> scheiben = Limitrechner.scheibenVorschlag(meldungen, 10);
        assertEquals(1, scheiben.get("Schueler"));
        assertEquals(9, scheiben.get("Herren"));
    }

    /** 20 Plätze, der 20. hat 281 Ringe, der 21. auch: ab 281 starten 21, ab 282 nur 19. */
    @Test
    void grenzfallZeigtBeides() {
        List<Integer> v = new ArrayList<>();
        for (int i = 0; i < 19; i++) v.add(300 - i);
        v.add(281);
        v.add(281);
        v.add(270);
        v.add(250);
        // 300 bis 282 sind 19 Schützen, dann zweimal 281
        Limitrechner.Vorschlag s = Limitrechner.limit(v, 20);
        assertEquals(281, s.ringe());
        assertEquals(21, s.zugelassen());
        assertTrue(s.grenzfall());
        assertEquals(282, s.ringeHoeher());
        assertEquals(19, s.zugelassenHoeher());
    }

    @Test
    void ohneGrenzfallUndOhneLimit() {
        Limitrechner.Vorschlag s = Limitrechner.limit(List.of(290, 280, 270, 260), 3);
        assertEquals(270, s.ringe());
        assertEquals(3, s.zugelassen());
        assertFalse(s.grenzfall());

        Limitrechner.Vorschlag alle = Limitrechner.limit(List.of(290, 280), 4);
        assertNull(alle.ringe());
        assertEquals(2, alle.zugelassen());
    }
}
