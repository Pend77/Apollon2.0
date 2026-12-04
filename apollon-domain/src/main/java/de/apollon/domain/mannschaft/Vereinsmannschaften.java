package de.apollon.domain.mannschaft;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Ergebnisvergleich;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bildet Vereinsmannschaften automatisch (Apollon Handbuch 3.7 und 13.2.1). Gruppiert wird nach Vereins-ID.
 * Annahme: Je Verein werden die besten Schützen der erlaubten Klassen zu Mannschaft I, II usw.
 * zusammengefasst. Reste unter der Mannschaftsgröße verfallen. Siehe offene Frage 11.
 */
public final class Vereinsmannschaften {

    /**
     * @param vereinId Schlüssel für die Gruppierung (06_Umsetzung_Review Aufgabe 12), Schreibweisen des Namens zählen nicht
     * @param verein   Name für die Anzeige
     */
    public record Kandidat(String id, String vereinId, String verein, Ergebnis ergebnis) {
    }

    public record Vorschlag(String name, String verein, List<String> mitglieder) {
    }

    private static final String[] ROEMISCH = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    private Vereinsmannschaften() {
    }

    public static List<Vorschlag> bilde(List<Kandidat> kandidaten, int groesse, Ergebnisvergleich schema) {
        if (groesse < 2) throw new IllegalArgumentException("Mannschaftsgröße mindestens 2");
        Map<String, List<Kandidat>> jeVerein = new LinkedHashMap<>();
        Map<String, String> anzeigeName = new LinkedHashMap<>();
        for (Kandidat k : kandidaten) {
            if (k.ergebnis() == null || k.vereinId() == null) continue;
            String key = k.vereinId();
            jeVerein.computeIfAbsent(key, x -> new ArrayList<>()).add(k);
            anzeigeName.putIfAbsent(key, k.verein() == null ? "" : k.verein().trim());
        }
        List<Vorschlag> out = new ArrayList<>();
        for (var eintrag : jeVerein.entrySet()) {
            List<Kandidat> liste = new ArrayList<>(eintrag.getValue());
            liste.sort(Comparator.comparing(Kandidat::ergebnis, schema.besteZuerst()));
            int teams = liste.size() / groesse;
            String verein = anzeigeName.get(eintrag.getKey());
            for (int t = 0; t < teams; t++) {
                List<String> ids = liste.subList(t * groesse, (t + 1) * groesse).stream().map(Kandidat::id).toList();
                String name = teams == 1 ? verein : verein + " " + ROEMISCH[Math.min(t, ROEMISCH.length - 1)];
                out.add(new Vorschlag(name, verein, ids));
            }
        }
        return out;
    }
}
