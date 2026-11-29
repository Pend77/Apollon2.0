package de.apollon.domain.planung;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Verteilt Schützen auf Scheiben (portiert aus der Wettkampf App).
 * Eine "Einheit" sind Schützen, die auf dieselbe Auflage und Entfernung schießen
 * (in der Regel eine Klasse). Jede Einheit beginnt auf einer neuen Scheibe.
 * Die Scheiben einer Einheit werden gleichmäßig gefüllt.
 */
public final class Scheibenplan {

    public enum Verteilung {
        /** Zufällig, Schützen eines Vereins möglichst auf verschiedenen Scheiben. */
        AUSLOSEN_VEREINE_TRENNEN,
        /** In der gemeldeten Reihenfolge. */
        MELDEREIHENFOLGE
    }

    public record Schuetze(String id, String verein, String einheit) {
    }

    public record Plan(Map<String, Startplatz> plaetze, int letzteScheibe) {
        public int anzahlScheiben(int startScheibe) {
            return letzteScheibe - startScheibe + 1;
        }
    }

    private static final char[] POSITIONEN = {'A', 'B', 'C', 'D', 'E', 'F'};

    private Scheibenplan() {
    }

    public static Plan erstelle(List<Schuetze> schuetzen, int proScheibe, int startScheibe,
                                Verteilung verteilung, Random zufall) {
        int m = Math.max(1, Math.min(6, proScheibe));
        Map<String, List<Schuetze>> einheiten = new LinkedHashMap<>();
        for (Schuetze s : schuetzen) einheiten.computeIfAbsent(s.einheit(), k -> new ArrayList<>()).add(s);

        Map<String, Startplatz> plaetze = new HashMap<>();
        int scheibe = startScheibe;
        for (List<Schuetze> mitglieder : einheiten.values()) {
            int n = mitglieder.size();
            int anzahl = (n + m - 1) / m;
            int basis = n / anzahl;
            int rest = n % anzahl;
            int[] groessen = new int[anzahl];
            for (int i = 0; i < anzahl; i++) groessen[i] = basis + (i < rest ? 1 : 0);
            int[] belegt = new int[anzahl];

            if (verteilung == Verteilung.MELDEREIHENFOLGE) {
                int idx = 0;
                for (Schuetze s : mitglieder) {
                    while (belegt[idx] >= groessen[idx]) idx++;
                    plaetze.put(s.id(), new Startplatz(scheibe + idx, POSITIONEN[belegt[idx]++]));
                }
            } else {
                // reihum verteilen, damit Vereinskollegen auf verschiedene Scheiben kommen
                int zeiger = zufall.nextInt(anzahl);
                for (Schuetze s : reihenfolgeVereineGetrennt(mitglieder, zufall)) {
                    int idx = naechsteFreie(belegt, groessen, zeiger % anzahl);
                    plaetze.put(s.id(), new Startplatz(scheibe + idx, POSITIONEN[belegt[idx]++]));
                    zeiger = idx + 1;
                }
            }
            scheibe += anzahl;
        }
        return new Plan(plaetze, scheibe - 1);
    }

    /** Ein schon vergebener Platz mit der Einheit (Entfernung und Auflage) des Schützen darauf. */
    public record Belegung(Startplatz platz, String einheit) {
    }

    /**
     * Nachmeldungen einteilen, ohne die bestehende Einteilung zu ändern (Wizard 3 nach der Automatik).
     * Jeder neue Schütze kommt auf die niedrigste Scheibe, auf der nur seine Einheit schießt und noch Platz ist.
     * Sonst bekommt er eine neue Scheibe hinter der letzten.
     */
    public static Map<String, Startplatz> ergaenze(List<Schuetze> neue, List<Belegung> vorhanden, int proScheibe) {
        int m = Math.max(1, Math.min(6, proScheibe));
        Map<Integer, List<Belegung>> jeScheibe = new java.util.TreeMap<>();
        for (Belegung b : vorhanden) jeScheibe.computeIfAbsent(b.platz().scheibe(), k -> new ArrayList<>()).add(b);
        Map<String, Startplatz> out = new LinkedHashMap<>();
        for (Schuetze s : neue) {
            Integer ziel = null;
            for (var e : jeScheibe.entrySet()) {
                boolean gleicheEinheit = e.getValue().stream().allMatch(b -> b.einheit().equals(s.einheit()));
                if (gleicheEinheit && e.getValue().size() < m) { ziel = e.getKey(); break; }
            }
            if (ziel == null) ziel = jeScheibe.isEmpty() ? 1 : ((java.util.TreeMap<Integer, List<Belegung>>) jeScheibe).lastKey() + 1;
            List<Belegung> belegt = jeScheibe.computeIfAbsent(ziel, k -> new ArrayList<>());
            char pos = 'A';
            while (true) {
                char p = pos;
                if (belegt.stream().noneMatch(b -> b.platz().position() == p)) break;
                pos++;
            }
            Startplatz platz = new Startplatz(ziel, pos);
            belegt.add(new Belegung(platz, s.einheit()));
            out.put(s.id(), platz);
        }
        return out;
    }

    private static int naechsteFreie(int[] belegt, int[] groessen, int start) {
        int n = belegt.length;
        for (int k = 0; k < n; k++) {
            int idx = (start + k) % n;
            if (belegt[idx] < groessen[idx]) return idx;
        }
        throw new IllegalStateException("Kein freier Platz");
    }

    private static List<Schuetze> reihenfolgeVereineGetrennt(List<Schuetze> mitglieder, Random zufall) {
        Map<String, List<Schuetze>> jeVerein = new LinkedHashMap<>();
        for (Schuetze s : mitglieder) {
            String key = s.verein() == null ? "" : s.verein().trim().toLowerCase(Locale.GERMAN);
            jeVerein.computeIfAbsent(key, k -> new ArrayList<>()).add(s);
        }
        List<List<Schuetze>> vereine = new ArrayList<>(jeVerein.values());
        Collections.shuffle(vereine, zufall);
        vereine.sort((a, b) -> b.size() - a.size());
        List<Schuetze> reihenfolge = new ArrayList<>();
        for (List<Schuetze> v : vereine) {
            List<Schuetze> kopie = new ArrayList<>(v);
            Collections.shuffle(kopie, zufall);
            reihenfolge.addAll(kopie);
        }
        return reihenfolge;
    }
}
