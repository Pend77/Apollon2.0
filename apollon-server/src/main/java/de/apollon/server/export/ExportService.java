package de.apollon.server.export;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.apollon.domain.export.CsvExport;
import de.apollon.domain.export.ExportVorlage;
import de.apollon.domain.export.ExportVorlage.Dateiart;
import de.apollon.domain.export.ExportVorlage.Spalte;
import de.apollon.domain.export.ExportVorlage.Zeilenart;
import de.apollon.domain.export.Feldkatalog;
import de.apollon.server.datei.Tabellendatei;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import de.apollon.server.vorlage.VorlageService.NameVergeben;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.Charset;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Export mit eigenen Spalten (14 M12, 02_Wizards Abschnitt Export- und Import-Wizard). Zwei Vorlagen mit den Spalten des
 * alten Apollon liefert das Programm mit, eigene stehen in {@code export_vorlage}.
 */
@Service
public class ExportService {

    private static final int VORSCHAUZEILEN = 5;

    /** Schlüssel der mitgelieferten Vorlagen in fester Reihenfolge. Eigene heißen „eigene-3“. */
    private static final Map<String, ExportVorlage> MITGELIEFERT = new LinkedHashMap<>();

    static {
        MITGELIEFERT.put("apollon-einzel", ExportVorlage.apollonEinzel());
        MITGELIEFERT.put("apollon-mannschaft", ExportVorlage.apollonMannschaft());
    }

    public record Eintrag(String schluessel, boolean mitgeliefert, ExportVorlage vorlage) {
    }

    /** Alles für den Assistenten: Vorlagen und die Felder je Zeilenart. */
    public record Uebersicht(List<Eintrag> vorlagen, Map<Zeilenart, Collection<Feldkatalog.Feld>> felder) {
    }

    /**
     * @param zeilen höchstens fünf echte Zeilen, Zellen wie in der Datei
     * @param gesamt so viele Zeilen hat die ganze Datei
     */
    public record Vorschau(List<String> kopf, List<List<String>> zeilen, int gesamt, List<String> hinweise) {
    }

    /** @param ohneFeld Überschriften, zu denen Apollon kein Feld gefunden hat */
    public record Beispiel(Dateiart datei, List<Spalte> spalten, List<String> ohneFeld) {
    }

    public record Datei(String name, Dateiart art, String zeichensatz, byte[] inhalt) {
    }

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ExportZeilen daten;
    private final TurnierRepository turniere;

    public ExportService(JdbcTemplate jdbc, ObjectMapper json, ExportZeilen daten, TurnierRepository turniere) {
        this.turniere = turniere;
        this.jdbc = jdbc;
        this.json = json;
        this.daten = daten;
    }

    @Transactional(readOnly = true)
    public Uebersicht uebersicht() {
        List<Eintrag> vorlagen = new ArrayList<>();
        MITGELIEFERT.forEach((k, v) -> vorlagen.add(new Eintrag(k, true, v)));
        vorlagen.addAll(jdbc.query("SELECT id, inhalt FROM export_vorlage ORDER BY LOWER(name)",
                (rs, i) -> new Eintrag("eigene-" + rs.getLong("id"), false, lies(rs.getString("inhalt")))));
        Map<Zeilenart, Collection<Feldkatalog.Feld>> felder = new LinkedHashMap<>();
        for (Zeilenart a : Zeilenart.values()) felder.put(a, Feldkatalog.felder(a));
        return new Uebersicht(vorlagen, felder);
    }

    /** @param ersetzen false: Gibt es den Namen schon, kommt {@link NameVergeben} und die Oberfläche fragt nach */
    @Transactional
    public Eintrag speichern(ExportVorlage v, boolean ersetzen) {
        if (v == null || v.name() == null || v.name().isBlank()) {
            throw new IllegalArgumentException("Unter welchem Namen soll die Vorlage gespeichert werden?");
        }
        String name = v.name().trim();
        if (name.length() > 200) throw new IllegalArgumentException("Der Name ist zu lang, höchstens 200 Zeichen.");
        if (MITGELIEFERT.values().stream().anyMatch(m -> m.name().equalsIgnoreCase(name))) {
            throw new IllegalArgumentException("„" + name + "“ ist eine mitgelieferte Vorlage und bleibt, wie sie ist. Bitte einen anderen Namen wählen.");
        }
        ExportVorlage neu = v.eigene(name);
        pruefe(neu);
        List<Long> da = jdbc.queryForList("SELECT id FROM export_vorlage WHERE LOWER(name) = LOWER(?)", Long.class, name);
        if (!da.isEmpty() && !ersetzen) throw new NameVergeben(name);
        if (da.isEmpty()) {
            jdbc.update("INSERT INTO export_vorlage (name, inhalt, erstellt_am) VALUES (?, ?, ?)", name, schreibe(neu), LocalDateTime.now());
        } else {
            jdbc.update("UPDATE export_vorlage SET name = ?, inhalt = ? WHERE id = ?", name, schreibe(neu), da.get(0));
        }
        long id = jdbc.queryForObject("SELECT id FROM export_vorlage WHERE name = ?", Long.class, name);
        return new Eintrag("eigene-" + id, false, neu);
    }

    @Transactional
    public void loeschen(String schluessel) {
        if (MITGELIEFERT.containsKey(schluessel)) throw new IllegalArgumentException("Mitgelieferte Vorlagen lassen sich nicht löschen.");
        if (jdbc.update("DELETE FROM export_vorlage WHERE id = ?", id(schluessel)) == 0) throw gibtEsNicht();
    }

    /** Die ersten fünf echten Zeilen einer Vorlage, die noch nicht gespeichert sein muss. */
    @Transactional(readOnly = true)
    public Vorschau vorschau(long turnierId, ExportVorlage v) {
        pruefe(v);
        List<Map<String, Object>> alle = daten.zeilen(turnierId, v.zeilen(), mitAbgemeldeten(v));
        List<List<String>> zeilen = alle.stream().limit(VORSCHAUZEILEN)
                .map(z -> v.spalten().stream().map(s -> CsvExport.text(s, z)).toList()).toList();
        List<String> hinweise = new ArrayList<>();
        if (alle.isEmpty()) {
            hinweise.add(v.zeilen() == Zeilenart.MANNSCHAFT ? "Dieses Turnier hat noch keine Mannschaften mit Ergebnis."
                    : "Dieses Turnier hat noch keine Ergebnisse von Schützen.");
        }
        if (v.datei() == Dateiart.CSV) {
            var zeichen = Charset.forName(v.zeichensatz()).newEncoder();
            long verloren = alle.stream().filter(z -> v.spalten().stream().anyMatch(s -> !zeichen.canEncode(CsvExport.text(s, z)))).count();
            if (verloren > 0) {
                hinweise.add((verloren == 1 ? "Eine Zeile enthält" : verloren + " Zeilen enthalten") + " Buchstaben, die der Windows-Zeichensatz nicht kennt. "
                        + "In der Datei steht dort ein Fragezeichen. Mit UTF-8 oder als Excel-Datei bleiben sie erhalten.");
            }
        }
        return new Vorschau(v.spalten().stream().map(Spalte::ueberschrift).toList(), zeilen, alle.size(), hinweise);
    }

    /** @param art null = wie in der Vorlage festgelegt */
    @Transactional(readOnly = true)
    public Datei datei(long turnierId, String schluessel, Dateiart art) {
        ExportVorlage v = vorlage(schluessel);
        if (art != null) v = v.mitDatei(art);
        List<Map<String, Object>> zeilen = daten.zeilen(turnierId, v.zeilen(), mitAbgemeldeten(v));
        byte[] inhalt = v.datei() == Dateiart.EXCEL ? ExcelExport.schreibe(v, zeilen)
                : CsvExport.schreibe(v, zeilen).getBytes(Charset.forName(v.zeichensatz()));
        String name = v.name().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
        return new Datei(name + " " + turnierId + (v.datei() == Dateiart.EXCEL ? ".xlsx" : ".csv"), v.datei(), v.zeichensatz(), inhalt);
    }

    /**
     * Die CSV-Datei aus W8 mit einem Klick, bitgleich wie vor M12. Ein reines Mannschaftsturnier (07 H2) hat keine
     * Einzelwertung, dort steht eine Zeile je Mannschaft.
     */
    @Transactional(readOnly = true)
    public byte[] apollonCsv(long turnierId) {
        ExportVorlage v = turniere.findById(turnierId).map(Turnier::isNurMannschaften).orElse(false)
                ? ExportVorlage.mannschaften() : ExportVorlage.apollonEinzel();
        return CsvExport.schreibe(v, daten.zeilen(turnierId, v.zeilen(), mitAbgemeldeten(v))).getBytes(Charset.forName(v.zeichensatz()));
    }

    /** Liest die Kopfzeile einer Beispieldatei des Zielsystems und schlägt je Spalte ein Feld vor. */
    public Beispiel beispiel(byte[] inhalt, String dateiname, Zeilenart zeilen) {
        List<List<String>> tabelle = Tabellendatei.lies(inhalt, dateiname);
        // Über der Kopfzeile darf ein Titel stehen: Es zählt die erste Zeile mit mindestens zwei Texten
        List<String> kopf = tabelle.stream().filter(z -> z.stream().filter(w -> !w.isBlank()).count() > 1).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("In der Datei steht keine Kopfzeile mit mindestens zwei Spalten. Ist es die richtige Datei?"));
        int ende = kopf.size();
        while (ende > 0 && kopf.get(ende - 1).isBlank()) ende--;
        List<Spalte> spalten = new ArrayList<>();
        List<String> ohne = new ArrayList<>();
        for (String u : kopf.subList(0, ende)) {
            var feld = Feldkatalog.ausUeberschrift(zeilen, u);
            if (feld.isEmpty()) ohne.add(u);
            spalten.add(feld.map(f -> new Spalte(u, f.schluessel(), null, f.datum() ? "dd.MM.yyyy" : null))
                    .orElseGet(() -> Spalte.fest(u, "")));
        }
        String n = dateiname == null ? "" : dateiname.toLowerCase(Locale.ROOT);
        return new Beispiel(n.endsWith(".xlsx") || n.endsWith(".xls") ? Dateiart.EXCEL : Dateiart.CSV, spalten, ohne);
    }

    private ExportVorlage vorlage(String schluessel) {
        ExportVorlage fest = MITGELIEFERT.get(schluessel);
        if (fest != null) return fest;
        return jdbc.queryForList("SELECT inhalt FROM export_vorlage WHERE id = ?", String.class, id(schluessel)).stream()
                .findFirst().map(this::lies).orElseThrow(ExportService::gibtEsNicht);
    }

    private static long id(String schluessel) {
        if (!schluessel.matches("eigene-\\d{1,18}")) throw gibtEsNicht();
        return Long.parseLong(schluessel.substring("eigene-".length()));
    }

    private static IllegalArgumentException gibtEsNicht() {
        return new IllegalArgumentException("Diese Export-Vorlage gibt es nicht mehr.");
    }

    /** Abgemeldete stehen in keiner Ergebnisliste. In die Datei kommen sie nur, wenn sie das Feld dazu hat. */
    private static boolean mitAbgemeldeten(ExportVorlage v) {
        return v.spalten().stream().anyMatch(s -> "abmeldung_einzel".equals(s.feld()));
    }

    private static void pruefe(ExportVorlage v) {
        List<String> fehler = CsvExport.pruefe(v);
        if (!fehler.isEmpty()) throw new IllegalArgumentException(String.join(" ", fehler));
    }

    private ExportVorlage lies(String inhalt) {
        try {
            return json.readValue(inhalt, ExportVorlage.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Export-Vorlage nicht lesbar", e);
        }
    }

    private String schreibe(ExportVorlage v) {
        try {
            return json.writeValueAsString(v);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Export-Vorlage nicht speicherbar", e);
        }
    }
}
