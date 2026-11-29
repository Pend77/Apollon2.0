package de.apollon.domain.mannschaft;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Wertungsschema;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Mannschaftswertung. Die Regel (SpO oder Apollon-Stil) bestimmt Größe und Anzahl gewerteter Schützen.
 * Fehlt bei einem gemeldeten Schützen das Ergebnis, wird die Mannschaft nicht gewertet
 * (SpO 0.7.2.2: nur komplette Mannschaften, Apollon Handbuch 8: Mannschaft geplatzt).
 */
public final class Mannschaftswertung {

    public record Mitglied(String id, Ergebnis ergebnis) {
    }

    private Mannschaftswertung() {
    }

    public static Mannschaftsergebnis werte(List<Mitglied> mitglieder, Mannschaftsregel regel, Wertungsschema schema) {
        if (mitglieder.size() < regel.minSchuetzen() || mitglieder.size() > regel.maxSchuetzen()) {
            throw new IllegalArgumentException("Eine Mannschaft hat hier " + regel.minSchuetzen() + " bis "
                    + regel.maxSchuetzen() + " Schützen, nicht " + mitglieder.size() + ".");
        }
        int gewertet = regel.gewertet();
        if (mitglieder.stream().anyMatch(m -> m.ergebnis() == null)) {
            return new Mannschaftsergebnis(Mannschaftsergebnis.Status.GEPLATZT, null, List.of(), List.of());
        }
        List<Mitglied> sortiert = new ArrayList<>(mitglieder);
        sortiert.sort(Comparator.comparing(Mitglied::ergebnis, schema.besteZuerst()));
        int anzahl = Math.min(gewertet, sortiert.size());
        Ergebnis summe = Ergebnis.NULL;
        List<String> gew = new ArrayList<>();
        List<String> str = new ArrayList<>();
        for (int i = 0; i < sortiert.size(); i++) {
            if (i < anzahl) {
                summe = summe.plus(sortiert.get(i).ergebnis());
                gew.add(sortiert.get(i).id());
            } else {
                str.add(sortiert.get(i).id());
            }
        }
        return new Mannschaftsergebnis(Mannschaftsergebnis.Status.GEWERTET, summe, gew, str);
    }

    /**
     * Prüft die Zusammensetzung beim Melden (Wizard 2).
     *
     * @param vereine je Mitglied der Verein
     * @param klassen je Mitglied die Wettkampfklasse
     */
    public static List<String> pruefeZusammensetzung(Mannschaftsregel regel, List<String> vereine, List<String> klassen) {
        List<String> m = new ArrayList<>();
        int n = vereine.size();
        if (n < regel.minSchuetzen() || n > regel.maxSchuetzen()) {
            m.add("Die Mannschaft braucht " + (regel.minSchuetzen() == regel.maxSchuetzen()
                    ? regel.minSchuetzen() + "" : regel.minSchuetzen() + " bis " + regel.maxSchuetzen())
                    + " Schützen, gemeldet sind " + n + ".");
        }
        if (regel.gleicherVerein() && vereine.stream().map(v -> v == null ? "" : v.trim().toLowerCase()).distinct().count() > 1) {
            m.add("Alle Schützen müssen demselben Verein angehören (SpO 0.7.2.2).");
        }
        if (regel.gleicheKlasse() && klassen.stream().distinct().count() > 1) {
            m.add("Alle Schützen müssen in derselben Wettkampfklasse starten (SpO 0.7.2.2).");
        }
        return m;
    }
}
