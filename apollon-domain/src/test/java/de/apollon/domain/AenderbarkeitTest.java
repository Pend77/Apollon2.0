package de.apollon.domain;

import de.apollon.domain.ablauf.Aenderbarkeit;
import de.apollon.domain.ablauf.Aenderbarkeit.Angabe;
import de.apollon.domain.ablauf.Aenderbarkeit.Lage;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tabelle „Was wann geändert werden darf“ aus 14 M3, Spalte für Spalte. */
class AenderbarkeitTest {

    private static Set<Angabe> gesperrt(Lage l) {
        Set<Angabe> s = EnumSet.noneOf(Angabe.class);
        s.addAll(Aenderbarkeit.gruende(l).keySet());
        return s;
    }

    @Test
    void ohneTeilnehmerIstAllesAenderbar() {
        assertEquals(Set.of(), gesperrt(new Lage(0, false, false, false)));
    }

    @Test
    void mitTeilnehmernBleibenNurDieGrundlagenFest() {
        assertEquals(EnumSet.of(Angabe.GRUNDLAGEN), gesperrt(new Lage(12, false, false, false)));
        assertEquals(EnumSet.of(Angabe.GRUNDLAGEN, Angabe.MANNSCHAFTEN), gesperrt(new Lage(12, false, false, true)));
    }

    @Test
    void abDemErstenErgebnis() {
        assertEquals(EnumSet.of(Angabe.DATUM, Angabe.SCHIESSLEITUNG, Angabe.SCHEIBEN, Angabe.KLASSE_STARTGRUPPE,
                Angabe.MANNSCHAFTEN, Angabe.GRUNDLAGEN), gesperrt(new Lage(12, true, false, false)));
        assertTrue(gesperrt(new Lage(12, true, true, false)).contains(Angabe.FINALE));
    }

    @Test
    void klassenUndStartgruppenNurLeerEntfernen() {
        assertTrue(Aenderbarkeit.klasseEntfernen("Recurve Herren", 0, 0).isEmpty());
        assertEquals("In Recurve Herren ist 1 Schütze gemeldet. Bitte zuerst umsetzen oder löschen.",
                Aenderbarkeit.klasseEntfernen("Recurve Herren", 1, 0).orElseThrow());
        assertTrue(Aenderbarkeit.klasseEntfernen("Recurve Herren", 0, 1).isPresent());
        assertTrue(Aenderbarkeit.startgruppeEntfernen(3, 3, 0).isEmpty());
        assertTrue(Aenderbarkeit.startgruppeEntfernen(3, 3, 2).isPresent());
        assertTrue(Aenderbarkeit.startgruppeEntfernen(2, 3, 0).isPresent());
        assertTrue(Aenderbarkeit.startgruppeEntfernen(1, 1, 0).isPresent());
        assertTrue(Aenderbarkeit.finalgroesse("Recurve Herren", false).isEmpty());
        assertTrue(Aenderbarkeit.finalgroesse("Recurve Herren", true).isPresent());
    }
}
