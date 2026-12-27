package de.apollon.domain.export;

import de.apollon.domain.mannschaft.Mannschaftsregel;

import java.util.ArrayList;
import java.util.List;

/**
 * Ergebnis des Export-Wizards (14 M12): welche Spalten in welcher Reihenfolge mit welcher Überschrift.
 * Wird gespeichert und kann für das nächste Turnier wiederverwendet werden.
 *
 * @param trennzeichen  z. B. ';' für deutsches Excel oder ',' für internationale Systeme, nur bei CSV
 * @param zeichensatz   "UTF-8" oder "windows-1252" (ältere Windows-Programme), nur bei CSV
 * @param formelschutz  Texte, die Excel als Formel ausführen würde, bekommen in der CSV ein Hochkomma davor. Aus ist er
 *                      nur bei den mitgelieferten Vorlagen, damit deren Dateien bitgleich bleiben
 */
public record ExportVorlage(String name, Zeilenart zeilen, Dateiart datei, char trennzeichen, boolean kopfzeile,
                            String zeichensatz, boolean formelschutz, List<Spalte> spalten) {

    /** Wofür eine Zeile der Datei steht. */
    public enum Zeilenart { EINZEL, MANNSCHAFT }

    public enum Dateiart { CSV, EXCEL }

    /** So viele Schützen je Mannschaft haben eigene Spalten: die größte Mannschaft, die eine Regel erlaubt. */
    public static final int MITGLIEDER = Mannschaftsregel.ALLE.values().stream().mapToInt(Mannschaftsregel::maxSchuetzen).max().orElseThrow();

    public ExportVorlage {
        spalten = spalten == null ? List.of() : List.copyOf(spalten);
    }

    /** CSV-Datei mit einer Zeile je Schütze. */
    public ExportVorlage(String name, char trennzeichen, boolean kopfzeile, String zeichensatz, List<Spalte> spalten) {
        this(name, Zeilenart.EINZEL, Dateiart.CSV, trennzeichen, kopfzeile, zeichensatz, true, spalten);
    }

    public ExportVorlage mitDatei(Dateiart neu) {
        return new ExportVorlage(name, zeilen, neu, trennzeichen, kopfzeile, zeichensatz, formelschutz, spalten);
    }

    /** Eigene Vorlage unter diesem Namen, immer mit Formelschutz. */
    public ExportVorlage eigene(String neuerName) {
        return new ExportVorlage(neuerName, zeilen, datei, trennzeichen, kopfzeile, zeichensatz, true, spalten);
    }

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
        return new ExportVorlage("Ergebnisse Mannschaften", Zeilenart.MANNSCHAFT, Dateiart.CSV, ';', true, "windows-1252", false, List.of(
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
        return new ExportVorlage("Apollon Ergebnisse Einzel", Zeilenart.EINZEL, Dateiart.CSV, ';', true, "windows-1252", false, List.of(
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

    /**
     * Spalten der Datei „Apollon_Ergebnisse_Mann.xlsx“ (Handbuch 13.2.4). Der vierte Schütze heißt dort wirklich
     * E_Teiln_4 und rang ist klein geschrieben, so steht es auch in der Tabelle Exp_excel_mann der alten Datenbank.
     */
    public static ExportVorlage apollonMannschaft() {
        List<Spalte> s = new ArrayList<>(List.of(
                Spalte.feld("Mannschaft", "mannschaft"),
                Spalte.feld("M_Klasse", "klasse_nr"),
                Spalte.feld("M_K_Name", "klasse_name"),
                Spalte.feld("M_k_Zif", "spo_ziffer"),
                Spalte.feld("VereinsNrV", "vereinsnummer"),
                Spalte.feld("Land", "land"),
                Spalte.feld("MGesSum", "ringe_gesamt"),
                Spalte.feld("MZehnG", "zaehler1_gesamt"),
                Spalte.feld("MNeunG", "zaehler2_gesamt")));
        for (int n = 1; n <= MITGLIEDER; n++) {
            s.add(Spalte.feld((n == 4 ? "E_Teiln_" : "Teiln_") + n, "m" + n + "_name"));
            s.add(Spalte.feld("Pass_nr_" + n, "m" + n + "_passnummer"));
            s.add(Spalte.feld("GesSum_" + n, "m" + n + "_ringe"));
            s.add(Spalte.feld("E_Klasse_" + n, "m" + n + "_klasse_nr"));
            s.add(Spalte.feld("E_K_Zif_" + n, "m" + n + "_spo_ziffer"));
        }
        s.add(Spalte.feld("rang", "rang"));
        return new ExportVorlage("Apollon Ergebnisse Mannschaft", Zeilenart.MANNSCHAFT, Dateiart.CSV, ';', true, "windows-1252", false, s);
    }
}
