package de.apollon.domain.meldung;

import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.planung.Wettkampfvorgabe;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * In welcher Klasse wird ein Schütze an die nächste Meisterschaft gemeldet (14 Aufgabe M9, 04 Nr. 74)?
 * <p>
 * Vorschlag ist die geschossene Klasse. Findet die nächste Meisterschaft im neuen Sportjahr statt, zählt das Alter dort
 * (SpO 0.1.5 und 0.7.1). Danach gilt, was das Büro für die Klasse festgelegt hat, weil es sie dort nicht gibt
 * (SpO 0.7.1.1: nächsthöhere Klasse, sonst Herren bzw. Damen).
 */
public final class Meldeklasse {

    /**
     * @param wechsel  Hinweis zum Sportjahr, null ohne Wechsel
     * @param vergleich Hinweis, wenn Entfernung oder Auflage dort andere sind, sonst null
     */
    public record Ergebnis(Klassenkennung klasse, String name, String wechsel, String vergleich) {
    }

    private Meldeklasse() {
    }

    /** Ab Oktober liegt die nächste Meisterschaft meist im neuen Sportjahr. Nur ein Vorschlag, das Büro entscheidet. */
    public static int sportjahrVorschlag(LocalDate turnier, int sportjahr) {
        return turnier.getMonthValue() >= 10 && sportjahr == turnier.getYear() ? sportjahr + 1 : sportjahr;
    }

    /**
     * Altersgruppen, in denen eine Klasse weitergemeldet werden kann, die eigene zuerst, dann nach der Regel zum
     * Ausweichen. Nennt das Regelwerk keine Reihenfolge, sind es alle anderen.
     */
    public static List<String> wahl(Regelwerksdefinition r, Runde runde, Klassenkennung k) {
        List<String> hoeher = r.naechsthoehere(k.altersgruppe());
        List<String> da = r.katalog(runde, null).stream().map(w -> w.kennung())
                .filter(x -> x.bogenklasse().equals(k.bogenklasse())).map(Klassenkennung::altersgruppe).distinct().toList();
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        out.add(k.altersgruppe());
        (hoeher.isEmpty() ? da : hoeher).stream().filter(da::contains).forEach(out::add);
        return List.copyOf(out);
    }

    /**
     * @param geschossen Klasse, in der er in diesem Turnier geschossen hat
     * @param sportjahr  Sportjahr dieses Turniers
     * @param naechstes  Sportjahr der nächsten Meisterschaft
     * @param als        vom Büro festgelegte Altersgruppe je Klasse dieses Turniers, ohne Eintrag dieselbe
     */
    public static Ergebnis ermittle(Regelwerksdefinition r, Runde runde, Klassenkennung geschossen, Geschlecht person,
                                    LocalDate geburt, int sportjahr, int naechstes, Map<Klassenkennung, String> als) {
        Klassenkennung k = geschossen;
        String wechsel = null;
        if (geburt != null && naechstes != sportjahr) {
            var alt = r.altersgruppe(geburt, LocalDate.of(sportjahr, 1, 1), false);
            var neu = r.altersgruppe(geburt, LocalDate.of(naechstes, 1, 1), false);
            // Wer in einer anderen Klasse als seiner eigenen gestartet ist, bleibt in der gewählten
            if (alt.schluessel().equals(geschossen.altersgruppe()) && !neu.schluessel().equals(alt.schluessel())) {
                Optional<Klassenkennung> ziel = finde(r, runde, geschossen, neu.schluessel(), person);
                if (ziel.isPresent()) {
                    k = ziel.get();
                    wechsel = "wechselt mit dem Sportjahr von " + alt.name(person) + " zu " + neu.name(person);
                }
            }
        }
        String fest = als.get(k);
        if (fest != null) k = finde(r, runde, k, fest, person).orElse(k);
        return new Ergebnis(k, r.klasse(runde, k).name(), wechsel, vergleich(r, runde, geschossen, k));
    }

    /** Klasse mit demselben Bogen in einer anderen Altersgruppe, getrennt nach Geschlecht oder gemischt. */
    private static Optional<Klassenkennung> finde(Regelwerksdefinition r, Runde runde, Klassenkennung k, String altersgruppe,
                                                  Geschlecht person) {
        if (k.altersgruppe().equals(altersgruppe)) return Optional.of(k);
        List<Klassenkennung> da = r.katalog(runde, null).stream().map(w -> w.kennung())
                .filter(x -> x.bogenklasse().equals(k.bogenklasse()) && x.altersgruppe().equals(altersgruppe)).toList();
        return da.stream().filter(x -> x.geschlecht() == person).findFirst()
                .or(() -> da.stream().filter(x -> x.geschlecht() == Geschlecht.GEMISCHT).findFirst());
    }

    /** Die Vorleistung bleibt das geschossene Ergebnis. War die Aufgabe eine andere, sind die Ringe nicht vergleichbar. */
    static String vergleich(Regelwerksdefinition r, Runde runde, Klassenkennung geschossen, Klassenkennung neu) {
        if (geschossen.equals(neu)) return null;
        Optional<Wettkampfvorgabe> a = r.vorgabe(runde, geschossen, true);
        Optional<Wettkampfvorgabe> b = r.vorgabe(runde, neu, true);
        if (a.isPresent() && b.isPresent()) {
            boolean weite = a.get().entfernungMeter() != b.get().entfernungMeter();
            // Ist dieselbe Auflage in beiden Klassen erlaubt, ist die Aufgabe gleich
            boolean auflage = a.get().auflage() != b.get().auflage()
                    && java.util.Collections.disjoint(r.auflagen(runde, geschossen, true), r.auflagen(runde, neu, true));
            if (!weite && !auflage) return null;
            String text = weite ? "geschossen auf " + a.get().entfernungMeter() + " m, dort sind es " + b.get().entfernungMeter() + " m"
                    : "geschossen auf " + a.get().auflage().kurz() + ", dort ist es " + b.get().auflage().kurz();
            return text + ". Die Ringe sind nicht vergleichbar";
        }
        var p = r.pflock(runde, geschossen);
        var q = r.pflock(runde, neu);
        if (p.isPresent() && q.isPresent() && p.get() != q.get()) {
            return "geschossen vom Pflock " + p.get().bezeichnung() + ", dort ist es " + q.get().bezeichnung()
                    + ". Die Ringe sind nicht vergleichbar";
        }
        return null;
    }
}
