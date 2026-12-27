package de.apollon.domain.export;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Alle Datenfelder, die der Export-Wizard zur Auswahl anbietet.
 * Schlüssel sind stabil (werden in gespeicherten Vorlagen verwendet), Bezeichnungen sind für die Oberfläche.
 */
public final class Feldkatalog {

    private static final Map<String, String> EINZEL = new LinkedHashMap<>();
    /** Zusätzliche Felder einer Zeile je Mannschaft (07 H2). */
    private static final Map<String, String> MANNSCHAFT = Map.of("mannschaft", "Mannschaft", "mitglieder", "Schützen der Mannschaft");

    static {
        EINZEL.put("startnummer", "Startnummer");
        EINZEL.put("startplatz", "Startplatz (z. B. 12C)");
        EINZEL.put("name", "Name (Nachname, Vorname)");
        EINZEL.put("vorname", "Vorname");
        EINZEL.put("nachname", "Nachname");
        EINZEL.put("geschlecht", "Geschlecht");
        EINZEL.put("geburtsdatum", "Geburtsdatum");
        EINZEL.put("passnummer", "Passnummer");
        EINZEL.put("verein", "Verein");
        EINZEL.put("vereinsnummer", "Vereinsnummer");
        EINZEL.put("land", "Landesverband (Kürzel)");
        EINZEL.put("klasse_nr", "Klassennummer");
        EINZEL.put("klasse_name", "Klassenname");
        EINZEL.put("spo_ziffer", "SpO-Ziffer");
        for (int d = 1; d <= 6; d++) EINZEL.put("ringe_" + d, "Ringe Durchgang " + d);
        EINZEL.put("ringe_gesamt", "Ringe gesamt");
        EINZEL.put("zaehler1_gesamt", "Zähler 1 gesamt (10er Halle, 10er Freiluft, 6er Feld, 11er 3D)");
        EINZEL.put("zaehler2_gesamt", "Zähler 2 gesamt (9er Halle, X Freiluft, 5er Feld, 10er 3D)");
        EINZEL.put("rang", "Platz");
        EINZEL.put("abmeldung_einzel", "Abmeldung Einzel");
        EINZEL.put("abmeldung_mannschaft", "Abmeldung Mannschaft");
    }

    private Feldkatalog() {
    }

    public static Map<String, String> einzel() {
        return Map.copyOf(EINZEL);
    }

    public static boolean bekannt(String schluessel) {
        return EINZEL.containsKey(schluessel) || MANNSCHAFT.containsKey(schluessel);
    }
}
