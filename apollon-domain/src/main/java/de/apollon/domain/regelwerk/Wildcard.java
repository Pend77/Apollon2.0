package de.apollon.domain.regelwerk;

import java.util.List;

/**
 * Wildcard für die höhere Klasse (DBSV WKO 1.11.2): Wird eine Klasse nicht eröffnet und schießt die höhere andere
 * Entfernungen oder Auflagen, dürfen die beiden Besten der nicht eröffneten Klasse auf Wunsch dort starten.
 */
public final class Wildcard {

    /** So viele Wildcards gibt es je nicht eröffneter Klasse. */
    public static final int JE_KLASSE = 2;

    /**
     * @param vorleistung Ringe aus der Meldung, null = unbekannt
     * @param hat         startet schon mit einer Wildcard in der höheren Klasse
     */
    public record Bewerber(long id, Integer vorleistung, boolean hat) {
    }

    private Wildcard() {
    }

    /**
     * Wer darf noch eine Wildcard bekommen? Vom Anwender bestätigt (04 Nr. 93): „Die Besten“ sind die mit der höchsten Vorleistung.
     * Bei gleicher Vorleistung kommen alle Gleichen in Frage, ebenso jeder ohne bekannte Vorleistung, dann entscheidet
     * das Büro. Verzichtet einer der beiden, rückt niemand nach.
     */
    public static List<Long> berechtigt(List<Bewerber> alle) {
        if (alle.stream().filter(Bewerber::hat).count() >= JE_KLASSE) return List.of();
        return alle.stream().filter(b -> !b.hat())
                .filter(b -> b.vorleistung() == null || alle.stream()
                        .filter(x -> x.vorleistung() != null && x.vorleistung() > b.vorleistung()).count() < JE_KLASSE)
                .map(Bewerber::id).toList();
    }
}
