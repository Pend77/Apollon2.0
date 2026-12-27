package de.apollon.domain;

import de.apollon.domain.klassen.Dubletten;
import de.apollon.domain.meldung.Meldeabgleich;
import de.apollon.domain.meldung.Meldeabgleich.Art;
import de.apollon.domain.meldung.Meldeabgleich.Dateizeile;
import de.apollon.domain.meldung.Meldeabgleich.Feld;
import de.apollon.domain.meldung.Meldeabgleich.Gemeldet;
import de.apollon.domain.meldung.Meldeabgleich.Unterschied;
import de.apollon.domain.meldung.Meldeabgleich.Werte;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Meldekette (14 M9): Beispiel 1 aus 02_Wizards, Kreise an den Bezirk. */
class MeldeabgleichTest {

    private static final LocalDate GEBOREN = LocalDate.of(1990, 5, 1);

    private static Dubletten.Person person(String vorname, String pass) {
        return new Dubletten.Person(vorname, "Beispiel", GEBOREN, pass);
    }

    private static Dateizeile zeile(int nr, String vorname, int klasse, Integer ringe) {
        return new Dateizeile(nr, person(vorname, vorname + "1"), "RECURVE", new Werte(klasse, ringe, "BSC Hamm"));
    }

    private static Gemeldet teilnehmer(long id, String vorname, Werte heute, Werte letzte, boolean gilt, boolean ergebnis) {
        return new Gemeldet(id, person(vorname, vorname + "1"), "RECURVE", heute, letzte, gilt, ergebnis);
    }

    private static Werte w(int klasse, Integer ringe) {
        return new Werte(klasse, ringe, "BSC Hamm");
    }

    /** Berichtigte Datei derselben Herkunft: neu, geändert, fällt weg, von Hand geändert. Der Rest bleibt still. */
    @Test
    void erneutesEinlesenZeigtNurDenUnterschied() {
        var e = Meldeabgleich.vergleiche(
                List.of(zeile(2, "Carl", 1, 498), zeile(3, "Dora", 2, 511), zeile(4, "Fritz", 3, 480), zeile(5, "Gerd", 1, 470)),
                List.of(teilnehmer(10, "Dora", w(2, 501), w(2, 501), true, false),
                        teilnehmer(11, "Emil", w(1, 490), w(1, 490), true, false),
                        teilnehmer(12, "Fritz", w(1, 480), w(3, 480), true, false),
                        teilnehmer(13, "Gerd", w(1, 470), w(1, 470), true, false)));
        assertEquals(List.of(
                new Unterschied(Art.NEU, 2, null, Set.of(), true, true),
                new Unterschied(Art.GEAENDERT, 3, 10L, Set.of(Feld.VORLEISTUNG), true, true),
                new Unterschied(Art.VON_HAND, 4, 12L, Set.of(Feld.KLASSE), false, true),
                new Unterschied(Art.ENTFAELLT, null, 11L, Set.of(), false, true)), e.unterschiede());
        assertEquals(List.of(5), e.gleich());
    }

    /** Klasse von Hand, Ringe aus der Datei: zwei getrennte Fragen, damit die Ringe nicht liegen bleiben. */
    @Test
    void vonHandUndGeaendertGetrennt() {
        var e = Meldeabgleich.vergleiche(List.of(zeile(2, "Fritz", 3, 485)),
                List.of(teilnehmer(12, "Fritz", w(1, 480), w(3, 480), true, false)));
        assertEquals(List.of(new Unterschied(Art.GEAENDERT, 2, 12L, Set.of(Feld.VORLEISTUNG), true, true),
                new Unterschied(Art.VON_HAND, 2, 12L, Set.of(Feld.KLASSE), false, true)), e.unterschiede());
    }

    /** Zweite Herkunft meldet dieselbe Person: höhere Vorleistung vorgewählt (04 Nr. 74), sonst bleibt die alte Meldung. */
    @Test
    void doppeltGemeldetSchlaegtDieHoehereVorleistungVor() {
        var anna = teilnehmer(1, "Anna", w(2, 512), null, false, false);
        assertEquals(List.of(new Unterschied(Art.DOPPELT, 2, 1L, Set.of(Feld.VORLEISTUNG), true, true)),
                Meldeabgleich.vergleiche(List.of(zeile(2, "Anna", 2, 524)), List.of(anna)).unterschiede());
        assertFalse(Meldeabgleich.vergleiche(List.of(zeile(2, "Anna", 2, 500)), List.of(anna)).unterschiede().get(0).vorgewaehlt());
    }

    /** Hat das Büro entschieden, fragt dieselbe Datei nicht noch einmal. Erst eine neue Ringzahl fragt wieder. */
    @Test
    void entschiedeneDoppelteFragenNichtNocheinmal() {
        var anna = teilnehmer(1, "Anna", w(2, 524), w(2, 512), false, false);
        assertTrue(Meldeabgleich.vergleiche(List.of(zeile(2, "Anna", 2, 512)), List.of(anna)).unterschiede().isEmpty());
        assertEquals(Art.DOPPELT, Meldeabgleich.vergleiche(List.of(zeile(2, "Anna", 2, 530)), List.of(anna)).unterschiede().get(0).art());
        // Fällt sie in dieser Datei weg, zählt ohnehin die andere Meldung
        assertTrue(Meldeabgleich.vergleiche(List.of(), List.of(anna)).unterschiede().isEmpty());
    }

    /** Wer schon ein Ergebnis hat, lässt sich nicht löschen, und ein Klassenwechsel ist nicht vorgewählt. */
    @Test
    void mitErgebnisNieLoeschen() {
        assertEquals(List.of(new Unterschied(Art.ENTFAELLT, null, 11L, Set.of(), false, false)),
                Meldeabgleich.vergleiche(List.of(), List.of(teilnehmer(11, "Emil", w(1, 490), w(1, 490), true, true))).unterschiede());
        assertFalse(Meldeabgleich.vergleiche(List.of(zeile(2, "Emil", 2, 490)),
                List.of(teilnehmer(11, "Emil", w(1, 490), w(1, 490), true, true))).unterschiede().get(0).vorgewaehlt());
    }

    /** Mit einem zweiten Bogen ist es ein eigener Start, zweimal dieselbe Klasse in einer Datei nicht. */
    @Test
    void zweiterBogenUndDoppelteZeile() {
        var compound = new Dateizeile(3, person("Anna", "Anna1"), "COMPOUND", w(5, 550));
        var e = Meldeabgleich.vergleiche(List.of(zeile(2, "Anna", 2, 512), compound, zeile(4, "Anna", 2, 512)), List.of());
        assertEquals(2, e.unterschiede().size());
        assertEquals(List.of(4), e.mehrfach());
    }

    @Test
    void gleichePerson() {
        var mitPass = person("Anna", "123 4");
        assertTrue(Meldeabgleich.gleichePerson(mitPass, "A", new Dubletten.Person("Ana", "Beispiel", null, "1234"), "B"));
        assertFalse(Meldeabgleich.gleichePerson(mitPass, "A", person("Anna", "9999"), "A"));
        assertTrue(Meldeabgleich.gleichePerson(mitPass, "A", person("ANNA", null), "B"));
        // Ohne Geburtsdatum entscheidet der Verein
        var ohne = new Dubletten.Person("Anna", "Beispiel", null, null);
        assertTrue(Meldeabgleich.gleichePerson(mitPass, "BSC Hamm e. V.", ohne, "BSC Hamm"));
        assertFalse(Meldeabgleich.gleichePerson(mitPass, "BSC Hamm", ohne, "SV Unna"));
    }
}
