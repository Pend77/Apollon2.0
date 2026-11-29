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

    static String normal(String s) {
        if (s == null) return "";
        String ohneAkzente = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return ohneAkzente.replaceAll("\\s+", "").replace("ß", "ss").toLowerCase(Locale.GERMAN);
    }
}
