package de.apollon.domain.planung;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Verteilt Schützen ohne Startgruppe auf alle Startgruppen (14 M22 Fund P2). Anforderung des Anwenders, keine Regel
 * einer Sportordnung.
 * <ul>
 *     <li>Alle Startgruppen werden gleich voll, höchstens bis zur Zahl ihrer Plätze.</li>
 *     <li>Eine Klasse bleibt zusammen, solange sie in eine Startgruppe passt. Muss sie geteilt werden, bleiben Schützen
 *     eines Vereins beieinander.</li>
 *     <li>Wer zweimal startet, z. B. mit zwei Bögen, kommt in verschiedene Startgruppen.</li>
 *     <li>Reichen die Plätze nicht, fällt niemand weg. Die Startgruppen laufen dann gleichmäßig über.</li>
 * </ul>
 */
public final class Startgruppenverteilung {

    /** @param verein darf null sein */
    public record Start(String id, String klasse, String person, String verein) {
    }

    /** Ein Start, der seine Startgruppe schon hat. */
    public record Belegt(int startgruppe, String klasse, String person) {
    }

    private final int[] zahl;
    private final List<Set<String>> klassen = new ArrayList<>();
    private final List<Set<String>> personen = new ArrayList<>();
    private final int plaetze;
    private final int anteil;

    private Startgruppenverteilung(int neue, List<Belegt> vorhanden, int gruppen, int plaetze) {
        this.zahl = new int[gruppen];
        this.plaetze = plaetze;
        this.anteil = Math.min(plaetze, (neue + vorhanden.size() + gruppen - 1) / gruppen);
        for (int g = 0; g < gruppen; g++) {
            klassen.add(new HashSet<>());
            personen.add(new HashSet<>());
        }
        for (Belegt b : vorhanden) {
            if (b.startgruppe() >= 1 && b.startgruppe() <= gruppen) eintragen(b.startgruppe() - 1, b.klasse(), b.person());
        }
    }

    /**
     * @param plaetze Plätze je Startgruppe
     * @return Startgruppe (ab 1) je {@link Start#id}
     */
    public static Map<String, Integer> verteile(List<Start> neue, List<Belegt> vorhanden, int gruppen, int plaetze) {
        if (gruppen < 1 || plaetze < 1) throw new IllegalArgumentException("Startgruppen und Plätze müssen mindestens 1 sein.");
        Startgruppenverteilung v = new Startgruppenverteilung(neue.size(), vorhanden, gruppen, plaetze);
        Map<String, List<Start>> jeKlasse = new LinkedHashMap<>();
        neue.forEach(s -> jeKlasse.computeIfAbsent(s.klasse(), k -> new ArrayList<>()).add(s));
        List<List<Start>> grosseZuerst = new ArrayList<>(jeKlasse.values());
        grosseZuerst.sort(Comparator.comparingInt((List<Start> l) -> l.size()).reversed());
        Map<String, Integer> plan = new LinkedHashMap<>();
        for (List<Start> klasse : grosseZuerst) {
            klasse.sort(Comparator.comparing(Start::verein, Comparator.nullsLast(Comparator.naturalOrder())));
            int g = -1;
            for (Start s : klasse) {
                if (g < 0 || v.zahl[g] >= v.anteil) g = v.gruppe(s.klasse(), null);
                int ziel = v.personen.get(g).contains(s.person()) ? v.gruppe(s.klasse(), s.person()) : g;
                v.eintragen(ziel, s.klasse(), s.person());
                plan.put(s.id(), ziel + 1);
            }
        }
        return plan;
    }

    private void eintragen(int g, String klasse, String person) {
        zahl[g]++;
        klassen.get(g).add(klasse);
        personen.get(g).add(person);
    }

    /**
     * Die beste Startgruppe: zuerst ohne einen anderen Start der Person, dann mit Platz im gerechten Anteil, dann mit
     * Platz überhaupt, dann eine, in der die Klasse schon schießt, dann die leerste.
     */
    private int gruppe(String klasse, String person) {
        int beste = 0;
        for (int g = 1; g < zahl.length; g++) if (rang(g, klasse, person) < rang(beste, klasse, person)) beste = g;
        return beste;
    }

    private long rang(int g, String klasse, String person) {
        long r = person != null && personen.get(g).contains(person) ? 1 : 0;
        r = r * 2 + (zahl[g] >= anteil ? 1 : 0);
        r = r * 2 + (zahl[g] >= plaetze ? 1 : 0);
        // Über dem Anteil zählt nur noch, dass die Gruppen gleich voll bleiben
        r = r * 2 + (zahl[g] < anteil && !klassen.get(g).contains(klasse) ? 1 : 0);
        return r * 1_000_000 + zahl[g];
    }
}
