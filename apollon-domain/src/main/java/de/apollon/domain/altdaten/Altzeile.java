package de.apollon.domain.altdaten;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/**
 * Eine Zeile einer Tabelle des alten Apollon, alle Werte als Text (14 M15, docs/15_Import_mdb.md). Aus welcher Datei sie
 * kommt (Access, XML oder Excel), spielt hier keine Rolle. Spaltennamen ohne Groß- und Kleinschreibung.
 */
public final class Altzeile {

    private final Map<String, String> werte = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    public Altzeile(Map<String, String> werte) {
        werte.forEach((k, v) -> {
            if (k != null && v != null && !v.isBlank()) this.werte.put(k.trim(), v.trim());
        });
    }

    /** Inhalt der Spalte, null wenn sie leer ist oder fehlt. */
    public String text(String spalte) {
        return werte.get(spalte);
    }

    /** Ganze Zahl, 0 wenn die Spalte leer ist. Access liefert viele Zahlen als Kommazahl. */
    public int zahl(String spalte) {
        return (int) Math.round(komma(spalte));
    }

    public double komma(String spalte) {
        String t = werte.get(spalte);
        if (t == null) return 0;
        try {
            return Double.parseDouble(t.replace(',', '.'));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Nummer als Text, „2004.0“ wird „2004“. */
    public String nummer(String spalte) {
        String t = werte.get(spalte);
        return t == null ? null : t.replaceFirst("^(\\d+)[.,]0+$", "$1");
    }

    /** Datum aus Access und XML (2026-03-06 oder 2026-03-06T00:00) oder als 06.03.2026. */
    public LocalDate tag(String spalte) {
        return Altdatum.tag(werte.get(spalte)).orElse(null);
    }

    public Map<String, String> werte() {
        return Map.copyOf(werte);
    }
}
