package de.apollon.domain.altdaten;

import de.apollon.domain.altdaten.Altturnier.Starter;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.wertung.Rangliste;
import de.apollon.domain.wertung.Wertungseintrag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Probe nach 14 M15 Punkt 6: Plätze des alten Apollon gegen die von Apollon Neu. Das alte Apollon sortiert nach Ringen,
 * dann nach dem Wert aus Stechen und Los, dann nach den beiden Zählern (Handbuch 16).
 */
public final class Altvergleich {

    /** @param platzAlt null ohne Ergebnis */
    public record Platz(Starter starter, Integer platzAlt, Integer platzNeu, String grund) {
        public boolean gleich() {
            return java.util.Objects.equals(platzAlt, platzNeu);
        }
    }

    private static final Comparator<Starter> ALT = Comparator.comparingInt((Starter s) -> s.alteSumme().ringe())
            .thenComparingDouble(Starter::gleich)
            .thenComparingInt(s -> s.alteSumme().zaehler1())
            .thenComparingInt(s -> s.alteSumme().zaehler2()).reversed();

    private Altvergleich() {
    }

    /** Klassen in der Reihenfolge der alten Klassennummer, die Schützen nach neuem Platz. */
    public static Map<Klassenkennung, List<Platz>> vergleiche(Turniertyp typ, List<Starter> starter) {
        Map<Klassenkennung, List<Starter>> jeKlasse = new LinkedHashMap<>();
        starter.stream().sorted(Comparator.comparingInt(Starter::klassennummer))
                .forEach(s -> jeKlasse.computeIfAbsent(s.klasse().kennung(), k -> new ArrayList<>()).add(s));
        Map<Klassenkennung, List<Platz>> out = new LinkedHashMap<>();
        jeKlasse.forEach((k, liste) -> out.put(k, klasse(typ, liste)));
        return out;
    }

    private static List<Platz> klasse(Turniertyp typ, List<Starter> liste) {
        List<Starter> sortiert = liste.stream().filter(Starter::angetreten).sorted(ALT).toList();
        Map<Starter, Integer> alt = new HashMap<>();
        for (int i = 0; i < sortiert.size(); i++) {
            boolean wieVorher = i > 0 && ALT.compare(sortiert.get(i - 1), sortiert.get(i)) == 0;
            alt.put(sortiert.get(i), wieVorher ? alt.get(sortiert.get(i - 1)) : i + 1);
        }
        boolean entschieden = liste.stream().anyMatch(s -> s.gleich() != 0);
        List<Wertungseintrag> neu = new ArrayList<>();
        for (int i = 0; i < liste.size(); i++) {
            neu.add(Wertungseintrag.von(String.valueOf(i), liste.get(i).angetreten() ? liste.get(i).summe() : null));
        }
        return Rangliste.berechne(typ.schema(), neu).stream().map(p -> {
            Starter s = liste.get(Integer.parseInt(p.eintrag().id()));
            Integer platzAlt = alt.get(s);
            String grund = java.util.Objects.equals(platzAlt, p.platz()) ? null : grund(typ, liste, s, entschieden);
            return new Platz(s, platzAlt, p.platz(), grund);
        }).toList();
    }

    private static String grund(Turniertyp typ, List<Starter> liste, Starter s, boolean entschieden) {
        if (liste.stream().anyMatch(x -> x.angetreten() && x.summe().ringe() != x.alteSumme().ringe())) {
            return "Im alten Apollon passt eine Summe nicht zu den Durchgängen.";
        }
        if (entschieden && liste.stream().anyMatch(x -> x.gleich() != 0 && x.alteSumme().ringe() == s.alteSumme().ringe())) {
            return "Im alten Apollon entschied Stechen oder Los.";
        }
        if (typ == Turniertyp.DREI_D) return "Im alten Apollon entschieden die 8er.";
        return "Die Zähler der Durchgänge ergeben eine andere Summe als im alten Apollon.";
    }
}
