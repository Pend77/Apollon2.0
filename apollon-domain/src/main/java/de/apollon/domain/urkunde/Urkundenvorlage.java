package de.apollon.domain.urkunde;

import java.util.List;

/**
 * Aufbau einer Urkunde auf A4 hoch (14 M14).
 *
 * @param obenMm      Abstand des Textes vom oberen Rand, wichtig für vorgedrucktes Papier
 * @param breiteMm    Breite des Textes, mittig auf dem Blatt
 * @param mittig      zentriert, sonst linksbündig
 * @param logo        Logo des Turniers über dem Text
 * @param unterzeichner höchstens zwei, unter dem Text
 */
public record Urkundenvorlage(int obenMm, int breiteMm, boolean mittig, boolean logo, List<Zeile> zeilen, List<Unterzeichner> unterzeichner) {

    /** @param abstandMm Luft über der Zeile */
    public record Zeile(String text, int groesse, boolean fett, int abstandMm) {
    }

    public record Unterzeichner(String name, String funktion) {
    }

    /** Wie die einfache Urkunde aus der Druckansicht. */
    public static Urkundenvorlage schlicht() {
        return new Urkundenvorlage(55, 170, true, true, List.of(
                new Zeile("Urkunde", 34, true, 6), new Zeile("{Turnier}", 15, false, 8), new Zeile("{Name}", 26, true, 14),
                new Zeile("{Verein}", 15, false, 3), new Zeile("{Schützen}", 12, false, 3),
                new Zeile("belegte in der Klasse {Klasse}[ {Ergebnis}] den", 14, false, 12), new Zeile("{Platz}. Platz", 30, true, 6),
                new Zeile("{Titel}", 16, true, 6), new Zeile("Rekord: {Rekord}", 12, false, 4),
                new Zeile("[{Ort}, ]{Tag}", 11, false, 20), new Zeile("{Veranstalter}", 11, false, 1)), List.of());
    }

    /** Text der alten Urkunden für vorgedrucktes Papier (Muster aus der alten Datei, 16 M14). */
    public static Urkundenvorlage vordruck() {
        return new Urkundenvorlage(110, 150, true, false, List.of(
                new Zeile("Bei der {Datum}[ in {Ort}] ausgetragenen", 12, false, 0), new Zeile("{Meisterschaft}", 18, true, 3),
                new Zeile("im Wettbewerb", 12, false, 3), new Zeile("Bogenschießen {Wettbewerb}", 14, true, 2),
                new Zeile("belegte", 12, false, 3), new Zeile("{Name}", 22, true, 3), new Zeile("{Verein}", 14, false, 2),
                new Zeile("{Schützen}", 12, false, 2), new Zeile("in der Klasse {Klasse}", 14, true, 3),
                new Zeile("[{Ergebnis} ]den {Platz}. Platz", 14, false, 3), new Zeile("{Titel}", 14, true, 3),
                new Zeile("Rekord: {Rekord}", 11, false, 2)), List.of());
    }

    /** Prüft eine Vorlage, bevor sie gespeichert oder gedruckt wird. */
    public Urkundenvorlage geprueft() {
        if (zeilen == null || zeilen.stream().allMatch(z -> z.text() == null || z.text().isBlank())) {
            throw new IllegalArgumentException("Was soll auf der Urkunde stehen? Es fehlt noch Text.");
        }
        zwischen(obenMm, 0, 250, "Der Abstand von oben");
        zwischen(breiteMm, 50, 200, "Die Breite des Textes");
        if (zeilen.size() > 40) throw new IllegalArgumentException("Eine Urkunde hat höchstens 40 Zeilen.");
        for (Zeile z : zeilen) {
            if (z.text() == null) throw new IllegalArgumentException("Eine Zeile hat keinen Text.");
            if (z.text().length() > 500) throw new IllegalArgumentException("Eine Zeile hat höchstens 500 Zeichen.");
            if (z.groesse() < 6 || z.groesse() > 80) throw new IllegalArgumentException("Die Schriftgröße liegt zwischen 6 und 80.");
            zwischen(z.abstandMm(), 0, 150, "Der Abstand über einer Zeile");
            Platzhalter.pruefe(z.text());
        }
        List<Unterzeichner> u = unterzeichner == null ? List.of() : unterzeichner;
        if (u.size() > 2) throw new IllegalArgumentException("Es unterschreiben höchstens zwei Personen.");
        if (u.stream().anyMatch(x -> laenge(x.name()) > 100 || laenge(x.funktion()) > 100)) {
            throw new IllegalArgumentException("Name und Funktion haben höchstens 100 Zeichen.");
        }
        return new Urkundenvorlage(obenMm, breiteMm, mittig, logo, List.copyOf(zeilen), List.copyOf(u));
    }

    private static int laenge(String s) {
        return s == null ? 0 : s.length();
    }

    private static void zwischen(int wert, int von, int bis, String was) {
        if (wert < von || wert > bis) throw new IllegalArgumentException(was + " liegt zwischen " + von + " und " + bis + " Millimetern.");
    }
}
