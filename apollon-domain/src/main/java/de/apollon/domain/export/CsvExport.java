package de.apollon.domain.export;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Schreibt Zeilen nach einer {@link ExportVorlage} als CSV-Text. */
public final class CsvExport {

    private static final String TAG = "dd.MM.yyyy";

    private CsvExport() {
    }

    /** Prüft eine Vorlage im Wizard, bevor sie gespeichert wird. */
    public static List<String> pruefe(ExportVorlage v) {
        List<String> m = new ArrayList<>();
        if (v.zeilen() == null) m.add("Soll jede Zeile für einen Schützen oder für eine Mannschaft stehen?");
        if (v.datei() == null) m.add("Soll es eine Excel-Datei oder eine CSV-Datei werden?");
        if (v.datei() == ExportVorlage.Dateiart.CSV) {
            if (";,\t|".indexOf(v.trennzeichen()) < 0) m.add("Dieses Trennzeichen geht nicht. Möglich sind Semikolon, Komma, Tabulator und senkrechter Strich.");
            if (!List.of("UTF-8", "windows-1252").contains(v.zeichensatz())) m.add("Diesen Zeichensatz kennt Apollon nicht.");
        }
        if (v.spalten().isEmpty()) m.add("Die Vorlage hat keine Spalten.");
        for (ExportVorlage.Spalte s : v.spalten()) {
            String name = "Spalte \"" + s.ueberschrift() + "\"";
            if (s.feld() == null && s.festwert() == null) {
                m.add(name + " hat weder Feld noch festen Wert.");
            } else if (s.feld() != null && v.zeilen() != null && Feldkatalog.feld(v.zeilen(), s.feld()).isEmpty()) {
                m.add(name + ": unbekanntes Feld " + s.feld() + ".");
            } else if (s.format() != null && !formatGueltig(s.format())) {
                m.add(name + ": Das Datumsformat " + s.format() + " geht nicht. Üblich ist TT.MM.JJJJ.");
            }
        }
        return m;
    }

    private static boolean formatGueltig(String format) {
        try {
            return !LocalDate.of(2027, 1, 2).format(DateTimeFormatter.ofPattern(format)).isBlank();
        } catch (IllegalArgumentException | DateTimeException e) {
            return false;
        }
    }

    public static String schreibe(ExportVorlage v, List<Map<String, Object>> zeilen) {
        StringBuilder sb = new StringBuilder();
        if (v.kopfzeile()) {
            zeile(sb, v.spalten().stream().map(s -> schutz(v, s.ueberschrift())).toList(), v.trennzeichen());
        }
        for (Map<String, Object> z : zeilen) {
            zeile(sb, v.spalten().stream().map(s -> {
                String text = text(s, z);
                // Zahlen und Daten schreibt Apollon selbst, sie sind nie eine Formel
                return s.festwert() != null || z.get(s.feld()) instanceof String ? schutz(v, text) : text;
            }).toList(), v.trennzeichen());
        }
        return sb.toString();
    }

    /** Inhalt einer Zelle als Text, wie er in der Datei steht (ohne Schutz und Anführungszeichen). */
    public static String text(ExportVorlage.Spalte s, Map<String, Object> z) {
        if (s.festwert() != null) return s.festwert();
        Object o = z.get(s.feld());
        if (o == null) return "";
        if (o instanceof LocalDate d) {
            return d.format(DateTimeFormatter.ofPattern(s.format() == null ? "yyyy-MM-dd" : s.format()));
        }
        if (o instanceof Boolean b) return b ? "X" : "";
        return o.toString();
    }

    /** Muster für ein Datum, wenn die Spalte keins nennt, z. B. in Excel. */
    public static String datumsformat(ExportVorlage.Spalte s) {
        return s.format() == null ? TAG : s.format();
    }

    /**
     * Excel und LibreOffice führen Zellen aus, die mit =, +, - oder @ beginnen (14 M12 Punkt 3). Ein Name oder Verein
     * kommt aus fremden Meldelisten, darum bekommt er dann ein Hochkomma davor und bleibt Text. Tabulator und
     * Zeilenwechsel am Anfang verdecken das Zeichen nur. Ein einzelnes Zeichen, z. B. „-“, ist keine Formel.
     */
    private static String schutz(ExportVorlage v, String w) {
        if (!v.formelschutz() || w == null || w.strip().length() < 2) return w;
        return "=+-@".indexOf(w.strip().charAt(0)) >= 0 ? "'" + w : w;
    }

    private static void zeile(StringBuilder sb, List<String> werte, char trenner) {
        for (int i = 0; i < werte.size(); i++) {
            if (i > 0) sb.append(trenner);
            sb.append(maskiere(werte.get(i), trenner));
        }
        sb.append("\r\n");
    }

    static String maskiere(String w, char trenner) {
        if (w == null) return "";
        boolean noetig = w.indexOf(trenner) >= 0 || w.indexOf('"') >= 0 || w.indexOf('\n') >= 0 || w.indexOf('\r') >= 0;
        return noetig ? '"' + w.replace("\"", "\"\"") + '"' : w;
    }
}
