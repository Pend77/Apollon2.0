package de.apollon.domain.export;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Schreibt Zeilen nach einer {@link ExportVorlage} als CSV-Text. */
public final class CsvExport {

    private CsvExport() {
    }

    /** Prüft eine Vorlage im Wizard, bevor sie gespeichert wird. */
    public static List<String> pruefe(ExportVorlage v) {
        List<String> m = new ArrayList<>();
        if (v.spalten().isEmpty()) m.add("Die Vorlage hat keine Spalten.");
        for (ExportVorlage.Spalte s : v.spalten()) {
            if (s.feld() == null && s.festwert() == null) {
                m.add("Spalte \"" + s.ueberschrift() + "\" hat weder Feld noch festen Wert.");
            } else if (s.feld() != null && !Feldkatalog.bekannt(s.feld())) {
                m.add("Spalte \"" + s.ueberschrift() + "\": unbekanntes Feld " + s.feld() + ".");
            }
        }
        return m;
    }

    public static String schreibe(ExportVorlage v, List<Map<String, Object>> zeilen) {
        StringBuilder sb = new StringBuilder();
        if (v.kopfzeile()) {
            List<String> kopf = v.spalten().stream().map(ExportVorlage.Spalte::ueberschrift).toList();
            zeile(sb, kopf, v.trennzeichen());
        }
        for (Map<String, Object> z : zeilen) {
            List<String> werte = new ArrayList<>();
            for (ExportVorlage.Spalte s : v.spalten()) werte.add(wert(s, z));
            zeile(sb, werte, v.trennzeichen());
        }
        return sb.toString();
    }

    private static String wert(ExportVorlage.Spalte s, Map<String, Object> z) {
        if (s.festwert() != null) return s.festwert();
        Object o = z.get(s.feld());
        if (o == null) return "";
        if (o instanceof LocalDate d) {
            return s.format() == null ? d.toString() : d.format(DateTimeFormatter.ofPattern(s.format()));
        }
        if (o instanceof Boolean b) return b ? "X" : "";
        return o.toString();
    }

    private static void zeile(StringBuilder sb, List<String> werte, char trenner) {
        for (int i = 0; i < werte.size(); i++) {
            if (i > 0) sb.append(trenner);
            sb.append(maskiere(werte.get(i), trenner));
        }
        sb.append("\r\n");
    }

    static String maskiere(String w, char trenner) {
        boolean noetig = w.indexOf(trenner) >= 0 || w.indexOf('"') >= 0 || w.indexOf('\n') >= 0 || w.indexOf('\r') >= 0;
        return noetig ? '"' + w.replace("\"", "\"\"") + '"' : w;
    }
}
