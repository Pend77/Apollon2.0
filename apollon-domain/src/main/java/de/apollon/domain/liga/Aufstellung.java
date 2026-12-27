package de.apollon.domain.liga;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Prüft Aufstellung und Meldeliste einer Ligamannschaft. Es sind Hinweise, entscheiden muss der Kampfrichter. */
public final class Aufstellung {

    /**
     * @param auslaender Kennzeichen „A“ (RSB 3.5)
     * @param gesperrt   nach unrechtmäßigem Start für den Rest der Saison disqualifiziert (DSB 1.7, RSB 3.12)
     */
    public record Schuetze(long id, String name, boolean auslaender, boolean gesperrt) {
    }

    /**
     * Ein Einsatz in einer anderen Liga derselben Saison und Bogenart.
     *
     * @param tag   Nummer des Wettkampftages, der Vergleich geht über sie, weil Termine verschoben sein können (RSB-A 3.7)
     * @param datum darf null sein
     */
    public record Einsatz(String liga, String stufe, int tag, LocalDate datum) {
    }

    private Aufstellung() {
    }

    /**
     * Einsatz in mehreren Ligen (RSB-A 3.7): je Wettkampftag nur in einer Liga, und nach zwei Wettkampftagen in einer höheren
     * Liga nicht mehr in einer niedrigeren.
     *
     * @param andere Einsätze des Schützen in anderen Ligen
     */
    public static List<String> pruefeEinsatz(String name, String stufe, int tag, LocalDate datum, List<Einsatz> andere) {
        List<String> h = new ArrayList<>();
        andere.stream().filter(e -> e.tag() == tag).map(Einsatz::liga).distinct()
                .forEach(l -> h.add(name + " steht am " + tag + ". Wettkampftag schon in der Liga " + l + " (Ausschreibung RSB 3.7)."));
        int rang = Ausschreibung.rang(stufe);
        long hoeher = andere.stream().filter(e -> Ausschreibung.rang(e.stufe()) >= 0 && Ausschreibung.rang(e.stufe()) < rang)
                .filter(e -> e.tag() != tag && vorher(e, tag, datum)).map(Einsatz::tag).distinct().count();
        if (hoeher >= Ligaregel.EINSAETZE_HOEHER) {
            h.add(name + " war schon an " + hoeher + " Wettkampftagen in einer höheren Liga dabei und darf hier nicht mehr starten (Ausschreibung RSB 3.7).");
        }
        return h;
    }

    private static boolean vorher(Einsatz e, int tag, LocalDate datum) {
        return e.datum() != null && datum != null ? e.datum().isBefore(datum) : e.tag() < tag;
    }

    /**
     * @param imMatch    Schützen dieses Matches
     * @param schonAmTag wer in den anderen Matches dieses Wettkampftages für die Mannschaft geschossen hat
     */
    public static List<String> pruefe(List<Schuetze> imMatch, Set<Long> schonAmTag) {
        List<String> h = new ArrayList<>();
        if (new HashSet<>(imMatch.stream().map(Schuetze::id).toList()).size() != imMatch.size()) h.add("Ein Schütze steht doppelt in der Aufstellung.");
        if (imMatch.size() != Ligaregel.SCHUETZEN) {
            h.add("Eine Mannschaft schießt mit " + Ligaregel.SCHUETZEN + " Schützen, hier stehen " + imMatch.size() + " (DSB 1.1).");
        }
        if (imMatch.stream().filter(Schuetze::auslaender).count() > 1) h.add("Nur ein Schütze mit „A“ darf im Match stehen (Ligaordnung 3.5).");
        imMatch.stream().filter(Schuetze::gesperrt).forEach(s -> h.add(s.name() + " ist für den Rest der Saison disqualifiziert (DSB 1.7)."));
        Set<Long> tag = new HashSet<>(schonAmTag);
        imMatch.forEach(s -> tag.add(s.id()));
        if (tag.size() > Ligaregel.SCHUETZEN_JE_TAG) {
            h.add("Mit dieser Aufstellung sind es " + tag.size() + " Schützen an diesem Wettkampftag, erlaubt sind "
                    + Ligaregel.SCHUETZEN_JE_TAG + " (DSB 1.1).");
        }
        return h;
    }

    /** Letzter Tag, an dem jemand Mitglied geworden sein darf, um in der Saison zu starten (RSB 3.4). */
    public static LocalDate stichtag(int saison) {
        return LocalDate.of(saison, 9, 30);
    }

    /**
     * Hinweise zur Meldeliste.
     *
     * @param nummer        der wievielte Schütze der Liste
     * @param andererVerein Verein, für den er in derselben Saison und Bogenart schon gemeldet ist, sonst null
     */
    public static List<String> pruefeMeldung(int saison, int nummer, LocalDate gemeldetAm, String andererVerein) {
        List<String> h = new ArrayList<>();
        if (nummer > Ligaregel.MELDELISTE) h.add("Mehr als " + Ligaregel.MELDELISTE + " Schützen, das ist eine Nachmeldung (Ligaordnung 3.8).");
        if (gemeldetAm != null && gemeldetAm.isAfter(stichtag(saison))) {
            h.add("Nach dem 30.09. gemeldet. War der Schütze an diesem Tag schon Mitglied im Verein (Ligaordnung 3.4)?");
        }
        if (andererVerein != null) h.add("In dieser Saison schon für " + andererVerein + " gemeldet (Ligaordnung 3.4).");
        return h;
    }
}
