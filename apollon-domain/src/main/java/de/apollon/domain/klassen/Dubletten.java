package de.apollon.domain.klassen;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Dublettenprüfung in Wizard 2 (docs/02_Wizards.md W2):
 * gleicher Name und gleiches Geburtsdatum oder gleiche Passnummer.
 * Groß- und Kleinschreibung, Leerzeichen und Akzente zählen nicht.
 */
public final class Dubletten {

    public record Person(String vorname, String nachname, LocalDate geburtsdatum, String passnummer) {
    }

    private Dubletten() {
    }

    public static boolean gleich(Person a, Person b) {
        String passA = normal(a.passnummer());
        if (!passA.isEmpty() && passA.equals(normal(b.passnummer()))) return true;
        return a.geburtsdatum() != null && a.geburtsdatum().equals(b.geburtsdatum())
                && normal(a.vorname()).equals(normal(b.vorname()))
                && normal(a.nachname()).equals(normal(b.nachname()));
    }

    /**
     * Zusätzliche Vorschläge beim Zusammenführen im Stamm (14 M4): gleicher Name und bei mindestens einem fehlt das
     * Geburtsdatum. In W2 zählt das nicht als Dublette, dort wäre die Rückfrage bei Namensgleichen zu häufig.
     */
    public static boolean vielleicht(Person a, Person b) {
        return (a.geburtsdatum() == null || b.geburtsdatum() == null)
                && !(widerspruch(a.passnummer(), b.passnummer()))
                && normal(a.vorname()).equals(normal(b.vorname())) && normal(a.nachname()).equals(normal(b.nachname()));
    }

    private static boolean widerspruch(String a, String b) {
        return !normal(a).isEmpty() && !normal(b).isEmpty() && !normal(a).equals(normal(b));
    }

    /** Vereinsname zum Vergleich: ohne Satzzeichen und ohne den Zusatz „e. V.“. Zahlen bleiben, „1.“ und „2.“ sind verschieden. */
    public static String verein(String name) {
        return normal(name == null ? null : name.replaceAll("(?i)\\be\\s*\\.?\\s*v\\b\\.?", "")).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /** Name zum Vergleich: ohne Groß- und Kleinschreibung, Akzente und Leerzeichen. */
    public static String name(String vorname, String nachname) {
        return normal(nachname) + "," + normal(vorname);
    }

    static String normal(String s) {
        if (s == null) return "";
        String ohneAkzente = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return ohneAkzente.replaceAll("\\s+", "").replace("ß", "ss").toLowerCase(Locale.GERMAN);
    }
}
