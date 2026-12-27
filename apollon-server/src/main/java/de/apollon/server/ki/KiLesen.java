package de.apollon.server.ki;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.apollon.domain.meldung.Limitliste;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Altersgruppe;
import de.apollon.domain.regelwerk.Bogenklasse;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.rekord.Rekordliste;
import de.apollon.server.abschluss.LimitzahlService;
import de.apollon.server.ki.KiTabelle.Feld;
import de.apollon.server.rekord.RekordService;
import de.apollon.server.teilnehmer.TeilnehmerService;
import de.apollon.server.vorlage.Turniervorlage;
import de.apollon.server.vorlage.VorlageService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Die vier Anwendungsfälle der KI (07 Aufgabe I2): Limitzahlen, Rekordlisten, Meldungen und Ausschreibungen. Die KI
 * liest nur, Zuordnung und Prüfung laufen über dieselben Wege wie beim Einlesen einer Datei, und gespeichert wird
 * nichts. Die Oberfläche zeigt eine Vorschau und speichert erst nach Bestätigung.
 * <p>
 * Dokumente mit Personen (Rekorde, Meldungen, Ausschreibungen mit Ansprechpartnern) gehen nur mit ausdrücklicher
 * Zustimmung an die KI (07 I1 Grundsätze). Limitlisten enthalten keine Namen.
 * <p>
 * Nicht transaktional: Die KI kann Minuten brauchen, und die Prüfung der Meldung verwirft ihre eigene Transaktion.
 */
@Service
public class KiLesen {

    /** Ergebnis als Vorschau und als CSV. Mit der CSV wählt die Oberfläche Spalten neu, ohne die KI zu fragen. */
    public record Gelesen<T>(T vorschau, String csv) {
    }

    static final List<Feld> LIMIT = List.of(
            Feld.text("klasse", "Klasse", "Name der Wettkampfklasse, z. B. Recurve Herren"),
            Feld.text("kuerzel", "Kürzel", "Kürzel oder Nummer der Klasse, z. B. 6.20.10, RU18W oder Rc-U15-w"),
            Feld.zahl("ringe", "Limitzahl", "Limitzahl in Ringen"),
            Feld.zahl("plaetze", "Plätze", "Zahl der Startplätze, wenn angegeben"));

    static final List<Feld> REKORD = List.of(
            Feld.text("ebene", "Ebene", "Ebene des Rekords, z. B. Vereinsrekord, Kreisrekord, Landesrekord, Deutscher Rekord"),
            Feld.text("gebiet", "Gebiet", "Verband oder Gebiet, z. B. Kreis Hannover"),
            Feld.text("runde", "Runde", "Runde oder Wettbewerb, wie im Dokument"),
            Feld.text("klasse", "Klasse", "Wettkampfklasse, wie im Dokument"),
            Feld.text("bogen", "Bogen", "Bogenart, wenn eigene Spalte"),
            Feld.text("altersklasse", "Altersklasse", "Altersklasse, wenn eigene Spalte"),
            Feld.text("geschlecht", "Geschlecht", "Geschlecht, wenn eigene Spalte"),
            Feld.text("mannschaft", "Mannschaft", "„Mannschaft“ bei Mannschaftsrekorden, sonst „Einzel“"),
            Feld.zahl("ringe", "Ringe", "Ergebnis in Ringen"),
            Feld.text("inhaber", "Inhaber", "Name des Rekordhalters oder der Mannschaft"),
            Feld.text("verein", "Verein", null),
            Feld.text("ort", "Ort", "Ort des Wettkampfs"),
            Feld.text("datum", "Datum", "Tag des Rekords als JJJJ-MM-TT, nur das Jahr als JJJJ"));

    static final List<Feld> MELDUNG = List.of(
            Feld.text("vorname", "Vorname", null),
            Feld.text("nachname", "Nachname", null),
            Feld.text("verein", "Verein", null),
            Feld.text("bogen", "Bogen", "Bogenart, z. B. Recurve, Compound, Blankbogen, Langbogen"),
            new Feld("geschlecht", "Geschlecht", "m für männlich, w für weiblich", false, List.of("m", "w")),
            Feld.text("geburtsdatum", "Geburtsdatum", "als JJJJ-MM-TT"),
            Feld.text("pass", "Passnummer", "Pass- oder Mitgliedsnummer"),
            Feld.zahl("startgruppe", "Startgruppe", "gewünschte Startgruppe als Zahl, wenn angegeben"));

    private final KiDienst ki;
    private final ObjectMapper json;
    private final LimitzahlService limitzahlen;
    private final RekordService rekorde;
    private final TeilnehmerService teilnehmer;
    private final VorlageService vorlagen;

    public KiLesen(KiDienst ki, ObjectMapper json, LimitzahlService limitzahlen, RekordService rekorde,
                   TeilnehmerService teilnehmer, VorlageService vorlagen) {
        this.ki = ki;
        this.json = json;
        this.limitzahlen = limitzahlen;
        this.rekorde = rekorde;
        this.teilnehmer = teilnehmer;
        this.vorlagen = vorlagen;
    }

    // ------------------------------------------------------------------ Limitzahlen (E2)

    /** PDF oder Foto einer Limitliste. Keine Namen, keine Zustimmung nötig. */
    public Gelesen<LimitzahlService.Vorschau> limitzahlen(long turnierId, Dokument d) {
        JsonNode a = ki.lies(d, new Zielschema("""
                Das Dokument ist eine Liste mit Limitzahlen (Qualifikationsringzahlen) für eine Meisterschaft.
                Lies je Wettkampfklasse eine Zeile: Name der Klasse, Kürzel oder Nummer, Limitzahl in Ringen und, wenn \
                angegeben, die Zahl der Plätze. Überschriften, Fußnoten und Summen gehören nicht dazu.""",
                KiTabelle.schema(json, LIMIT)));
        List<List<String>> t = KiTabelle.tabelle(a, LIMIT);
        leer(t, "Limitzahlen");
        Map<Limitliste.Spalte, Integer> spalten = new EnumMap<>(Limitliste.Spalte.class);
        spalten.put(Limitliste.Spalte.KLASSE, 0);
        spalten.put(Limitliste.Spalte.KUERZEL, 1);
        spalten.put(Limitliste.Spalte.RINGE, 2);
        spalten.put(Limitliste.Spalte.PLAETZE, 3);
        return new Gelesen<>(limitzahlen.vorschau(turnierId, t, spalten), KiTabelle.csv(t));
    }

    // ------------------------------------------------------------------ Rekorde (F1)

    /** PDF der Rekordliste eines Verbands. Enthält Namen. */
    public Gelesen<RekordService.Vorschau> rekorde(Dokument d, Rekordliste.Vorgabe vorgabe, boolean zustimmung, Anbieter anbieter) {
        zustimmung(zustimmung);
        JsonNode a = ki.lies(d, new Zielschema("""
                Das Dokument ist eine Rekordliste im Bogenschießen. Lies je Rekord eine Zeile. Steht etwas für viele \
                Zeilen nur einmal da, etwa die Klasse als Zwischenüberschrift, die Runde oder die Ebene im Titel, \
                schreibe es in jede Zeile. Bogen, Altersklasse und Geschlecht nur, wenn sie getrennt von der Klasse \
                stehen.""", KiTabelle.schema(json, REKORD)), anbieter);
        List<List<String>> t = KiTabelle.tabelle(a, REKORD);
        leer(t, "Rekorde");
        Map<Rekordliste.Spalte, Integer> spalten = new EnumMap<>(Rekordliste.Spalte.class);
        Rekordliste.Spalte[] reihe = {Rekordliste.Spalte.EBENE, Rekordliste.Spalte.GEBIET, Rekordliste.Spalte.RUNDE,
                Rekordliste.Spalte.KLASSE, Rekordliste.Spalte.BOGEN, Rekordliste.Spalte.ALTERSKLASSE,
                Rekordliste.Spalte.GESCHLECHT, Rekordliste.Spalte.MANNSCHAFT, Rekordliste.Spalte.RINGE,
                Rekordliste.Spalte.INHABER, Rekordliste.Spalte.VEREIN, Rekordliste.Spalte.ORT, Rekordliste.Spalte.DATUM};
        // Leere Spalten bleiben weg, damit die Vorgaben des Büros (Ebene, Gebiet, Runde) gelten
        for (int i = 0; i < reihe.length; i++) {
            final int spalte = i;
            if (t.stream().skip(1).anyMatch(z -> !z.get(spalte).isEmpty())) spalten.put(reihe[i], i);
        }
        if (vorgabe.runde() != null) spalten.remove(Rekordliste.Spalte.RUNDE);
        return new Gelesen<>(rekorde.vorschau(t, vorgabe, spalten), KiTabelle.csv(t));
    }

    // ------------------------------------------------------------------ Meldungen

    /**
     * Vereinsmeldung als PDF, Foto, Excel oder E-Mail-Text. Liefert die Prüfung des Imports (W2), nichts wird
     * gespeichert. Wer schon im Schützenstamm steht, ist in der Vorschau markiert.
     */
    public Gelesen<List<TeilnehmerService.ImportZeile>> meldung(long turnierId, Dokument d, boolean zustimmung, Anbieter anbieter) {
        zustimmung(zustimmung);
        JsonNode a = ki.lies(d, new Zielschema("""
                Das Dokument ist eine Meldung von Schützen zu einem Bogenturnier, etwa eine Liste oder eine E-Mail \
                eines Vereins. Lies je gemeldeten Start eine Zeile. Steht der Verein nur einmal da, etwa als Absender, \
                schreibe ihn in jede Zeile. Startet jemand mit zwei Bögen, sind das zwei Zeilen. Teile Namen in Vorname \
                und Nachname. Das Geschlecht nur, wenn es im Dokument steht oder aus der Klasse folgt, etwa Damen oder \
                Herren.""", KiTabelle.schema(json, MELDUNG)), anbieter);
        List<List<String>> t = KiTabelle.tabelle(a, MELDUNG);
        leer(t, "Meldungen");
        String csv = KiTabelle.csv(t);
        return new Gelesen<>(teilnehmer.importieren(turnierId, csv, true), csv);
    }

    // ------------------------------------------------------------------ Ausschreibung (W1)

    /**
     * Ausschreibung als PDF, Foto oder Text. Liefert die Vorbelegung für W1 wie bei einer Vorlage. Klassen, die es in
     * der Runde nicht gibt, fallen mit Hinweis weg.
     */
    public VorlageService.Vorbelegung ausschreibung(Dokument d, boolean zustimmung, Anbieter anbieter) {
        zustimmung(zustimmung);
        JsonNode a = ki.lies(d, new Zielschema(ausschreibungAnweisung(), ausschreibungSchema()), anbieter);
        List<String> hinweise = new ArrayList<>();
        hinweise.add("Aus der Ausschreibung gelesen. Bitte jeden Schritt prüfen.");

        Regelwerk regelwerk = enumWert(Regelwerk.class, a.path("regelwerk").asText(null));
        if (regelwerk == null) {
            regelwerk = Regelwerk.DSB;
            hinweise.add("Das Regelwerk steht nicht in der Ausschreibung, vorgeschlagen ist DSB.");
        }
        Regelwerksdefinition regeln = regelwerk.definition();
        String rundeText = a.path("runde").asText(null);
        Runde runde = regeln.runden().stream().filter(r -> r.schluessel().equals(rundeText)).findFirst().orElse(null);
        if (runde == null) {
            runde = regeln.runden().get(0);
            hinweise.add("Die Runde war nicht zu erkennen, vorgeschlagen ist " + runde.name() + ".");
        }

        LocalDate datum = datum(a.path("datum").asText(null));
        List<Turniervorlage.Startgruppe> gruppen = new ArrayList<>();
        for (JsonNode g : a.path("startgruppen")) {
            LocalDate tag = datum(g.path("datum").asText(null));
            if (datum == null) datum = tag;
            int abstand = tag == null || datum == null ? 0 : (int) Math.max(0, ChronoUnit.DAYS.between(datum, tag));
            gruppen.add(new Turniervorlage.Startgruppe(abstand, uhrzeit(g.path("uhrzeit").asText(null))));
        }
        if (datum == null) hinweise.add("Das Datum steht nicht in der Ausschreibung.");

        boolean finale = a.path("finale").asBoolean(false);
        BigDecimal startgeld = a.path("startgeld").isNumber() ? a.path("startgeld").decimalValue() : null;
        List<Turniervorlage.KlasseVorlage> klassen = new ArrayList<>();
        for (JsonNode k : a.path("klassen")) {
            Geschlecht g = enumWert(Geschlecht.class, k.path("geschlecht").asText(null));
            if (g == null) continue;
            String bogen = k.path("bogenklasse").asText("");
            String alter = k.path("altersgruppe").asText("");
            // Vorauswahl der Finalklassen je Klasse (11 L2)
            int finalgroesse = finale && !bogen.isBlank() && !alter.isBlank()
                    ? regeln.finalgroesseVorschlag(runde, new Klassenkennung(bogen, alter, g)) : 0;
            // Plätze je Klasse, wenn die Ausschreibung sie nennt (11 L1 Punkt 9)
            Integer plaetze = k.path("plaetze").isIntegralNumber() && k.path("plaetze").asInt() > 0 ? k.path("plaetze").asInt() : null;
            klassen.add(new Turniervorlage.KlasseVorlage(bogen, alter,
                    g, finalgroesse, null, startgeld, null, null, null, null, plaetze, null, null, null, null));
        }
        if (klassen.isEmpty()) hinweise.add("In der Ausschreibung stehen keine Klassen, bitte in Schritt 6 wählen.");

        boolean meisterschaft = a.path("meisterschaft").asBoolean(false);
        Ebene ebene = enumWert(Ebene.class, a.path("ebene").asText(null));
        String name = a.path("name").asText(null);
        Turniervorlage v = new Turniervorlage(Turniervorlage.ART, Turniervorlage.FORMAT, name, name, datum, regelwerk,
                runde.schluessel(), a.path("ort").asText(null), a.path("veranstalter").asText(null),
                runde.standardDistanzen(), gruppen, meisterschaft, finale, false, a.path("mannschaften").asBoolean(false),
                meisterschaft ? ebene : null, false, null, null, false, null, null, null, null, null, null, null, null,
                null, klassen, List.of(), null, platzplanung(a, klassen), null, false, null, null);
        return vorlagen.vorbelegung(v, "ki:ausschreibung", d.name() == null ? "Ausschreibung" : d.name(), null, datum,
                false, hinweise);
    }

    /** Scheiben und Plätze, wenn die Ausschreibung sie nennt (11 L1 Punkt 9), sonst null. */
    private static Turniervorlage.Platzplanung platzplanung(JsonNode a, List<Turniervorlage.KlasseVorlage> klassen) {
        Integer scheiben = a.path("scheiben").isIntegralNumber() && a.path("scheiben").asInt() > 0 ? a.path("scheiben").asInt() : null;
        boolean jeKlasse = klassen.stream().anyMatch(k -> k.plaetze() != null);
        if (scheiben == null && !jeKlasse) return null;
        return new Turniervorlage.Platzplanung(scheiben, null, scheiben != null && jeKlasse, null);
    }

    /** Liste aller Regelwerke mit Runden, Bögen und Altersgruppen, damit die KI Schlüssel statt Texte liefert. */
    private static String ausschreibungAnweisung() {
        StringBuilder sb = new StringBuilder("""
                Das Dokument ist die Ausschreibung eines Bogenturniers. Lies die Angaben für die Anlage des Turniers.
                Regelwerk, Runde, Bogenklasse und Altersgruppe gibst du als Schlüssel aus der folgenden Liste an.
                Passt nichts, setze null. Je ausgeschriebener Klasse eine Zeile in klassen, Damen und Herren getrennt
                (Geschlecht WEIBLICH oder MAENNLICH, gemischte Klassen GEMISCHT). Startgruppen sind die Starts mit
                eigenem Datum und eigener Uhrzeit (Einlass oder Beginn des Schießens). datum ist der erste Turniertag.
                Uhrzeiten als HH:MM. startgeld ist das Startgeld für Erwachsene in Euro.
                scheiben ist die Zahl der Scheiben oder Ziele, plaetze die Zahl der Startplätze einer Klasse, nur wenn
                sie in der Ausschreibung stehen.

                """);
        for (Regelwerk r : Regelwerk.values()) {
            Regelwerksdefinition def = r.definition();
            sb.append("Regelwerk ").append(r.name()).append(" (").append(r.bezeichnung()).append(")\n");
            sb.append("  Runden: ");
            def.runden().forEach(x -> sb.append(x.schluessel()).append(" = ").append(x.name()).append("; "));
            sb.append("\n  Bögen: ");
            for (Bogenklasse b : def.bogenklassen()) sb.append(b.schluessel()).append(" = ").append(b.name()).append("; ");
            sb.append("\n  Altersgruppen: ");
            for (Altersgruppe g : def.altersgruppen()) {
                sb.append(g.schluessel()).append(" = ").append(g.nameM());
                if (g.nameW() != null && !g.nameW().equals(g.nameM())) sb.append(" / ").append(g.nameW());
                sb.append("; ");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private ObjectNode ausschreibungSchema() {
        ObjectNode s = objekt();
        ObjectNode p = (ObjectNode) s.get("properties");
        feld(s, "name", "string", "Name des Turniers");
        feld(s, "datum", "string", "erster Turniertag als JJJJ-MM-TT");
        feld(s, "ort", "string", "Ort der Sportstätte");
        feld(s, "veranstalter", "string", "ausrichtender Verein oder Verband");
        aufzaehlung(s, "regelwerk", Arrays.stream(Regelwerk.values()).map(Enum::name).toList());
        feld(s, "runde", "string", "Schlüssel der Runde");
        p.putObject("meisterschaft").put("type", "boolean");
        ((ArrayNode) s.get("required")).add("meisterschaft");
        aufzaehlung(s, "ebene", Arrays.stream(Ebene.values()).map(Enum::name).toList());
        p.putObject("finale").put("type", "boolean").put("description", "Gibt es ein Finale im Satzsystem?");
        ((ArrayNode) s.get("required")).add("finale");
        p.putObject("mannschaften").put("type", "boolean").put("description", "Gibt es eine Mannschaftswertung?");
        ((ArrayNode) s.get("required")).add("mannschaften");
        p.putObject("startgeld").putArray("type").add("number").add("null");
        ((ArrayNode) s.get("required")).add("startgeld");
        // Freiwillig, damit ältere Antworten gültig bleiben (11 L1 Punkt 9)
        p.putObject("scheiben").putArray("type").add("integer").add("null");

        ObjectNode gruppe = objekt();
        feld(gruppe, "datum", "string", "Tag als JJJJ-MM-TT");
        feld(gruppe, "uhrzeit", "string", "Beginn als HH:MM");
        ObjectNode gruppen = p.putObject("startgruppen");
        gruppen.put("type", "array");
        gruppen.set("items", gruppe);
        ((ArrayNode) s.get("required")).add("startgruppen");

        ObjectNode klasse = objekt();
        ObjectNode kp = (ObjectNode) klasse.get("properties");
        kp.putObject("bogenklasse").put("type", "string");
        kp.putObject("altersgruppe").put("type", "string");
        ArrayNode ge = kp.putObject("geschlecht").put("type", "string").putArray("enum");
        Arrays.stream(Geschlecht.values()).forEach(g -> ge.add(g.name()));
        kp.putObject("plaetze").putArray("type").add("integer").add("null");
        ((ArrayNode) klasse.get("required")).add("bogenklasse").add("altersgruppe").add("geschlecht");
        ObjectNode klassen = p.putObject("klassen");
        klassen.put("type", "array");
        klassen.set("items", klasse);
        ((ArrayNode) s.get("required")).add("klassen");
        return s;
    }

    private ObjectNode objekt() {
        ObjectNode o = json.createObjectNode();
        o.put("type", "object");
        o.put("additionalProperties", false);
        o.putObject("properties");
        o.putArray("required");
        return o;
    }

    /** Text oder null, Pflichtfeld. */
    private static void feld(ObjectNode objekt, String name, String typ, String beschreibung) {
        ObjectNode f = ((ObjectNode) objekt.get("properties")).putObject(name);
        f.putArray("type").add(typ).add("null");
        if (beschreibung != null) f.put("description", beschreibung);
        ((ArrayNode) objekt.get("required")).add(name);
    }

    /**
     * Auswahl oder null, Pflichtfeld. Als anyOf mit eigenem Zweig für null, so verlangt es die Doku bei enum
     * (platform.claude.com/docs/en/build-with-claude/structured-outputs/schema-rules, Nonstandard keywords, gelesen am
     * 26.12.2026, 11 L4 Punkt 6).
     */
    private static void aufzaehlung(ObjectNode objekt, String name, List<String> werte) {
        ObjectNode f = ((ObjectNode) objekt.get("properties")).putObject(name);
        KiTabelle.auswahlOderNull(f, "string", werte);
        ((ArrayNode) objekt.get("required")).add(name);
    }

    // ------------------------------------------------------------------ Hilfen

    /** Die Frage nennt den eingestellten Anbieter (11 L5 Punkt 5), auf diesem Rechner sagt sie das. */
    private void zustimmung(boolean zustimmung) {
        if (!zustimmung) {
            throw new IllegalArgumentException("Das Dokument enthält Namen. Soll es zur Auswertung " + ki.ziel() + " gesendet werden? "
                    + "Ohne Zustimmung geht es nicht an die KI.");
        }
    }

    private static void leer(List<List<String>> t, String was) {
        if (t.size() < 2) throw new KiFehler("Die KI hat in dem Dokument keine " + was + " gefunden. Bitte von Hand eingeben.");
    }

    private static <E extends Enum<E>> E enumWert(Class<E> art, String text) {
        if (text == null || text.isBlank()) return null;
        try {
            return Enum.valueOf(art, text.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static LocalDate datum(String text) {
        if (text == null || text.isBlank()) return null;
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static LocalTime uhrzeit(String text) {
        if (text == null || !text.trim().matches("\\d{1,2}:\\d{2}")) return null;
        String[] t = text.trim().split(":");
        int h = Integer.parseInt(t[0]);
        int m = Integer.parseInt(t[1]);
        return h < 24 && m < 60 ? LocalTime.of(h, m) : null;
    }
}
