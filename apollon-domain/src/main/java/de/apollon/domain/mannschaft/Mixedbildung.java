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

    /**
     * Eine Person, die von Hand in ein Team kommt (07 H1).
     *
     * @param gruppe Bogenart und Altersklasse, gleicher Schlüssel heißt gleiche Gruppe
     */
    public record Partner(String name, String vereinId, String gruppe, boolean weiblich) {
    }

    private Mixedbildung() {
    }

    /**
     * Prüft ein von Hand gebildetes Team, leer = in Ordnung. SpO 6.5.3.3.2: eine Frau und ein Mann. Gleicher Verein und
     * gleiche Bogenart nach 07 H1, gleiche Altersklasse nach 04 Nr. 71, sonst wäre offen, in welchem Finale das Team
     * schießt.
     */
    public static List<String> pruefe(List<Partner> team) {
        if (team.size() != 2 || team.get(0).weiblich() == team.get(1).weiblich()) {
            return List.of("Ein Mixed-Team besteht aus einer Frau und einem Mann (SpO 6.5.3.3.2).");
        }
        Partner a = team.get(0);
        Partner b = team.get(1);
        List<String> fehler = new ArrayList<>();
        if (a.vereinId() == null || !a.vereinId().equals(b.vereinId())) {
            fehler.add(a.name() + " und " + b.name() + " schießen nicht für denselben Verein.");
        }
        if (!a.gruppe().equals(b.gruppe())) {
            fehler.add(a.name() + " und " + b.name() + " brauchen dieselbe Bogenart und Altersklasse.");
        }
        return fehler;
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
