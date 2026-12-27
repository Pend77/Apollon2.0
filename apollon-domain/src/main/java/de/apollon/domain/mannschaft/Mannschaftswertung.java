package de.apollon.domain.mannschaft;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Ergebnisvergleich;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Mannschaftswertung. Die Regel (SpO oder frei) bestimmt Größe und Anzahl gewerteter Schützen.
 * Es zählen die besten {@code min(regel.gewertet(), Mannschaftsgröße)} Ergebnisse. Ein Schütze ohne Ergebnis
 * wird wie ein Streichergebnis behandelt. Die Mannschaft platzt erst, wenn weniger Ergebnisse vorliegen,
 * als zählen müssen.
 * SpO 0.7.2.2: 3 Schützen, alle zählen, also platzt sie schon beim ersten fehlenden Ergebnis (nur komplette
 * Mannschaften). Freie Regel (Entscheidung des Anwenders, 06_Umsetzung_Review Aufgabe 1): 2 bis 4 Schützen,
 * beste 3 zählen, eine Zweiermannschaft wird mit beiden Ergebnissen gewertet.
 */
public final class Mannschaftswertung {

    public record Mitglied(String id, Ergebnis ergebnis) {
    }

    private Mannschaftswertung() {
    }

    public static Mannschaftsergebnis werte(List<Mitglied> mitglieder, Mannschaftsregel regel, Ergebnisvergleich schema) {
        if (mitglieder.size() < regel.minSchuetzen() || mitglieder.size() > regel.maxSchuetzen()) {
            throw new IllegalArgumentException("Eine Mannschaft hat hier " + regel.minSchuetzen() + " bis "
                    + regel.maxSchuetzen() + " Schützen, nicht " + mitglieder.size() + ".");
        }
        int anzahl = Math.min(regel.gewertet(), mitglieder.size());
        List<Mitglied> mitErgebnis = new ArrayList<>(mitglieder.stream().filter(m -> m.ergebnis() != null).toList());
        if (mitErgebnis.size() < anzahl) {
            return new Mannschaftsergebnis(Mannschaftsergebnis.Status.GEPLATZT, null, List.of(), List.of());
        }
        mitErgebnis.sort(Comparator.comparing(Mitglied::ergebnis, schema.besteZuerst()));
        Ergebnis summe = Ergebnis.NULL;
        List<String> gew = new ArrayList<>();
        List<String> str = new ArrayList<>();
        for (int i = 0; i < mitErgebnis.size(); i++) {
            if (i < anzahl) {
                summe = summe.plus(mitErgebnis.get(i).ergebnis());
                gew.add(mitErgebnis.get(i).id());
            } else {
                str.add(mitErgebnis.get(i).id());
            }
        }
        mitglieder.stream().filter(m -> m.ergebnis() == null).forEach(m -> str.add(m.id()));
        return new Mannschaftsergebnis(Mannschaftsergebnis.Status.GEWERTET, summe, gew, str);
    }

    /**
     * Zwischenstand für die Liveanzeige eines reinen Mannschaftsturniers (07 H2): Es zählen die besten Ergebnisse von
     * denen, die schon begonnen haben, höchstens so viele, wie am Ende zählen. Keine amtliche Wertung.
     *
     * @return null, solange niemand begonnen hat
     */
    public static Ergebnis zwischenstand(List<Mitglied> mitglieder, Mannschaftsregel regel, Ergebnisvergleich schema) {
        return mitglieder.stream().map(Mitglied::ergebnis).filter(java.util.Objects::nonNull)
                .sorted(schema.besteZuerst()).limit(regel.gewertet()).reduce(Ergebnis::plus).orElse(null);
    }

    /**
     * Prüft die Zusammensetzung beim Melden (Wizard 2).
     *
     * @param vereine je Mitglied der Verein
     * @param klassen je Mitglied die Wettkampfklasse
     */
    public static List<String> pruefeZusammensetzung(Mannschaftsregel regel, List<String> vereine, List<String> klassen) {
        return pruefeZusammensetzung(regel, vereine, klassen,
                "Alle Schützen müssen in derselben Wettkampfklasse starten (SpO 0.7.2.2).");
    }

    /**
     * Wie {@link #pruefeZusammensetzung(Mannschaftsregel, List, List)}, aber mit den Mannschaftsgruppen des Regelwerks
     * statt der Klassen (DBSV WKO 1.13: Frauen und Männer einer Altersstufe gemeinsam).
     *
     * @param gruppen       je Mitglied der Schlüssel der Mannschaftsgruppe
     * @param gruppenFehler Meldung, wenn die Gruppen verschieden sind
     */
    public static List<String> pruefeZusammensetzung(Mannschaftsregel regel, List<String> vereine, List<String> gruppen,
                                                     String gruppenFehler) {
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
        if (regel.gleicheKlasse() && gruppen.stream().distinct().count() > 1) {
            m.add(gruppenFehler);
        }
        return m;
    }
}
