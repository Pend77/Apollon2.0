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
 * Verteilt Schützen auf Scheiben (portiert aus der Wettkampf App, Hälften seit 07 K1).
 * Eine "Einheit" sind Schützen, die auf dieselbe Auflage und Entfernung schießen (in der Regel eine Klasse).
 * <p>
 * Kennt der Schütze seinen {@link Scheibenbelegung.Belag} und sind es gerade viele Schützen je Scheibe, belegt eine
 * Einheit Hälften: links A und C, rechts B und D ({@link Scheibenbelegung}). Eine Einheit füllt zuerst ganze Scheiben.
 * Bleibt eine Hälfte übrig, teilt sie sich die Scheibe mit dem Rest einer späteren Einheit gleicher Entfernung, auch
 * mit anderer Auflage (04 Nr. 56). So liegen die Klassen weiter zusammen und es werden möglichst wenige Scheiben
 * gebraucht. Auflagen für die ganze Scheibe (122 cm, 80 cm) und Schützen ohne Belag (Feld und 3D) bekommen wie bisher
 * eigene Scheiben, gleichmäßig gefüllt.
 */
public final class Scheibenplan {

    public enum Verteilung {
        /** Zufällig, Schützen eines Vereins möglichst auf verschiedenen Scheiben. */
        AUSLOSEN_VEREINE_TRENNEN,
        /** In der gemeldeten Reihenfolge. */
        MELDEREIHENFOLGE
    }

    /** @param belag Entfernung und Auflage, null bei Feld und 3D */
    public record Schuetze(String id, String verein, String einheit, Scheibenbelegung.Belag belag) {
        public Schuetze(String id, String verein, String einheit) {
            this(id, verein, einheit, null);
        }
    }

    /** Plätze einer Scheibe, die eine Einheit bekommt, in der Reihenfolge der Vergabe. */
    private record Ziel(int scheibe, List<Character> positionen) {
    }

    /** Scheibe, deren rechte Hälfte noch frei ist, und die Einheit auf der linken. */
    private record Offen(int scheibe, int entfernung, int einheit) {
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
        return erstelle(schuetzen, proScheibe, startScheibe, verteilung, zufall, Schiessleitung.KEINE);
    }

    /**
     * Wie oben, die Einheiten aber vor der Vergabe nach Entfernung sortiert, die größte auf der Seite der Schießleitung
     * (09 K6). Gleiche Entfernungen behalten ihre Reihenfolge, so gelten Klassenfolge, Hälftenregel und Vereinsregel
     * weiter. Einheiten ohne Belag (Feld und 3D) bleiben am Ende.
     *
     * @param leitung null wie {@link Schiessleitung#KEINE}
     */
    public static Plan erstelle(List<Schuetze> schuetzen, int proScheibe, int startScheibe,
                                Verteilung verteilung, Random zufall, Schiessleitung leitung) {
        int m = Math.max(1, Math.min(6, proScheibe));
        Map<String, List<Schuetze>> einheiten = new LinkedHashMap<>();
        for (Schuetze s : schuetzen) einheiten.computeIfAbsent(s.einheit(), k -> new ArrayList<>()).add(s);

        List<List<Schuetze>> gruppen = new ArrayList<>(einheiten.values());
        if (leitung != null) {
            gruppen = leitung.sortiere(gruppen, g -> g.get(0).belag() == null ? -1 : g.get(0).belag().entfernung());
        }
        List<List<Ziel>> zieleJe = new ArrayList<>();
        boolean[] teilt = new boolean[gruppen.size()];
        int scheibe = startScheibe;
        Offen offen = null;
        for (int u = 0; u < gruppen.size(); u++) {
            List<Schuetze> mitglieder = gruppen.get(u);
            Scheibenbelegung.Belag belag = mitglieder.get(0).belag();
            boolean haelften = belag != null && m % 2 == 0
                    && belag.auflage().platzbedarf() != Wettkampfvorgabe.Platzbedarf.GANZE_SCHEIBE;
            List<Ziel> ziele = new ArrayList<>();
            if (!haelften) {
                int[] groessen = gleichmaessig(mitglieder.size(), (mitglieder.size() + m - 1) / m);
                List<Character> alle = alle(m);
                for (int g : groessen) ziele.add(new Ziel(scheibe++, alle.subList(0, g)));
            } else {
                int k = m / 2;
                int anzahl = (mitglieder.size() + k - 1) / k;
                int[] groessen = gleichmaessig(mitglieder.size(), anzahl);
                List<Character> links = Scheibenbelegung.Haelfte.LINKS.positionen(m);
                List<Character> rechts = Scheibenbelegung.Haelfte.RECHTS.positionen(m);
                int i = 0;
                boolean rest = anzahl % 2 == 1;
                // Der Rest kommt in die freie rechte Hälfte einer früheren Einheit gleicher Entfernung
                if (rest && offen != null && offen.entfernung() == belag.entfernung()) {
                    ziele.add(new Ziel(offen.scheibe(), rechts.subList(0, groessen[i++])));
                    teilt[u] = true;
                    teilt[offen.einheit()] = true;
                    offen = null;
                    rest = false;
                }
                for (; i + 1 < anzahl; i += 2) {
                    List<Character> p = new ArrayList<>(links.subList(0, groessen[i]));
                    if (i + 1 < anzahl) p.addAll(rechts.subList(0, groessen[i + 1]));
                    p.sort(null);
                    ziele.add(new Ziel(scheibe++, p));
                }
                if (rest) {
                    ziele.add(new Ziel(scheibe, links.subList(0, groessen[i])));
                    offen = new Offen(scheibe++, belag.entfernung(), u);
                }
            }
            zieleJe.add(ziele);
        }
        Map<String, Startplatz> plaetze = new HashMap<>();
        for (int u = 0; u < gruppen.size(); u++) {
            // Teilt eine Einheit keine Scheibe, werden ihre Scheiben gleichmäßig gefüllt wie bisher
            List<Ziel> ziele = teilt[u] ? zieleJe.get(u) : gleichmaessigAuf(zieleJe.get(u), gruppen.get(u).size(), m);
            verteile(gruppen.get(u), ziele, verteilung, zufall, plaetze);
        }
        return new Plan(plaetze, scheibe - 1);
    }

    private static List<Ziel> gleichmaessigAuf(List<Ziel> ziele, int n, int m) {
        int[] g = gleichmaessig(n, ziele.size());
        List<Ziel> out = new ArrayList<>();
        for (int i = 0; i < ziele.size(); i++) out.add(new Ziel(ziele.get(i).scheibe(), alle(m).subList(0, g[i])));
        return out;
    }

    /** {@code n} Schützen auf {@code anzahl} Gruppen, die größeren zuerst. */
    private static int[] gleichmaessig(int n, int anzahl) {
        int[] g = new int[anzahl];
        for (int i = 0; i < anzahl; i++) g[i] = n / anzahl + (i < n % anzahl ? 1 : 0);
        return g;
    }

    private static List<Character> alle(int m) {
        List<Character> out = new ArrayList<>();
        for (int i = 0; i < m; i++) out.add(POSITIONEN[i]);
        return out;
    }

    private static void verteile(List<Schuetze> mitglieder, List<Ziel> ziele, Verteilung verteilung, Random zufall,
                                 Map<String, Startplatz> plaetze) {
        int anzahl = ziele.size();
        int[] groessen = ziele.stream().mapToInt(z -> z.positionen().size()).toArray();
        int[] belegt = new int[anzahl];
        if (verteilung == Verteilung.MELDEREIHENFOLGE) {
            int idx = 0;
            for (Schuetze s : mitglieder) {
                while (belegt[idx] >= groessen[idx]) idx++;
                Ziel z = ziele.get(idx);
                plaetze.put(s.id(), new Startplatz(z.scheibe(), z.positionen().get(belegt[idx]++)));
            }
        } else {
            // reihum verteilen, damit Vereinskollegen auf verschiedene Scheiben kommen
            int zeiger = zufall.nextInt(anzahl);
            for (Schuetze s : reihenfolgeVereineGetrennt(mitglieder, zufall)) {
                int idx = naechsteFreie(belegt, groessen, zeiger % anzahl);
                Ziel z = ziele.get(idx);
                plaetze.put(s.id(), new Startplatz(z.scheibe(), z.positionen().get(belegt[idx]++)));
                zeiger = idx + 1;
            }
        }
    }

    /** Ein schon vergebener Platz mit der Einheit (Entfernung und Auflage) des Schützen darauf. */
    public record Belegung(Startplatz platz, String einheit, Scheibenbelegung.Belag belag) {
        public Belegung(Startplatz platz, String einheit) {
            this(platz, einheit, null);
        }
    }

    /**
     * Nachmeldungen einteilen, ohne die bestehende Einteilung zu ändern (Wizard 3 nach der Automatik).
     * Jeder neue Schütze kommt auf den ersten freien Platz der niedrigsten Scheibe, auf dem die Belegung gültig bleibt
     * ({@link Scheibenbelegung#passt}). Ohne Belag (Feld und 3D) nur dorthin, wo allein seine Einheit schießt.
     * Sonst bekommt er eine neue Scheibe hinter der letzten.
     */
    public static Map<String, Startplatz> ergaenze(List<Schuetze> neue, List<Belegung> vorhanden, int proScheibe) {
        int m = Math.max(1, Math.min(6, proScheibe));
        Map<Integer, List<Belegung>> jeScheibe = new java.util.TreeMap<>();
        for (Belegung b : vorhanden) jeScheibe.computeIfAbsent(b.platz().scheibe(), k -> new ArrayList<>()).add(b);
        Map<String, Startplatz> out = new LinkedHashMap<>();
        for (Schuetze s : neue) {
            Startplatz platz = null;
            for (var e : jeScheibe.entrySet()) {
                if (e.getValue().size() >= m) continue;
                platz = freierPlatz(e.getKey(), e.getValue(), s, m);
                if (platz != null) break;
            }
            if (platz == null) {
                int neu = jeScheibe.isEmpty() ? 1 : ((java.util.TreeMap<Integer, List<Belegung>>) jeScheibe).lastKey() + 1;
                platz = new Startplatz(neu, 'A');
            }
            jeScheibe.computeIfAbsent(platz.scheibe(), k -> new ArrayList<>()).add(new Belegung(platz, s.einheit(), s.belag()));
            out.put(s.id(), platz);
        }
        return out;
    }

    private static Startplatz freierPlatz(int scheibe, List<Belegung> belegt, Schuetze s, int m) {
        boolean mitBelag = s.belag() != null && belegt.stream().allMatch(b -> b.belag() != null);
        if (!mitBelag && !belegt.stream().allMatch(b -> b.einheit().equals(s.einheit()))) return null;
        for (int i = 0; i < m; i++) {
            char p = POSITIONEN[i];
            if (belegt.stream().anyMatch(b -> b.platz().position() == p)) continue;
            if (!mitBelag) return new Startplatz(scheibe, p);
            List<Scheibenbelegung.Belegt> probe = new ArrayList<>();
            for (Belegung b : belegt) probe.add(new Scheibenbelegung.Belegt(b.platz().position(), b.belag()));
            probe.add(new Scheibenbelegung.Belegt(p, s.belag()));
            if (Scheibenbelegung.passt(probe)) return new Startplatz(scheibe, p);
        }
        return null;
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
