package de.apollon.domain.export;

import java.util.List;

/**
 * Ergebnis des Export-Wizards: welche Spalten in welcher Reihenfolge mit welcher Überschrift.
 * Wird gespeichert und kann für das nächste Turnier wiederverwendet werden.
 *
 * @param trennzeichen z. B. ';' für deutsches Excel oder ',' für internationale Systeme
 * @param zeichensatz  "UTF-8" oder "windows-1252" (ältere Windows-Programme)
 */
public record ExportVorlage(String name, char trennzeichen, boolean kopfzeile, String zeichensatz, List<Spalte> spalten) {

    /**
     * Eine Spalte. Entweder {@code feld} (Schlüssel aus dem {@link Feldkatalog}) oder {@code festwert}.
     *
     * @param format bei Datumsfeldern ein Muster wie "dd.MM.yyyy", sonst null
     */
    public record Spalte(String ueberschrift, String feld, String festwert, String format) {

        public static Spalte feld(String ueberschrift, String feld) {
            return new Spalte(ueberschrift, feld, null, null);
        }

        public static Spalte datum(String ueberschrift, String feld, String muster) {
            return new Spalte(ueberschrift, feld, null, muster);
        }

        public static Spalte fest(String ueberschrift, String wert) {
            return new Spalte(ueberschrift, null, wert, null);
        }
    }

    /** Reines Mannschaftsturnier (07 H2): eine Zeile je Mannschaft, ohne Einzelergebnisse. */
    public static ExportVorlage mannschaften() {
        return new ExportVorlage("Ergebnisse Mannschaften", ';', true, "windows-1252", List.of(
                Spalte.feld("Rang", "rang"),
                Spalte.feld("Mannschaft", "mannschaft"),
                Spalte.feld("Verein", "verein"),
                Spalte.feld("K_Name", "klasse_name"),
                Spalte.feld("Schützen", "mitglieder"),
                Spalte.feld("GesSum", "ringe_gesamt"),
                Spalte.feld("ZehnG", "zaehler1_gesamt"),
                Spalte.feld("NeunG", "zaehler2_gesamt")));
    }

    /** Spalten wie im Excel-Export von Apollon 11 (Handbuch 13.2.4), damit Folgeprogramme weiter funktionieren. */
    public static ExportVorlage apollonEinzel() {
        return new ExportVorlage("Apollon Ergebnisse Einzel", ';', true, "windows-1252", List.of(
                Spalte.feld("Start_Nr", "startplatz"),
                Spalte.feld("Name", "name"),
                Spalte.feld("Verein", "verein"),
                Spalte.feld("Klasse", "klasse_nr"),
                Spalte.feld("K_Name", "klasse_name"),
                Spalte.feld("k_Zif", "spo_ziffer"),
                Spalte.feld("Pass_Nr", "passnummer"),
                Spalte.feld("VereinsNrV", "vereinsnummer"),
                Spalte.feld("Land", "land"),
                Spalte.datum("Geb_datum", "geburtsdatum", "dd.MM.yyyy"),
                Spalte.feld("Ring1", "ringe_1"),
                Spalte.feld("Ring2", "ringe_2"),
                Spalte.feld("Ring3", "ringe_3"),
                Spalte.feld("Ring4", "ringe_4"),
                Spalte.feld("GesSum", "ringe_gesamt"),
                Spalte.feld("ZehnG", "zaehler1_gesamt"),
                Spalte.feld("NeunG", "zaehler2_gesamt"),
                Spalte.feld("Rang", "rang")));
    }
}
