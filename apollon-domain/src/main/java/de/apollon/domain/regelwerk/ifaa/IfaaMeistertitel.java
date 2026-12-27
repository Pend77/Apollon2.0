package de.apollon.domain.regelwerk.ifaa;

import java.util.Optional;

/**
 * Meistertitel bei Deutschen Meisterschaften der DFBV (Sportordnung 09/2026, 8.1.2 und Begriff „Limit“ in Abschnitt 2):
 * In Halle sowie Feld und Jagd wird ein Einzelstarter nur Meister, wenn er das Limit seiner Wettbewerbsklasse
 * erreicht. Schüler sind ausgenommen. Bei zwei Startern gibt es Gold und Silber, bei dreien Gold, Silber und Bronze.
 * <p>
 * Das Limit trägt das Büro in Station 8 ein ({@code klasse.titel_limit}). Ohne Limit gilt der Titel als vergeben
 * (Annahme). Mitgliedschaft und Starts für andere Verbände (8.1.3) prüft das Büro selbst.
 */
public final class IfaaMeistertitel {

    public enum Medaille { GOLD, SILBER, BRONZE }

    private IfaaMeistertitel() {
    }

    /** true, wenn in dieser Runde das Limit gilt (Halle, Feld und Jagd). */
    public static boolean limitRunde(String runde) {
        return switch (runde) {
            case IfaaRegelwerk.HALLE, IfaaRegelwerk.FELD, IfaaRegelwerk.JAGD -> true;
            default -> false;
        };
    }

    /**
     * Medaille für einen Platz.
     *
     * @param starter Zahl der Starter der Wettbewerbsklasse
     * @param limit   Limit der Klasse oder null, wenn keines festgelegt ist
     */
    public static Optional<Medaille> medaille(String runde, String altersgruppe, int starter, int platz, int ergebnis,
                                              Integer limit) {
        if (platz < 1 || platz > Math.min(3, starter)) return Optional.empty();
        if (starter == 1 && limitRunde(runde) && !IfaaRegelwerk.SCHUELER.equals(altersgruppe)
                && limit != null && ergebnis < limit) {
            return Optional.empty();
        }
        return Optional.of(Medaille.values()[platz - 1]);
    }
}
