package de.apollon.domain.finale;

import de.apollon.domain.wertung.Platzierung;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Endgültige Plätze einer Klasse mit Finale (Wizard 8 Ergebnisliste):
 * Wer im Finale war, bekommt seinen Platz aus dem Finale. Alle anderen behalten den Platz aus der Qualifikation,
 * der ohnehin hinter dem Finalfeld liegt.
 */
public final class Endplatzierung {

    public record Zeile(Platzierung quali, Integer platz, boolean ausFinale) {
    }

    private Endplatzierung() {
    }

    /** @param finalPlaetze Teilnehmer-ID zu Platz im Finale. Leer, solange das Finale nicht entschieden ist. */
    public static List<Zeile> zusammenfuehren(List<Platzierung> quali, Map<String, Integer> finalPlaetze) {
        List<Zeile> out = new ArrayList<>();
        for (Platzierung p : quali) {
            Integer f = finalPlaetze.get(p.eintrag().id());
            out.add(new Zeile(p, f != null ? f : p.platz(), f != null));
        }
        out.sort(Comparator.comparing(Zeile::platz, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(z -> z.quali().setzposition(), Comparator.nullsLast(Comparator.naturalOrder())));
        return out;
    }
}
