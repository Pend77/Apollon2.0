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
 * Verlierer derselben Finalrunde teilen sich keinen Platz, sondern werden nach ihrer Setzposition aus der
 * Qualifikation sortiert (Viertelfinale Platz 5 bis 8). Die SpO regelt das nicht, Entscheidung des Anwenders
 * (04_Offene_Fragen Nr. 14).
 */
public final class Endplatzierung {

    public record Zeile(Platzierung quali, Integer platz, boolean ausFinale) {
    }

    private Endplatzierung() {
    }

    private static final Comparator<Zeile> NACH_PLATZ =
            Comparator.comparing(Zeile::platz, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
                    .thenComparing(z -> z.quali().setzposition(), Comparator.nullsLast(Comparator.naturalOrder()));

    /** @param finalPlaetze Teilnehmer-ID zu Platz im Finale. Leer, solange das Finale nicht entschieden ist. */
    public static List<Zeile> zusammenfuehren(List<Platzierung> quali, Map<String, Integer> finalPlaetze) {
        List<Zeile> out = new ArrayList<>();
        for (Platzierung p : quali) {
            Integer f = finalPlaetze.get(p.eintrag().id());
            out.add(new Zeile(p, f != null ? f : p.platz(), f != null));
        }
        out.sort(NACH_PLATZ);
        // Gleicher Finalplatz (Verlierer einer Runde): nach Setzposition aufsteigend durchnummerieren
        for (int i = 0; i < out.size(); ) {
            Zeile z = out.get(i);
            int j = i + 1;
            if (z.ausFinale()) {
                while (j < out.size() && out.get(j).ausFinale() && z.platz().equals(out.get(j).platz())) j++;
                for (int k = i + 1; k < j; k++) {
                    Zeile x = out.get(k);
                    out.set(k, new Zeile(x.quali(), z.platz() + (k - i), true));
                }
            }
            i = j;
        }
        return out;
    }
}
