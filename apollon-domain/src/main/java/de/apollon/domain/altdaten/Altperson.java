package de.apollon.domain.altdaten;

import de.apollon.domain.model.Geschlecht;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Ein Schütze aus der Namenstabelle oder aus einer Startliste (14 M15).
 *
 * @param bogen      Schlüssel der Bogenklasse beim DSB
 * @param verein     Name des Vereins, null ohne
 * @param verband    Kürzel des Landesverbands ({@code Land})
 * @param passnummer null, wenn sie fehlt oder unbrauchbar ist
 */
public record Altperson(String vorname, String nachname, Geschlecht geschlecht, String bogen, LocalDate geburtsdatum,
                        String passnummer, String verein, String vereinsnummer, String verband) {

    public String name() {
        return nachname + ", " + vorname;
    }

    /** @param personen Schützen der Namenstabelle, dieselbe Person nur einmal je Klasse */
    public record Namensliste(List<Altperson> personen, List<String> ohneKomma) {
    }

    /** „Nachname, Vorname“. Ohne genau ein Komma leer, dann wird nicht geraten. */
    static String[] teile(String name) {
        String[] t = name == null ? new String[0] : name.split(",", -1);
        if (t.length != 2 || t[0].isBlank() || t[1].isBlank()) return null;
        return new String[]{t[1].trim(), t[0].trim()};
    }

    /** Excel hat lange Passnummern in Kommazahlen verwandelt („6,050783010415“). Solche passen zu keinem Pass mehr. */
    static String pass(String text, String wer, List<Altmeldung> meldungen) {
        if (text == null) return null;
        String t = text.replaceFirst("^(\\d+)\\.0+$", "$1");
        if (t.matches("0*")) return null;
        if (t.matches("\\d+[.,]\\d+.*")) {
            meldungen.add(Altmeldung.hinweis(Altmeldung.Bereich.SCHUETZEN, wer + ": Die Passnummer „" + text
                    + "“ ist beschädigt und bleibt leer."));
            return null;
        }
        return t;
    }

    /**
     * Die Namenstabelle.
     *
     * @param namen vom Büro ergänzte Namen, Text der Datei zu „Nachname, Vorname“
     */
    public static Namensliste lies(Altbestand b, Map<String, String> namen, List<Altmeldung> meldungen) {
        Map<Integer, String> klassen = Altrekorde.klassennamen(b);
        List<Altperson> out = new ArrayList<>();
        List<String> ohneKomma = new ArrayList<>();
        for (Altzeile z : b.tabelle("NamenTabelle")) {
            String roh = z.text("NameT");
            if (roh == null) continue;
            String[] t = teile(namen.getOrDefault(roh, roh));
            if (t == null) {
                if (!ohneKomma.contains(roh)) ohneKomma.add(roh);
                continue;
            }
            int kl = z.zahl("KlasseT");
            Altklasse k = Altklasse.zu(kl, klassen.get(kl)).filter(x -> x.art() == Altklasse.Art.EINZEL).orElse(null);
            if (k == null) {
                meldungen.add(Altmeldung.fehlt(Altmeldung.Bereich.SCHUETZEN, roh + ": Die Klasse " + klassen.getOrDefault(kl, String.valueOf(kl))
                        + " gibt es in Apollon Neu nicht. Bogen und Geschlecht sind darum nicht bekannt."));
                continue;
            }
            Altperson p = new Altperson(t[0], t[1], k.kennung().geschlecht(), k.kennung().bogenklasse(), z.tag("Geb_datumT"),
                    pass(z.text("Pass_NrT"), roh, meldungen), z.text("VereinT"), z.nummer("VereinsNrVT"), z.text("LandT"));
            if (out.stream().noneMatch(x -> Objects.equals(x, p))) out.add(p);
        }
        return new Namensliste(out, ohneKomma);
    }
}
