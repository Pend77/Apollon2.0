package de.apollon.domain.finale;

import java.util.List;

/**
 * Wann ein Finalmatch beginnen darf (07_Neue_Anforderungen D3 Server Punkt 5, 04_Offene_Fragen Nr. 38 und 40).
 * Die Matches davor müssen amtlich sein: Zettel erfasst und von allen unterschrieben. Eine Aushangfrist wie vor dem
 * ersten Finalmatch gibt es zwischen den Finalrunden nicht. Der Sieger rückt im Baum trotzdem schon vorläufig nach,
 * damit Monitor und Laufleiste aktuell sind.
 */
public final class Finalfreigabe {

    /**
     * @param nummer Rundenname und Nummer des Matches davor, z. B. „Viertelfinale, Match 2“
     * @param status sein Status
     */
    public record Vorgaenger(String nummer, Matchstatus status) {
    }

    private Finalfreigabe() {
    }

    /**
     * @param vorgaenger die Matches, aus denen die Seiten dieses Matches kommen. Leer in der ersten Runde.
     * @return null, wenn das Match beginnen darf, sonst der Grund als Satz für die Oberfläche
     */
    public static String grund(List<Vorgaenger> vorgaenger) {
        List<String> offen = vorgaenger.stream().filter(v -> !v.status().amtlich()).map(Vorgaenger::nummer).toList();
        if (offen.isEmpty()) return null;
        return "Dieses Match beginnt erst, wenn der Zettel von " + String.join(" und ", offen)
                + " erfasst und von allen unterschrieben ist.";
    }
}
