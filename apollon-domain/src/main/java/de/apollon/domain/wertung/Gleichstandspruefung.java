package de.apollon.domain.wertung;

import de.apollon.domain.model.Ergebnisvergleich;
import de.apollon.domain.regelwerk.Gleichstandsregel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Findet Stech- und Losfälle einer Klasse (Apollon Handbuch 11 und 16.1).
 */
public final class Gleichstandspruefung {

    private Gleichstandspruefung() {
    }

    /**
     * Stechen ist nötig, wenn Schützen mit gleicher Ringzahl auf beiden Seiten der Finalgrenze liegen.
     * SpO 6.4.3.1.1 und 6.5.3.1.1: Alle ergebnisgleichen Schützen stechen, unabhängig von 10ern, 9ern oder X.
     * Geht es um mehrere Plätze, kommen so viele weiter, wie Plätze frei sind.
     *
     * @param finalGroesse Anzahl Finalplätze (4, 8, 16, 32). 0 = kein Finale, also kein Stechen.
     */
    public static List<Gleichstandsfall> stechen(List<Wertungseintrag> klasse, int finalGroesse) {
        List<Gleichstandsfall> faelle = new ArrayList<>();
        List<Wertungseintrag> mit = klasse.stream().filter(Wertungseintrag::hatErgebnis)
                .sorted(Comparator.comparingInt((Wertungseintrag e) -> e.ergebnis().ringe()).reversed())
                .toList();
        if (finalGroesse <= 0 || mit.size() <= finalGroesse) return faelle;
        int grenzRinge = mit.get(finalGroesse - 1).ergebnis().ringe();
        if (mit.get(finalGroesse).ergebnis().ringe() != grenzRinge) return faelle;
        List<Wertungseintrag> beteiligte = mit.stream().filter(e -> e.ergebnis().ringe() == grenzRinge).toList();
        int plaetze = finalGroesse - (int) mit.stream().filter(e -> e.ergebnis().ringe() > grenzRinge).count();
        // Erledigt, wenn alle einen Wert haben und genau so viele weiterkommen, wie Plätze frei sind
        boolean erledigt = beteiligte.stream().allMatch(e -> e.stechen() > 0)
                && beteiligte.stream().filter(e -> e.stechen() == WEITER).count() == plaetze;
        faelle.add(new Gleichstandsfall(Gleichstandsfall.Art.STECHEN, beteiligte, erledigt, plaetze));
        return faelle;
    }

    /** Stechwert für den, der weiterkommt. Wer ausscheidet, bekommt {@link #AUSGESCHIEDEN}. */
    public static final int WEITER = 2;
    public static final int AUSGESCHIEDEN = 1;

    /**
     * Übersetzt "Wer kommt weiter?" in Stechwerte. SpO 6.4.3.1.1 und 6.5.3.1.1: Das Stechen entscheidet nur,
     * wer weiterkommt. Innerhalb der Weitergekommenen und innerhalb der Ausgeschiedenen gilt danach wieder die
     * normale Reihenfolge (Zähler, für die Setzposition das Los), siehe {@link Rangliste#ohneLos}.
     */
    public static Map<String, Integer> stechenWerte(List<String> beteiligte, Set<String> weiter) {
        Map<String, Integer> werte = new HashMap<>();
        for (String id : beteiligte) werte.put(id, weiter.contains(id) ? WEITER : AUSGESCHIEDEN);
        return werte;
    }

    /**
     * Los ist nötig, wenn zwei oder mehr Schützen in allen Werten gleich sind und die Klasse ein Finale hat.
     * SpO 6.4.3.1.1 und 6.5.3.1.1: Das Los entscheidet nur die Rangfolge für die Auswahltabelle.
     * In der Ergebnisliste bleiben die Schützen gleichwertig.
     */
    public static List<Gleichstandsfall> los(List<Wertungseintrag> klasse, Ergebnisvergleich schema) {
        var vergleich = Rangliste.ohneLos(schema);
        List<Wertungseintrag> sortiert = new ArrayList<>(klasse.stream().filter(Wertungseintrag::hatErgebnis).toList());
        sortiert.sort(vergleich);
        List<Gleichstandsfall> faelle = new ArrayList<>();
        int i = 0;
        while (i < sortiert.size()) {
            int j = i + 1;
            while (j < sortiert.size() && vergleich.compare(sortiert.get(i), sortiert.get(j)) == 0) j++;
            if (j - i > 1) {
                List<Wertungseintrag> gruppe = List.copyOf(sortiert.subList(i, j));
                Set<Integer> werte = new HashSet<>();
                boolean erledigt = gruppe.stream().allMatch(e -> e.los() > 0 && werte.add(e.los()));
                faelle.add(new Gleichstandsfall(Gleichstandsfall.Art.LOS, gruppe, erledigt));
            }
            i = j;
        }
        return faelle;
    }

    /**
     * K.O.-Runde (DFBV 7.1.4 und 7.2): Sind Schützen nach Ringen und allen Zählern gleich, schießen sie eine Passe
     * auf Spot, danach wird gestochen. Erst dann sind sie gleichrangig (7.1.5).
     * Annahme: nur um die Plätze 1 bis {@code bisPlatz} (Vorschlag 3, die Medaillen), weil die Platzierung
     * dahinter nichts entscheidet. Das Ergebnis trägt W6 wie ein Stechen ein ({@link #reihenfolgeZuWerten}).
     *
     * @param regel Gleichstandsregel mit {@link Gleichstandsregel.Sonderverfahren#KO_RUNDE}, sonst keine Fälle
     */
    public static List<Gleichstandsfall> koRunde(List<Wertungseintrag> klasse, Gleichstandsregel regel, int bisPlatz) {
        List<Gleichstandsfall> faelle = new ArrayList<>();
        if (regel.sonderverfahren() != Gleichstandsregel.Sonderverfahren.KO_RUNDE) return faelle;
        // Gleich heißt hier: gleiche Ringe und Zähler, das Ergebnis der K.O.-Runde zählt nicht mit
        Comparator<Wertungseintrag> ohneKo = (a, b) -> regel.vergleiche(b.ergebnis(), a.ergebnis());
        List<Wertungseintrag> sortiert = new ArrayList<>(klasse.stream().filter(Wertungseintrag::hatErgebnis).toList());
        sortiert.sort(ohneKo);
        int i = 0;
        while (i < sortiert.size() && i < bisPlatz) {
            int j = i + 1;
            while (j < sortiert.size() && ohneKo.compare(sortiert.get(i), sortiert.get(j)) == 0) j++;
            if (j - i > 1) {
                List<Wertungseintrag> gruppe = List.copyOf(sortiert.subList(i, j));
                Set<Integer> werte = new HashSet<>();
                boolean erledigt = gruppe.stream().allMatch(e -> e.stechen() > 0 && werte.add(e.stechen()));
                faelle.add(new Gleichstandsfall(Gleichstandsfall.Art.KO_RUNDE, gruppe, erledigt, j - i));
            }
            i = j;
        }
        return faelle;
    }

    /**
     * Übersetzt die Antwort "Wer hat gewonnen?" in Sortierwerte.
     * Der Erste bekommt den höchsten Wert, der Letzte eine 1 (wie in Apollon).
     */
    public static Map<String, Integer> reihenfolgeZuWerten(List<String> idsBesterZuerst) {
        Map<String, Integer> werte = new HashMap<>();
        int n = idsBesterZuerst.size();
        for (int k = 0; k < n; k++) werte.put(idsBesterZuerst.get(k), n - k);
        return werte;
    }

    /**
     * Entscheidet Losfälle per Zufall (Vorgabe: bei völlig gleichen Werten entscheidet der Zufall,
     * damit die Setzliste für das Finale eindeutig ist). Bereits erledigte Fälle bleiben unverändert.
     * Der Aufrufer protokolliert Zeitpunkt und Ergebnis, damit die Auslosung nachvollziehbar bleibt.
     *
     * @return Loswerte je Teilnehmer-ID, höher ist besser
     */
    public static Map<String, Integer> lose(List<Gleichstandsfall> faelle, Random zufall) {
        Map<String, Integer> werte = new HashMap<>();
        for (Gleichstandsfall f : faelle) {
            if (f.art() != Gleichstandsfall.Art.LOS || f.erledigt()) continue;
            List<String> ids = new ArrayList<>(f.beteiligte().stream().map(Wertungseintrag::id).toList());
            Collections.shuffle(ids, zufall);
            werte.putAll(reihenfolgeZuWerten(ids));
        }
        return werte;
    }
}
