package de.apollon.domain.altdaten;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Alle gelesenen Tabellen des alten Apollon, aus einer oder mehreren Dateien (14 M15). */
public final class Altbestand {

    /**
     * Nur diese Tabellen werden gelesen. {@code ftp-parameter} mit Zugangsdaten gehört bewusst nicht dazu, ebenso
     * wenig die Zwischenstände {@code Temp} und {@code egr3kop}.
     */
    public static final List<String> TABELLEN = List.of("Klassen", "Rekorde", "NamenTabelle", "VerNr", "Turnier_Typ",
            "TitelG", "Titel1", "Startzeit_durch", "Grundtabelle", "eGruppe1", "eGruppe2", "eGruppe3", "eGruppe4",
            "eGruppe5", "eGruppe6", "Einzel_Zusatz", "MannschaftsTabelle", "mGruppe1", "mGruppe2", "mGruppe3",
            "mGruppe4", "mGruppe5", "mGruppe6");

    private final Map<String, List<Altzeile>> tabellen = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    /** Der Name, wie er in {@link #TABELLEN} steht, null wenn die Tabelle nicht gebraucht wird. */
    public static String bekannt(String name) {
        return TABELLEN.stream().filter(t -> t.equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    public void ergaenze(String tabelle, List<Altzeile> zeilen) {
        tabellen.computeIfAbsent(tabelle, t -> new ArrayList<>()).addAll(zeilen);
    }

    public List<Altzeile> tabelle(String name) {
        return tabellen.getOrDefault(name, List.of());
    }

    public boolean leer() {
        return tabellen.isEmpty();
    }
}
