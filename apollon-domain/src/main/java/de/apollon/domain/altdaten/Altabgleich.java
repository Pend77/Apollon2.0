package de.apollon.domain.altdaten;

import de.apollon.domain.klassen.Dubletten;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Wer ist schon da? Gleiche Person beim Einlesen des alten Apollon (14 M15): Passnummer, sonst Name, Verein und
 * Geburtsdatum. Der Name muss immer passen, denn das alte Apollon hat Passnummern oft beschädigt.
 */
public final class Altabgleich {

    public enum Treffer {
        GLEICH,
        /** Name und Verein stimmen, das Geburtsdatum fehlt auf einer Seite. Das Büro entscheidet. */
        VIELLEICHT,
        /** Nur der Name stimmt. Neuer Schütze, der Bericht nennt es. */
        NUR_NAME,
        NEIN
    }

    private Altabgleich() {
    }

    /** Geschlecht und Bogen spielen keine Rolle, ein Schütze startet auch mit mehreren Bögen. */
    public static Treffer person(Altperson a, Altperson b) {
        if (!Dubletten.name(a.vorname(), a.nachname()).equals(Dubletten.name(b.vorname(), b.nachname()))) return Treffer.NEIN;
        boolean beidePass = a.passnummer() != null && b.passnummer() != null;
        if (beidePass && a.passnummer().equalsIgnoreCase(b.passnummer())) return Treffer.GLEICH;
        if (a.geburtsdatum() != null && b.geburtsdatum() != null) {
            return a.geburtsdatum().equals(b.geburtsdatum()) ? Treffer.GLEICH : Treffer.NUR_NAME;
        }
        if (beidePass) return Treffer.NUR_NAME;
        boolean gleicherVerein = a.verein() != null && b.verein() != null && Dubletten.verein(a.verein()).equals(Dubletten.verein(b.verein()));
        if (!gleicherVerein) return Treffer.NUR_NAME;
        return a.geburtsdatum() == null && b.geburtsdatum() == null ? Treffer.GLEICH : Treffer.VIELLEICHT;
    }

    /** Dieselbe Person aus Namenstabelle und Startliste: Was der ersten Angabe fehlt, kommt aus der zweiten. */
    public static Altperson zusammen(Altperson a, Altperson b) {
        boolean verein = a.verein() == null;
        return new Altperson(a.vorname(), a.nachname(), a.geschlecht(), a.bogen(), erstes(a.geburtsdatum(), b.geburtsdatum()),
                erstes(a.passnummer(), b.passnummer()), verein ? b.verein() : a.verein(),
                verein ? b.vereinsnummer() : erstes(a.vereinsnummer(), gleicherVerein(a, b) ? b.vereinsnummer() : null),
                verein ? b.verband() : erstes(a.verband(), gleicherVerein(a, b) ? b.verband() : null));
    }

    private static boolean gleicherVerein(Altperson a, Altperson b) {
        return b.verein() != null && Dubletten.verein(a.verein()).equals(Dubletten.verein(b.verein()));
    }

    private static <T> T erstes(T a, T b) {
        return a != null ? a : b;
    }

    /**
     * Vergleicht die Summe jeder Mannschaft: die besten 3 zählen (Mixed 2), fehlt ein Ergebnis, ist sie geplatzt.
     *
     * @return Abweichungen für den Bericht
     */
    public static List<Altmeldung> mannschaften(List<Altturnier.Team> teams) {
        List<Altmeldung> out = new ArrayList<>();
        for (Altturnier.Team t : teams) {
            int neu = ringe(t);
            if (!Objects.equals(neu, t.alteRinge())) {
                out.add(Altmeldung.hinweis(Altmeldung.Bereich.TURNIER, "Mannschaft „" + t.name() + "“: Die Schützen ergeben "
                        + (neu == 0 ? "keine Wertung" : neu + " Ringe") + ", im alten Apollon "
                        + (t.alteRinge() == 0 ? "war die Mannschaft nicht gewertet." : "stehen " + t.alteRinge() + ".")));
            }
        }
        return out;
    }

    static int ringe(Altturnier.Team t) {
        int gewertet = t.klasse().art().schuetzen();
        List<Integer> ringe = t.mitglieder().stream().filter(Altturnier.Starter::angetreten).map(s -> s.summe().ringe())
                .sorted(Comparator.reverseOrder()).toList();
        if (ringe.size() < Math.min(gewertet, t.mitglieder().size())) return 0;
        return ringe.stream().limit(gewertet).mapToInt(Integer::intValue).sum();
    }
}
