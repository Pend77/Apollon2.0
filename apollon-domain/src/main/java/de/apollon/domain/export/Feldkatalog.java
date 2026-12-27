package de.apollon.domain.export;

import de.apollon.domain.export.ExportVorlage.Zeilenart;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Alle Datenfelder, die der Export-Wizard zur Auswahl anbietet, je Zeilenart.
 * Schlüssel sind stabil (werden in gespeicherten Vorlagen verwendet), Bezeichnungen sind für die Oberfläche.
 */
public final class Feldkatalog {

    /** @param datum Feld mit Datum, die Spalte braucht dann ein Format */
    public record Feld(String schluessel, String name, boolean datum) {
    }

    private static final Map<String, Feld> EINZEL = new LinkedHashMap<>();
    private static final Map<String, Feld> MANNSCHAFT = new LinkedHashMap<>();
    /** Überschriften fremder Dateien, vereinfacht mit {@link #einfach}, je Schlüssel. */
    private static final Map<String, List<String>> ANDERE_NAMEN = Map.ofEntries(
            Map.entry("startplatz", List.of("Startplatz", "Start_Nr", "Scheibe", "Target")),
            Map.entry("startnummer", List.of("Startnummer", "Bib")),
            Map.entry("startgruppe", List.of("Startgruppe", "Gruppe", "Session")),
            Map.entry("name", List.of("Name", "Schütze", "Teilnehmer", "Athlete")),
            Map.entry("vorname", List.of("Vorname", "First Name", "Given Name")),
            Map.entry("nachname", List.of("Nachname", "Familienname", "Last Name", "Family Name", "Surname")),
            Map.entry("geschlecht", List.of("Geschlecht", "Gender", "Sex")),
            Map.entry("geburtsdatum", List.of("Geburtsdatum", "Geb_datum", "Geburtstag", "geb", "Date of Birth", "DOB")),
            Map.entry("passnummer", List.of("Passnummer", "Pass_Nr", "Pass", "Wettkampfpass", "Wettkampfpassnummer", "Mitgliedsnummer", "Licence", "License")),
            Map.entry("verein", List.of("Verein", "Vereinsname", "Club")),
            Map.entry("vereinsnummer", List.of("Vereinsnummer", "VereinsNrV", "Vereins Nr", "VNr")),
            Map.entry("land", List.of("Land", "Landesverband", "LV", "Verband", "LKZ")),
            Map.entry("nation", List.of("Nation", "Country", "NOC")),
            Map.entry("klasse_nr", List.of("Klasse", "Klassennummer", "Klassen Nr", "M_Klasse")),
            Map.entry("klasse_name", List.of("Klassenname", "K_Name", "M_K_Name", "Category", "Class")),
            Map.entry("spo_ziffer", List.of("SpO-Ziffer", "k_Zif", "M_k_Zif", "Kennziffer", "Kennzahl", "Ziffer")),
            Map.entry("bogen", List.of("Bogen", "Bogenart", "Bogenklasse", "Division")),
            Map.entry("ringe_gesamt", List.of("Ringe", "Gesamt", "GesSum", "MGesSum", "Summe", "Ergebnis", "Ringe gesamt", "Total", "Score")),
            Map.entry("zaehler1_gesamt", List.of("ZehnG", "MZehnG", "Zehner", "10er", "Zähler 1")),
            Map.entry("zaehler2_gesamt", List.of("NeunG", "MNeunG", "Neuner", "9er", "Zähler 2")),
            Map.entry("rang", List.of("Rang", "Platz", "Platzierung", "Rank")),
            Map.entry("abmeldung_einzel", List.of("Abmeldung Einzel", "Abm")),
            Map.entry("abmeldung_mannschaft", List.of("Abmeldung Mannschaft")),
            Map.entry("mannschaft", List.of("Mannschaft", "Mannschaftsname", "Team")),
            Map.entry("mitglieder", List.of("Mitglieder", "Schützen")));

    static {
        einzel("startnummer", "Startnummer");
        einzel("startplatz", "Startplatz (z. B. 12C)");
        einzel("startgruppe", "Startgruppe");
        einzel("name", "Name (Nachname, Vorname)");
        einzel("vorname", "Vorname");
        einzel("nachname", "Nachname");
        einzel("geschlecht", "Geschlecht (m oder w)");
        EINZEL.put("geburtsdatum", new Feld("geburtsdatum", "Geburtsdatum", true));
        einzel("passnummer", "Passnummer");
        einzel("verein", "Verein");
        einzel("vereinsnummer", "Vereinsnummer");
        einzel("land", "Landesverband (Kürzel)");
        einzel("nation", "Nation");
        einzel("klasse_nr", "Klassennummer");
        einzel("klasse_name", "Klassenname");
        einzel("spo_ziffer", "SpO-Ziffer");
        einzel("bogen", "Bogen");
        for (int d = 1; d <= 6; d++) einzel("ringe_" + d, "Ringe Durchgang " + d);
        summen(EINZEL);
        einzel("rang", "Platz");
        einzel("abmeldung_einzel", "Abmeldung Einzel (X, nimmt Abgemeldete in die Datei auf)");
        einzel("abmeldung_mannschaft", "Abmeldung Mannschaft (X)");

        mannschaft("rang", "Platz");
        mannschaft("mannschaft", "Mannschaft");
        mannschaft("verein", "Verein");
        mannschaft("vereinsnummer", "Vereinsnummer");
        mannschaft("land", "Landesverband (Kürzel)");
        mannschaft("klasse_nr", "Klassennummer");
        mannschaft("klasse_name", "Klassenname");
        mannschaft("spo_ziffer", "SpO-Ziffer");
        summen(MANNSCHAFT);
        mannschaft("ringe_gewichtet", "Gewichtetes Ergebnis (nur Mixed Mannschaft DFBV)");
        mannschaft("mitglieder", "Alle Schützen in einer Spalte");
        for (int n = 1; n <= ExportVorlage.MITGLIEDER; n++) {
            String m = "m" + n + "_";
            String s = n + ". Schütze: ";
            mannschaft(m + "name", s + "Name (Nachname, Vorname)");
            mannschaft(m + "vorname", s + "Vorname");
            mannschaft(m + "nachname", s + "Nachname");
            mannschaft(m + "passnummer", s + "Passnummer");
            MANNSCHAFT.put(m + "geburtsdatum", new Feld(m + "geburtsdatum", s + "Geburtsdatum", true));
            mannschaft(m + "ringe", s + "Ringe");
            mannschaft(m + "gestrichen", s + "nicht gewertet (X)");
            mannschaft(m + "klasse_nr", s + "Klassennummer");
            mannschaft(m + "klasse_name", s + "Klassenname");
            mannschaft(m + "spo_ziffer", s + "SpO-Ziffer");
        }
    }

    private Feldkatalog() {
    }

    private static void einzel(String schluessel, String name) {
        EINZEL.put(schluessel, new Feld(schluessel, name, false));
    }

    private static void mannschaft(String schluessel, String name) {
        MANNSCHAFT.put(schluessel, new Feld(schluessel, name, false));
    }

    private static void summen(Map<String, Feld> ziel) {
        for (Feld f : List.of(new Feld("ringe_gesamt", "Ringe gesamt", false),
                new Feld("zaehler1_gesamt", "Zähler 1 gesamt (10er Halle, 10er Freiluft, 6er Feld, 11er 3D)", false),
                new Feld("zaehler2_gesamt", "Zähler 2 gesamt (9er Halle, X Freiluft, 5er Feld, 10er 3D)", false),
                new Feld("zaehler3_gesamt", "Zähler 3 gesamt (nur bei manchen Regelwerken)", false))) {
            ziel.put(f.schluessel(), f);
        }
    }

    private static Map<String, Feld> katalog(Zeilenart art) {
        return art == Zeilenart.MANNSCHAFT ? MANNSCHAFT : EINZEL;
    }

    /** Alle Felder in der Reihenfolge für die Auswahl. */
    public static Collection<Feld> felder(Zeilenart art) {
        return List.copyOf(katalog(art).values());
    }

    public static Optional<Feld> feld(Zeilenart art, String schluessel) {
        return Optional.ofNullable(schluessel == null ? null : katalog(art).get(schluessel));
    }

    /**
     * Welches Feld passt zu einer Überschrift aus der Beispieldatei des Zielsystems? Es zählen die Bezeichnungen des
     * Katalogs, die Spalten des alten Apollon und übliche Namen. Groß, klein, Leerzeichen und Satzzeichen sind egal.
     */
    public static Optional<Feld> ausUeberschrift(Zeilenart art, String ueberschrift) {
        String gesucht = einfach(ueberschrift);
        if (gesucht.isEmpty()) return Optional.empty();
        Map<String, String> namen = new HashMap<>();
        for (Feld f : katalog(art).values()) {
            namen.put(einfach(f.name()), f.schluessel());
            for (String n : ANDERE_NAMEN.getOrDefault(f.schluessel(), List.of())) namen.put(einfach(n), f.schluessel());
        }
        if (art == Zeilenart.EINZEL) {
            for (int d = 1; d <= 6; d++) {
                for (String n : List.of("Ring", "Ringe", "Durchgang")) namen.put(einfach(n + d), "ringe_" + d);
                namen.put(d + "durchgang", "ringe_" + d);
            }
        } else {
            for (ExportVorlage.Spalte s : ExportVorlage.apollonMannschaft().spalten()) namen.put(einfach(s.ueberschrift()), s.feld());
        }
        return feld(art, namen.get(gesucht));
    }

    private static String einfach(String s) {
        return s == null ? "" : s.toLowerCase(Locale.GERMAN).replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
                .replace("ß", "ss").replaceAll("[^a-z0-9]", "");
    }
}
