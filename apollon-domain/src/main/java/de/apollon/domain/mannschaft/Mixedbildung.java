package de.apollon.domain.mannschaft;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Ergebnisvergleich;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Bildet Mixed-Teams aus der Qualifikation. SpO 6.5.3.3.2: ein Mixed-Team besteht aus einer Frau und einem Mann.
 * Wie das Paar gebildet wird, sagt die SpO nicht. Annahme (docs/02_Wizards.md W7): je Verein die beste Frau und
 * der beste Mann derselben Bogenart und Altersklasse. Gruppiert wird nach Vereins-ID, nicht nach dem Namen.
 */
public final class Mixedbildung {

    /**
     * @param vereinId Schlüssel für die Gruppierung (06_Umsetzung_Review Aufgabe 12), Schreibweisen des Namens zählen nicht
     * @param verein   Name für die Anzeige
     */
    public record Kandidat(String id, String vereinId, String verein, boolean weiblich, Ergebnis ergebnis) {
    }

    public record Paar(String vereinId, String verein, String frau, String mann, Ergebnis summe) {
    }

    private Mixedbildung() {
    }

    /** Ohne Vereins-ID oder ohne vollständiges Ergebnis wird niemand berücksichtigt. Bei Gleichheit zählt die Reihenfolge. */
    public static List<Paar> bilde(List<Kandidat> kandidaten, Ergebnisvergleich schema) {
        Map<String, List<Kandidat>> jeVerein = new LinkedHashMap<>();
        for (Kandidat k : kandidaten) {
            if (k.vereinId() == null || k.ergebnis() == null) continue;
            jeVerein.computeIfAbsent(k.vereinId(), v -> new ArrayList<>()).add(k);
        }
        List<Paar> out = new ArrayList<>();
        jeVerein.forEach((vereinId, liste) -> {
            Optional<Kandidat> frau = beste(liste, true, schema);
            Optional<Kandidat> mann = beste(liste, false, schema);
            if (frau.isPresent() && mann.isPresent()) {
                out.add(new Paar(vereinId, liste.get(0).verein(), frau.get().id(), mann.get().id(), frau.get().ergebnis().plus(mann.get().ergebnis())));
            }
        });
        return out;
    }

    private static Optional<Kandidat> beste(List<Kandidat> liste, boolean weiblich, Ergebnisvergleich schema) {
        Kandidat beste = null;
        for (Kandidat k : liste) {
            if (k.weiblich() != weiblich) continue;
            if (beste == null || schema.vergleiche(k.ergebnis(), beste.ergebnis()) > 0) beste = k;
        }
        return Optional.ofNullable(beste);
    }
}
