package de.apollon.domain.wertung;

import de.apollon.domain.model.Ergebnis;

/**
 * Ein Schütze in einer Rangliste.
 *
 * @param id       Teilnehmer-ID
 * @param ergebnis Summe aller gewerteten Distanzen oder null, wenn noch kein Ergebnis vorliegt
 * @param stechen  Platz im Stechen, höher ist besser, 0 = kein Stechen
 * @param los      Losergebnis, höher ist besser, 0 = kein Los
 */
public record Wertungseintrag(String id, Ergebnis ergebnis, int stechen, int los) {

    public static Wertungseintrag von(String id, Ergebnis ergebnis) {
        return new Wertungseintrag(id, ergebnis, 0, 0);
    }

    public boolean hatErgebnis() {
        return ergebnis != null;
    }

    public Wertungseintrag mitStechen(int wert) {
        return new Wertungseintrag(id, ergebnis, wert, los);
    }

    public Wertungseintrag mitLos(int wert) {
        return new Wertungseintrag(id, ergebnis, stechen, wert);
    }
}
