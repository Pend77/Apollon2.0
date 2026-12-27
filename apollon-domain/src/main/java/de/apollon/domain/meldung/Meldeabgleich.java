package de.apollon.domain.meldung;

import de.apollon.domain.klassen.Dubletten;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Vergleicht die Meldedatei einer unteren Meisterschaft mit den Teilnehmern (14 Aufgabe M9, 02_Wizards „Meldekette“).
 * <p>
 * Jede Herkunft merkt sich, welche Werte sie zuletzt gemeldet hat. Nur so lässt sich beim erneuten Einlesen erkennen,
 * ob die Datei sich geändert hat oder ob das Büro von Hand etwas anderes eingetragen hat. Von Hand Geändertes und
 * alles, was wegfällt, ist nie vorgewählt.
 */
public final class Meldeabgleich {

    public enum Art {
        /** Steht in der Datei, aber noch nicht im Turnier. */
        NEU,
        /** Die Datei nennt andere Werte als beim letzten Mal, das Büro hat nichts geändert. */
        GEAENDERT,
        /** Schon von einer anderen Meisterschaft oder von Hand gemeldet: Das Büro entscheidet (SpO 0.7.4.1). */
        DOPPELT,
        /** Das Büro hat den Wert von Hand geändert, die Datei sagt etwas anderes. */
        VON_HAND,
        /** Kam aus dieser Herkunft und steht nicht mehr in der Datei. */
        ENTFAELLT
    }

    public enum Feld {
        KLASSE, VORLEISTUNG, VEREIN
    }

    /** @param klasse Nummer der Klasse in diesem Turnier */
    public record Werte(int klasse, Integer vorleistung, String verein) {
    }

    /** Eine Zeile der Datei, {@code zeile} ist ihre Nummer. */
    public record Dateizeile(int zeile, Dubletten.Person person, String bogen, Werte werte) {
    }

    /**
     * Ein Teilnehmer des Turniers.
     *
     * @param werte    heutiger Stand im Turnier
     * @param letzte   was diese Herkunft zuletzt gemeldet hat, null = noch nie
     * @param gilt     true, wenn die Meldung dieser Herkunft zählt. false, wenn das Büro sich für eine andere entschieden hat
     * @param ergebnis hat schon ein Ergebnis, wird nie gelöscht
     */
    public record Gemeldet(long id, Dubletten.Person person, String bogen, Werte werte, Werte letzte, boolean gilt,
                           boolean ergebnis) {
    }

    /**
     * @param zeile      Zeile der Datei, null bei {@link Art#ENTFAELLT}
     * @param teilnehmer Teilnehmer des Turniers, null bei {@link Art#NEU}
     * @param felder     Felder, um die es geht, leer bei NEU und ENTFAELLT
     * @param vorgewaehlt Vorschlag für den Haken
     * @param waehlbar   false, wenn der Teilnehmer wegen seines Ergebnisses bleiben muss
     */
    public record Unterschied(Art art, Integer zeile, Long teilnehmer, Set<Feld> felder, boolean vorgewaehlt, boolean waehlbar) {
    }

    /**
     * @param gleich    Zeilen, die zu einem unveränderten Teilnehmer gehören
     * @param mehrfach  Zeilen, deren Schütze in der Datei schon einmal in derselben Klasse steht
     * @param zuordnung Zeile zu Teilnehmer für alle erkannten Personen
     */
    public record Ergebnis(List<Unterschied> unterschiede, List<Integer> gleich, List<Integer> mehrfach,
                           java.util.Map<Integer, Long> zuordnung) {
    }

    private Meldeabgleich() {
    }

    /**
     * Gleiche Person: gleiche Passnummer. Fehlt sie bei einem, gleicher Name und gleiches Geburtsdatum, ohne Geburtsdatum
     * gleicher Name und Verein. Zwei verschiedene Passnummern sind nie dieselbe Person.
     */
    public static boolean gleichePerson(Dubletten.Person a, String vereinA, Dubletten.Person b, String vereinB) {
        if (hat(a.passnummer()) && hat(b.passnummer())) {
            return a.passnummer().replaceAll("\\s", "").equalsIgnoreCase(b.passnummer().replaceAll("\\s", ""));
        }
        if (!Dubletten.name(a.vorname(), a.nachname()).equals(Dubletten.name(b.vorname(), b.nachname()))) return false;
        if (a.geburtsdatum() != null && b.geburtsdatum() != null) return a.geburtsdatum().equals(b.geburtsdatum());
        return Dubletten.verein(vereinA).equals(Dubletten.verein(vereinB));
    }

    public static Ergebnis vergleiche(List<Dateizeile> datei, List<Gemeldet> turnier) {
        List<Unterschied> out = new ArrayList<>();
        List<Integer> gleich = new ArrayList<>();
        List<Integer> mehrfach = new ArrayList<>();
        java.util.Map<Integer, Long> zuordnung = new java.util.LinkedHashMap<>();
        Set<Long> vergeben = new HashSet<>();
        for (int i = 0; i < datei.size(); i++) {
            Dateizeile z = datei.get(i);
            if (datei.subList(0, i).stream().anyMatch(v -> v.werte().klasse() == z.werte().klasse() && dieselbe(v, z))) {
                mehrfach.add(z.zeile());
                continue;
            }
            Gemeldet g = passend(z, turnier, vergeben);
            if (g == null) {
                out.add(new Unterschied(Art.NEU, z.zeile(), null, Set.of(), true, true));
                continue;
            }
            vergeben.add(g.id());
            zuordnung.put(z.zeile(), g.id());
            int vorher = out.size();
            if (g.letzte() == null || !g.gilt()) doppelt(z, g, out);
            else geaendert(z, g, out);
            if (out.size() == vorher) gleich.add(z.zeile());
        }
        for (Gemeldet g : turnier) {
            if (g.letzte() == null || !g.gilt() || vergeben.contains(g.id())) continue;
            out.add(new Unterschied(Art.ENTFAELLT, null, g.id(), Set.of(), false, !g.ergebnis()));
        }
        return new Ergebnis(out, gleich, mehrfach, zuordnung);
    }

    /** Diese Herkunft meldet ihn zum ersten Mal, oder das Büro hatte sich für eine andere Meldung entschieden. */
    private static void doppelt(Dateizeile z, Gemeldet g, List<Unterschied> out) {
        // Schon entschieden und seitdem nichts Neues in der Datei: nicht noch einmal fragen
        if (g.letzte() != null && felder(z.werte(), g.letzte()).isEmpty()) return;
        Set<Feld> anders = felder(z.werte(), g.werte());
        int neu = z.werte().vorleistung() == null ? -1 : z.werte().vorleistung();
        int alt = g.werte().vorleistung() == null ? -1 : g.werte().vorleistung();
        // Die höhere Vorleistung wird vorgeschlagen, auch aus der älteren Datei (04 Nr. 74)
        boolean waehlen = neu > alt && !(g.ergebnis() && anders.contains(Feld.KLASSE));
        out.add(new Unterschied(Art.DOPPELT, z.zeile(), g.id(), anders, waehlen, true));
    }

    private static void geaendert(Dateizeile z, Gemeldet g, List<Unterschied> out) {
        Set<Feld> datei = EnumSet.noneOf(Feld.class);
        Set<Feld> hand = EnumSet.noneOf(Feld.class);
        Set<Feld> vonHand = felder(g.werte(), g.letzte());
        for (Feld f : felder(z.werte(), g.werte())) (vonHand.contains(f) ? hand : datei).add(f);
        if (!datei.isEmpty()) {
            // Mit Ergebnis die Klasse zu wechseln hat Folgen, das soll niemand übersehen
            out.add(new Unterschied(Art.GEAENDERT, z.zeile(), g.id(), datei, !(g.ergebnis() && datei.contains(Feld.KLASSE)), true));
        }
        if (!hand.isEmpty()) out.add(new Unterschied(Art.VON_HAND, z.zeile(), g.id(), hand, false, true));
    }

    /** Felder, die sich unterscheiden. Was die erste Seite nicht nennt (keine Ringe, kein Verein), zählt nicht. */
    private static Set<Feld> felder(Werte neu, Werte alt) {
        Set<Feld> f = EnumSet.noneOf(Feld.class);
        if (neu.klasse() != alt.klasse()) f.add(Feld.KLASSE);
        if (neu.vorleistung() != null && !Objects.equals(neu.vorleistung(), alt.vorleistung())) f.add(Feld.VORLEISTUNG);
        if (hat(neu.verein()) && !Dubletten.verein(neu.verein()).equals(Dubletten.verein(alt.verein()))) f.add(Feld.VEREIN);
        return f;
    }

    /** Derselbe Schütze mit demselben Bogen. Zuerst zählt, was diese Herkunft schon gemeldet hat, dann die gleiche Klasse. */
    private static Gemeldet passend(Dateizeile z, List<Gemeldet> turnier, Set<Long> vergeben) {
        Gemeldet beste = null;
        int punkte = -1;
        for (Gemeldet g : turnier) {
            if (vergeben.contains(g.id()) || !g.bogen().equals(z.bogen())) continue;
            if (!gleichePerson(z.person(), z.werte().verein(), g.person(), g.werte().verein())) continue;
            int p = (g.letzte() != null ? 2 : 0) + (g.werte().klasse() == z.werte().klasse() ? 1 : 0);
            if (p > punkte) {
                punkte = p;
                beste = g;
            }
        }
        return beste;
    }

    private static boolean dieselbe(Dateizeile a, Dateizeile b) {
        return gleichePerson(a.person(), a.werte().verein(), b.person(), b.werte().verein());
    }

    private static boolean hat(String s) {
        return s != null && !s.isBlank();
    }
}
