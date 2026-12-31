package de.apollon.domain.mannschaft;

import de.apollon.domain.regelwerk.Regelwerk;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Mixed-Teams auf Antrag (04 Nr. 89). SpO 6.5.3.3.2: ein Mixed-Team besteht aus einer Frau und einem Mann. Wer mit wem
 * schießt, sagt die SpO nicht. Das Büro legt die Teams an, Apollon bildet keine von selbst.
 */
public final class Mixedbildung {

    /**
     * Eine Person, die in ein Team kommt.
     *
     * @param vereinId Schlüssel des Vereins, null ohne Verein
     * @param gruppe   Bogenart und Altersklasse, gleicher Schlüssel heißt gleiche Gruppe
     */
    public record Partner(String name, String vereinId, String gruppe, boolean weiblich) {
    }

    private Mixedbildung() {
    }

    /**
     * Prüft ein Team, leer = in Ordnung. SpO 6.5.3.3.2: eine Frau und ein Mann. Gleiche Bogenart und Altersklasse nach
     * 04 Nr. 71, sonst wäre offen, in welchem Finale das Team schießt. Der Verein darf verschieden sein (04 Nr. 89).
     */
    public static List<String> pruefe(List<Partner> team) {
        if (team.size() != 2 || team.get(0).weiblich() == team.get(1).weiblich()) {
            return List.of("Ein Mixed-Team besteht aus einer Frau und einem Mann (SpO 6.5.3.3.2).");
        }
        Partner a = team.get(0);
        Partner b = team.get(1);
        return a.gruppe().equals(b.gruppe()) ? List.of()
                : List.of(a.name() + " und " + b.name() + " brauchen dieselbe Bogenart und Altersklasse.");
    }

    /** Alle gehören zu demselben Verein. Wer keinen hat, gehört auch nicht zum Verein des anderen. */
    public static boolean einVerein(List<Partner> team) {
        return !team.isEmpty() && team.stream().allMatch(p -> p.vereinId() != null && p.vereinId().equals(team.get(0).vereinId()));
    }

    /**
     * SpO 0.7.2.2: Mannschaften kommen aus einem Verein, außer die Ausschreibung erlaubt es anders. Bei einer Meisterschaft
     * nach DSB weist Apollon darauf hin, gesperrt wird das Team nicht (04 Nr. 89).
     */
    public static Optional<String> hinweis(List<Partner> team, Regelwerk regelwerk, boolean meisterschaft) {
        if (regelwerk != Regelwerk.DSB || !meisterschaft || einVerein(team)) return Optional.empty();
        return Optional.of("Die beiden sind nicht aus demselben Verein. Bei einer Meisterschaft geht das nur, "
                + "wenn die Ausschreibung es erlaubt (SpO 0.7.2.2).");
    }

    /** „SV Nord / SV Süd“, ein gemeinsamer Verein nur einmal, null ohne Verein. */
    public static String vereine(List<String> namen) {
        String text = namen.stream().filter(Objects::nonNull).distinct().collect(Collectors.joining(" / "));
        return text.isEmpty() ? null : text;
    }
}
