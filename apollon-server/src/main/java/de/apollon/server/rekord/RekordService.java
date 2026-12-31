package de.apollon.server.rekord;

import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Altersgruppe;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.rekord.Rekord;
import de.apollon.domain.rekord.Rekordbestand;
import de.apollon.domain.rekord.Rekordebene;
import de.apollon.domain.rekord.Rekordliste;
import de.apollon.domain.rekord.Rekordliste.Spalte;
import de.apollon.server.datei.Tabellendatei;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.apollon.server.stamm.StammProtokoll;
import de.apollon.server.stamm.StammProtokoll.Art;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Rekorde im Stamm (07 Aufgabe F1). Sie gehören zu keinem Turnier und bleiben beim Löschen eines Turniers erhalten.
 * Welcher Rekord gilt und welcher abgelöst ist, rechnet {@link Rekordbestand} nach jeder Änderung für alle neu und
 * merkt es in {@code rekord.abgeloest_durch}. Einlesen aus CSV und Excel über {@link Rekordliste}, immer mit Vorschau.
 */
@Service
public class RekordService {

    /** Eingabe für Anlegen, Ändern und Übernehmen. Schlüssel des Regelwerks wie bei den Klassen. */
    public record Eintrag(String regelwerk, String runde, Integer distanzen, String bogenklasse, String altersgruppe,
                          String geschlecht, boolean mannschaft, String ebene, String gebiet, Integer ringe,
                          String inhaber, String inhaberVerein, String ort, LocalDate datum, LocalDate gueltigAb) {
    }

    /**
     * Ein Rekord für die Liste.
     *
     * @param abgeloestDurch id des Nachfolgers, null = gilt
     * @param abgeloestText  z. B. „abgelöst am 21.01.2024 von Max Muster (581)“
     */
    public record Zeile(long id, String regelwerk, String regelwerkName, String runde, String rundeName, Integer distanzen,
                        String bogenklasse, String altersgruppe, String geschlecht, String klasseName, boolean mannschaft,
                        String ebene, String ebeneName, String kuerzel, String gebiet, int ringe, String inhaber,
                        String inhaberVerein, String ort, LocalDate datum, LocalDate gueltigAb, Long abgeloestDurch,
                        String abgeloestText) {
    }

    /** Filter der Stammdaten-Seite. null = alle. */
    public record Filter(String regelwerk, String ebene, String gebiet, String runde, String bogenklasse,
                         String altersgruppe, String geschlecht, Boolean mannschaft, boolean mitAbgeloesten) {
    }

    /** Was die Seite für Auswahllisten braucht. */
    public record Auswahl(List<RegelwerkAuswahl> regelwerke, List<EbeneAuswahl> ebenen, List<String> gebiete) {
    }

    public record RegelwerkAuswahl(String schluessel, String name, List<Wert> runden, List<Wert> bogenklassen,
                                   List<AltersAuswahl> altersgruppen) {
    }

    public record Wert(String schluessel, String name) {
    }

    public record AltersAuswahl(String schluessel, String nameM, String nameW, boolean gemischt) {
    }

    public record EbeneAuswahl(String schluessel, String name, String kuerzel, boolean mitGebiet) {
    }

    /**
     * Eine Zeile der Vorschau.
     *
     * @param eintrag   gelesener Rekord, null bei Fehler
     * @param anzeige   der gelesene Rekord mit Namen, null bei Fehler
     * @param vorhanden genau dieser Rekord steht schon im Stamm und wird nicht noch einmal übernommen
     * @param bisher    geltender Rekord im Stamm für dieselbe Ebene, Runde und Klasse, sonst null
     */
    public record Vorschauzeile(int zeile, String text, String fehler, Eintrag eintrag, Zeile anzeige, boolean vorhanden,
                                Zeile bisher) {
    }

    public record Vorschau(List<String> kopf, Map<String, Integer> spalten, List<Wert> spaltenNamen,
                           List<Vorschauzeile> zeilen, int lesbar, int fehler, int vorhanden) {
    }

    public record Uebernahme(int neu, int vorhanden) {
    }

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final JdbcTemplate jdbc;
    private final StammProtokoll protokoll;

    public RekordService(JdbcTemplate jdbc, StammProtokoll protokoll) {
        this.jdbc = jdbc;
        this.protokoll = protokoll;
    }

    // ------------------------------------------------------------------ Lesen

    @Transactional(readOnly = true)
    public List<Zeile> liste(Filter f) {
        List<Gespeichert> alle = alle();
        Map<Long, Gespeichert> nachId = new HashMap<>();
        alle.forEach(g -> nachId.put(g.rekord().id(), g));
        String gebiet = f.gebiet() == null || f.gebiet().isBlank() ? null : Rekordliste.normal(f.gebiet());
        return alle.stream()
                .filter(g -> f.mitAbgeloesten() || g.abgeloestDurch() == null)
                .filter(g -> passt(f.regelwerk(), g.rekord().regelwerk().name()))
                .filter(g -> passt(f.ebene(), g.rekord().ebene().name()))
                .filter(g -> gebiet == null || (g.rekord().gebiet() != null && Rekordliste.normal(g.rekord().gebiet()).equals(gebiet)))
                .filter(g -> passt(f.runde(), g.rekord().runde()))
                .filter(g -> passt(f.bogenklasse(), g.rekord().klasse().bogenklasse()))
                .filter(g -> passt(f.altersgruppe(), g.rekord().klasse().altersgruppe()))
                .filter(g -> passt(f.geschlecht(), g.rekord().klasse().geschlecht().name()))
                .filter(g -> f.mannschaft() == null || f.mannschaft() == g.rekord().mannschaft())
                .map(g -> zeile(g.rekord(), g.abgeloestDurch(), nachId))
                .sorted(REIHENFOLGE)
                .toList();
    }

    private static boolean passt(String filter, String wert) {
        return filter == null || filter.isBlank() || filter.equals(wert);
    }

    /** Regelwerk, Runde, Ebene von oben nach unten, Gebiet, Klasse, Einzel vor Mannschaft, neueste zuerst. */
    private static final Comparator<Zeile> REIHENFOLGE = Comparator.comparing(Zeile::regelwerk)
            .thenComparing(Zeile::rundeName)
            .thenComparing(z -> -Rekordebene.valueOf(z.ebene()).ordinal())
            .thenComparing(z -> z.gebiet() == null ? "" : z.gebiet())
            .thenComparing(Zeile::klasseName)
            .thenComparing(Zeile::mannschaft)
            .thenComparing(z -> z.abgeloestDurch() != null)
            .thenComparing(z -> z.gueltigAb() != null ? z.gueltigAb() : z.datum() != null ? z.datum() : LocalDate.MIN,
                    Comparator.reverseOrder());

    @Transactional(readOnly = true)
    public Auswahl auswahl() {
        List<RegelwerkAuswahl> regelwerke = Arrays.stream(Regelwerk.values()).filter(Regelwerk::verfuegbar).map(r -> {
            Regelwerksdefinition d = r.definition();
            return new RegelwerkAuswahl(r.name(), r.bezeichnung(),
                    d.runden().stream().map(x -> new Wert(x.schluessel(), x.name())).toList(),
                    d.rekordBogenklassen().stream().map(b -> new Wert(b.schluessel(), b.name())).toList(),
                    d.altersgruppen().stream().map(a -> new AltersAuswahl(a.schluessel(), a.nameM(), a.nameW(), a.gemischt())).toList());
        }).toList();
        List<EbeneAuswahl> ebenen = Arrays.stream(Rekordebene.values())
                .map(e -> new EbeneAuswahl(e.name(), e.bezeichnung(), e.kuerzel(), e.mitGebiet())).toList();
        List<String> gebiete = jdbc.queryForList(
                "SELECT DISTINCT gebiet FROM rekord WHERE gebiet IS NOT NULL AND regelwerk IS NOT NULL ORDER BY gebiet", String.class);
        return new Auswahl(regelwerke, ebenen, gebiete);
    }

    // ------------------------------------------------------------------ Ändern

    @Transactional
    public Zeile anlegen(Eintrag e) {
        Rekord r = pruefe(e);
        long id = einfuegen(r);
        neuOrdnen();
        protokolliere(id, null, anzeige(r));
        return einzeln(id);
    }

    @Transactional
    public Zeile aendern(long id, Eintrag e) {
        vorhanden(id);
        Zeile vorher = gemerkt(id);
        Rekord r = pruefe(e);
        jdbc.update("""
                UPDATE rekord SET regelwerk = ?, runde = ?, distanzen = ?, bogenklasse = ?, altersgruppe = ?, geschlecht = ?,
                  mannschaft = ?, ebene = ?, gebiet = ?, ringe = ?, inhaber = ?, inhaber_verein = ?, ort = ?, datum = ?,
                  gueltig_ab = ? WHERE id = ?""",
                r.regelwerk().name(), r.runde(), r.distanzen(), r.klasse().bogenklasse(), r.klasse().altersgruppe(),
                r.klasse().geschlecht().name(), r.mannschaft(), r.ebene().name(), r.gebiet(), r.ringe(), r.inhaber(),
                r.inhaberVerein(), r.ort(), r.datum(), r.gueltigAb(), id);
        neuOrdnen();
        protokolliere(id, vorher, anzeige(r));
        return einzeln(id);
    }

    /** Löscht einen Rekord. Sein Vorgänger gilt danach wieder, falls kein anderer ihn ablöst. */
    @Transactional
    public void loeschen(long id) {
        vorhanden(id);
        protokolliere(id, gemerkt(id), null);
        jdbc.update("UPDATE rekord SET abgeloest_durch = NULL WHERE abgeloest_durch = ?", id);
        jdbc.update("DELETE FROM rekord WHERE id = ?", id);
        neuOrdnen();
    }

    /** Der Rekord vor der Änderung, null bei alten Zeilen ohne Regelwerk. */
    private Zeile gemerkt(long id) {
        return alle().stream().map(Gespeichert::rekord).filter(r -> r.id() == id).findFirst().map(RekordService::anzeige).orElse(null);
    }

    /**
     * Änderungen von Hand und aus Dateien stehen im Protokoll der Stammdaten (14 M23). Die Übernahme aus einem Turnier
     * steht im Protokoll des Turniers.
     */
    private void protokolliere(long id, Zeile alt, Zeile neu) {
        Zeile z = neu != null ? neu : alt;
        if (z == null) return;
        String wer = z.ebeneName() + (z.gebiet() == null ? "" : " " + z.gebiet()) + ", " + z.rundeName() + ", " + z.klasseName()
                + (z.mannschaft() ? ", Mannschaft" : "");
        if (wer.length() > 200) wer = wer.substring(0, 200);
        if (alt == null || neu == null) {
            protokoll.schreibe(Art.REKORD, id, wer, alt == null ? "Rekord angelegt" : "Rekord gelöscht", kurz(alt), kurz(neu));
            return;
        }
        protokoll.schreibe(Art.REKORD, id, wer, "Regelwerk", alt.regelwerkName(), neu.regelwerkName());
        protokoll.schreibe(Art.REKORD, id, wer, "Runde", alt.rundeName(), neu.rundeName());
        protokoll.schreibe(Art.REKORD, id, wer, "Durchgänge", alt.distanzen(), neu.distanzen());
        protokoll.schreibe(Art.REKORD, id, wer, "Klasse", alt.klasseName(), neu.klasseName());
        protokoll.schreibe(Art.REKORD, id, wer, "Mannschaft", alt.mannschaft() ? "ja" : "nein", neu.mannschaft() ? "ja" : "nein");
        protokoll.schreibe(Art.REKORD, id, wer, "Ebene", alt.ebeneName(), neu.ebeneName());
        protokoll.schreibe(Art.REKORD, id, wer, "Gebiet", alt.gebiet(), neu.gebiet());
        protokoll.schreibe(Art.REKORD, id, wer, "Ringe", alt.ringe(), neu.ringe());
        protokoll.schreibe(Art.REKORD, id, wer, "Inhaber", alt.inhaber(), neu.inhaber());
        protokoll.schreibe(Art.REKORD, id, wer, "Verein", alt.inhaberVerein(), neu.inhaberVerein());
        protokoll.schreibe(Art.REKORD, id, wer, "Ort", alt.ort(), neu.ort());
        protokoll.schreibe(Art.REKORD, id, wer, "Tag", tag(alt.datum()), tag(neu.datum()));
        protokoll.schreibe(Art.REKORD, id, wer, "Gültig ab", tag(alt.gueltigAb()), tag(neu.gueltigAb()));
    }

    private static String kurz(Zeile z) {
        return z == null ? null : z.ringe() + " Ringe, " + z.inhaber() + (z.datum() == null ? "" : ", " + tag(z.datum()));
    }

    private static String tag(LocalDate d) {
        return d == null ? null : d.format(TAG);
    }

    /** Die letzten Änderungen an Rekorden, neueste zuerst. */
    @Transactional(readOnly = true)
    public List<StammProtokoll.Eintrag> aenderungen() {
        return protokoll.lies(Art.REKORD, null);
    }

    private void vorhanden(long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM rekord WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) throw new java.util.NoSuchElementException("Diesen Rekord gibt es nicht mehr.");
    }

    // ------------------------------------------------------------------ Einlesen

    /**
     * Datei lesen und mit dem Stamm vergleichen, ohne zu speichern.
     *
     * @param spalten Spalte (Schlüssel aus {@link Spalte}) zu Index, leer = an der Kopfzeile erkennen
     */
    @Transactional(readOnly = true)
    public Vorschau vorschau(byte[] daten, String dateiname, Rekordliste.Vorgabe vorgabe, Map<Spalte, Integer> spalten) {
        return vorschau(Tabellendatei.lies(daten, dateiname), vorgabe, spalten);
    }

    /** Vorschau aus einer fertigen Tabelle, z. B. von der KI (07 I2). */
    @Transactional(readOnly = true)
    public Vorschau vorschau(List<List<String>> tabelle, Rekordliste.Vorgabe vorgabe, Map<Spalte, Integer> spalten) {
        if (vorgabe.regelwerk() == null) throw new IllegalArgumentException("Nach welchem Regelwerk gelten die Rekorde?");
        if (vorgabe.runde() != null) vorgabe.regelwerk().definition().runde(vorgabe.runde());
        var gelesen = Rekordliste.lies(tabelle, spalten, vorgabe);
        List<Gespeichert> alle = alle();
        Map<Long, Gespeichert> nachId = new HashMap<>();
        alle.forEach(g -> nachId.put(g.rekord().id(), g));
        List<Vorschauzeile> zeilen = new ArrayList<>();
        int lesbar = 0;
        int fehler = 0;
        int doppelt = 0;
        for (Rekordliste.Zeile z : gelesen.zeilen()) {
            if (z.rekord() == null) {
                fehler++;
                zeilen.add(new Vorschauzeile(z.zeilennummer(), z.text(), z.fehler(), null, null, false, null));
                continue;
            }
            Rekord r = z.rekord();
            boolean schonDa = alle.stream().anyMatch(g -> gleich(g.rekord(), r));
            if (schonDa) doppelt++;
            else lesbar++;
            Zeile bisher = alle.stream()
                    .filter(g -> g.abgeloestDurch() == null && g.rekord().schluessel().equals(r.schluessel()))
                    .max(Comparator.comparing((Gespeichert g) -> g.rekord().ab()))
                    .map(g -> zeile(g.rekord(), null, nachId)).orElse(null);
            zeilen.add(new Vorschauzeile(z.zeilennummer(), z.text(), null, eintrag(r), zeile(r, null, nachId), schonDa, bisher));
        }
        Map<String, Integer> sp = new LinkedHashMap<>();
        gelesen.spalten().forEach((k, v) -> sp.put(k.name(), v));
        List<Wert> namen = Arrays.stream(Spalte.values()).map(s -> new Wert(s.name(), s.text())).toList();
        return new Vorschau(gelesen.kopf(), sp, namen, zeilen, lesbar, fehler, doppelt);
    }

    /** Übernimmt die bestätigten Zeilen der Vorschau. Was schon im Stamm steht, wird übersprungen. */
    @Transactional
    public Uebernahme uebernehmen(List<Eintrag> eintraege) {
        List<Rekord> geprueft = eintraege.stream().map(this::pruefe).toList();
        List<Rekord> vorhanden = new ArrayList<>(alle().stream().map(Gespeichert::rekord).toList());
        int neu = 0;
        int doppelt = 0;
        for (Rekord r : geprueft) {
            if (vorhanden.stream().anyMatch(v -> gleich(v, r))) {
                doppelt++;
                continue;
            }
            protokolliere(einfuegen(r), null, anzeige(r));
            vorhanden.add(r);
            neu++;
        }
        neuOrdnen();
        return new Uebernahme(neu, doppelt);
    }

    /** Je Eintrag, ob genau dieser Rekord schon im Stamm steht (Vorschau beim Einlesen, 14 M15). */
    @Transactional(readOnly = true)
    public List<Boolean> vorhanden(List<Eintrag> eintraege) {
        List<Rekord> stamm = alle().stream().map(Gespeichert::rekord).toList();
        return eintraege.stream().map(this::pruefe).map(r -> stamm.stream().anyMatch(v -> gleich(v, r))).toList();
    }

    /** Derselbe Rekord: gleicher Schlüssel, Ringe, Inhaber und Tag. */
    private static boolean gleich(Rekord a, Rekord b) {
        return a.schluessel().equals(b.schluessel()) && a.ringe() == b.ringe()
                && Rekordliste.normal(a.inhaber()).equals(Rekordliste.normal(b.inhaber()))
                && Objects.equals(a.ab(), b.ab());
    }

    // ------------------------------------------------------------------ Prüfen und Speichern

    /** Prüft eine Eingabe gegen das Regelwerk. Meldungen als Frage an das Büro. */
    Rekord pruefe(Eintrag e) {
        if (e == null) throw new IllegalArgumentException("Eine Zeile ist leer. Bitte die Vorschau neu laden.");
        if (e.regelwerk() == null || e.regelwerk().isBlank()) throw new IllegalArgumentException("Nach welchem Regelwerk gilt der Rekord?");
        Regelwerk rw = wert(Regelwerk.class, e.regelwerk(), "Das Regelwerk");
        Regelwerksdefinition d = rw.definition();
        if (e.runde() == null || e.runde().isBlank()) throw new IllegalArgumentException("Zu welcher Runde gehört der Rekord?");
        d.runde(e.runde());
        if (e.distanzen() != null && e.distanzen() < 1) throw new IllegalArgumentException("Wie viele Durchgänge hat die Runde?");
        if (e.bogenklasse() == null || e.bogenklasse().isBlank()) throw new IllegalArgumentException("Mit welchem Bogen wurde der Rekord geschossen?");
        if (d.rekordBogenklassen().stream().noneMatch(b -> b.schluessel().equals(e.bogenklasse()))) d.bogenklasse(e.bogenklasse());
        else if (!e.mannschaft() && d.bogenklassen().stream().noneMatch(b -> b.schluessel().equals(e.bogenklasse()))) {
            throw new IllegalArgumentException("„Alle Bogenarten“ gibt es nur für Mannschaften. Mit welchem Bogen wurde der Rekord geschossen?");
        }
        if (e.altersgruppe() == null || e.altersgruppe().isBlank()) throw new IllegalArgumentException("In welcher Altersklasse gilt der Rekord?");
        Altersgruppe a = d.altersgruppe(e.altersgruppe());
        if (e.geschlecht() == null || e.geschlecht().isBlank()) throw new IllegalArgumentException("Männlich, weiblich oder gemischt?");
        Geschlecht g = wert(Geschlecht.class, e.geschlecht(), "Das Geschlecht");
        if (g == Geschlecht.GEMISCHT && !a.gemischt() && !e.mannschaft()) {
            throw new IllegalArgumentException("Die Altersklasse " + a.nameM() + " wird nach Geschlecht getrennt geschossen. Männlich oder weiblich?");
        }
        if (e.ebene() == null || e.ebene().isBlank()) throw new IllegalArgumentException("Welche Ebene hat der Rekord?");
        Rekordebene ebene = wert(Rekordebene.class, e.ebene(), "Die Ebene");
        String gebiet = leer(e.gebiet());
        if (ebene.mitGebiet() && gebiet == null) {
            throw new IllegalArgumentException("Für welches Gebiet gilt der " + ebene.bezeichnung() + "? Zum Beispiel „Kreis Musterstadt“.");
        }
        if (!ebene.mitGebiet() && ebene != Rekordebene.VEREIN) gebiet = null;
        if (e.ringe() == null || e.ringe() < 0) throw new IllegalArgumentException("Wie viele Ringe hat der Rekord?");
        if (leer(e.inhaber()) == null) throw new IllegalArgumentException("Wer hält den Rekord?");
        return new Rekord(null, rw, e.runde(), e.distanzen(), new Klassenkennung(e.bogenklasse(), e.altersgruppe(), g),
                e.mannschaft(), ebene, gebiet, e.ringe(), e.inhaber().trim(), leer(e.inhaberVerein()), leer(e.ort()),
                e.datum(), e.gueltigAb());
    }

    private static <E extends Enum<E>> E wert(Class<E> art, String schluessel, String was) {
        try {
            return Enum.valueOf(art, schluessel.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(was + " „" + schluessel + "“ ist unbekannt.");
        }
    }

    private static String leer(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private long einfuegen(Rekord r) {
        return einfuegen(r, null);
    }

    private long einfuegen(Rekord r, Long turnierId) {
        var schluessel = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO rekord (regelwerk, runde, distanzen, bogenklasse, altersgruppe, geschlecht, mannschaft, ebene,
                      gebiet, ringe, inhaber, inhaber_verein, ort, datum, gueltig_ab, erfasst_am, turnier_id)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, r.regelwerk().name());
            ps.setString(2, r.runde());
            if (r.distanzen() == null) ps.setNull(3, Types.INTEGER);
            else ps.setInt(3, r.distanzen());
            ps.setString(4, r.klasse().bogenklasse());
            ps.setString(5, r.klasse().altersgruppe());
            ps.setString(6, r.klasse().geschlecht().name());
            ps.setBoolean(7, r.mannschaft());
            ps.setString(8, r.ebene().name());
            ps.setString(9, r.gebiet());
            ps.setInt(10, r.ringe());
            ps.setString(11, r.inhaber());
            ps.setString(12, r.inhaberVerein());
            ps.setString(13, r.ort());
            ps.setObject(14, r.datum());
            ps.setObject(15, r.gueltigAb());
            ps.setObject(16, LocalDateTime.now());
            if (turnierId == null) ps.setNull(17, Types.BIGINT);
            else ps.setLong(17, turnierId);
            return ps;
        }, schluessel);
        return Objects.requireNonNull(schluessel.getKey()).longValue();
    }

    /** Ablösungen aller Rekorde neu rechnen und speichern. */
    private void neuOrdnen() {
        Map<Long, Long> ab = Rekordbestand.abloesungen(alle().stream().map(Gespeichert::rekord).toList());
        jdbc.update("UPDATE rekord SET abgeloest_durch = NULL WHERE abgeloest_durch IS NOT NULL");
        ab.forEach((id, nachfolger) -> jdbc.update("UPDATE rekord SET abgeloest_durch = ? WHERE id = ?", nachfolger, id));
    }

    // ------------------------------------------------------------------ Hilfen

    private record Gespeichert(Rekord rekord, Long abgeloestDurch) {
    }

    /** Alle Rekorde des Stamms für die Rekordprüfung (07 F2). */
    @Transactional(readOnly = true)
    public List<Rekord> stamm() {
        return alle().stream().map(Gespeichert::rekord).toList();
    }

    /**
     * Der Stamm ohne die Rekorde, die aus diesem Turnier übernommen wurden (07 F3). So prüft das Turnier weiter gegen
     * die Rekorde, die an seinem Tag galten, und die Markierungen bleiben nach der Übernahme gleich.
     */
    @Transactional(readOnly = true)
    public List<Rekord> stammOhne(long turnierId) {
        return jdbc.query("SELECT * FROM rekord WHERE regelwerk IS NOT NULL AND (turnier_id IS NULL OR turnier_id <> ?) ORDER BY id",
                (rs, i) -> gelesen(rs).rekord(), turnierId);
    }

    /** Die schon aus diesem Turnier übernommenen Rekorde. */
    @Transactional(readOnly = true)
    public List<Rekord> ausTurnier(long turnierId) {
        return jdbc.query("SELECT * FROM rekord WHERE regelwerk IS NOT NULL AND turnier_id = ? ORDER BY id",
                (rs, i) -> gelesen(rs).rekord(), turnierId);
    }

    /** Übernimmt einen neuen Rekord aus einem Turnier und rechnet die Ablösungen neu. Gibt die id zurück. */
    @Transactional
    public long uebernehmenAusTurnier(Rekord r, long turnierId) {
        long id = einfuegen(r, turnierId);
        neuOrdnen();
        return id;
    }

    /** Ein Rekord mit Namen für Klasse, Runde und Ebene, ohne Ablösung. */
    public static Zeile anzeige(Rekord r) {
        return zeile(r, null, Map.of());
    }

    /** Derselbe Rekord wie beim Einlesen: gleicher Schlüssel, Ringe, Inhaber und Tag. */
    public static boolean derselbe(Rekord a, Rekord b) {
        return gleich(a, b);
    }

    /** Alle Rekorde mit Regelwerk. Alte Zeilen ohne Regelwerk (späterer Import aus der .mdb) fehlen. */
    private List<Gespeichert> alle() {
        return jdbc.query("SELECT * FROM rekord WHERE regelwerk IS NOT NULL ORDER BY id", (rs, i) -> gelesen(rs));
    }

    private Zeile einzeln(long id) {
        List<Gespeichert> alle = alle();
        Map<Long, Gespeichert> nachId = new HashMap<>();
        alle.forEach(g -> nachId.put(g.rekord().id(), g));
        Gespeichert g = nachId.get(id);
        return zeile(g.rekord(), g.abgeloestDurch(), nachId);
    }

    private static Gespeichert gelesen(ResultSet rs) throws SQLException {
        Integer distanzen = (Integer) rs.getObject("distanzen");
        Long abgeloest = rs.getObject("abgeloest_durch") == null ? null : rs.getLong("abgeloest_durch");
        Rekord r = new Rekord(rs.getLong("id"), Regelwerk.valueOf(rs.getString("regelwerk")), rs.getString("runde"),
                distanzen, new Klassenkennung(rs.getString("bogenklasse"), rs.getString("altersgruppe"),
                Geschlecht.valueOf(rs.getString("geschlecht"))), rs.getBoolean("mannschaft"),
                Rekordebene.valueOf(rs.getString("ebene")), rs.getString("gebiet"), rs.getInt("ringe"),
                rs.getString("inhaber"), rs.getString("inhaber_verein"), rs.getString("ort"),
                rs.getObject("datum", LocalDate.class), rs.getObject("gueltig_ab", LocalDate.class));
        return new Gespeichert(r, abgeloest);
    }

    private static Eintrag eintrag(Rekord r) {
        return new Eintrag(r.regelwerk().name(), r.runde(), r.distanzen(), r.klasse().bogenklasse(),
                r.klasse().altersgruppe(), r.klasse().geschlecht().name(), r.mannschaft(), r.ebene().name(), r.gebiet(),
                r.ringe(), r.inhaber(), r.inhaberVerein(), r.ort(), r.datum(), r.gueltigAb());
    }

    private static Zeile zeile(Rekord r, Long abgeloestDurch, Map<Long, Gespeichert> nachId) {
        Regelwerksdefinition d = r.regelwerk().definition();
        String text = null;
        if (abgeloestDurch != null && nachId.containsKey(abgeloestDurch)) {
            Rekord n = nachId.get(abgeloestDurch).rekord();
            text = "abgelöst" + (n.ab().equals(LocalDate.MIN) ? "" : " am " + n.ab().format(TAG)) + " von " + n.inhaber()
                    + " (" + n.ringe() + ")";
        }
        return new Zeile(r.id() == null ? 0 : r.id(), r.regelwerk().name(), r.regelwerk().bezeichnung(), r.runde(),
                rundeName(d, r.runde()), r.distanzen(), r.klasse().bogenklasse(), r.klasse().altersgruppe(),
                r.klasse().geschlecht().name(), klasseName(d, r), r.mannschaft(), r.ebene().name(),
                r.ebene().bezeichnung(), r.ebene().kuerzel(), r.gebiet(), r.ringe(), r.inhaber(), r.inhaberVerein(),
                r.ort(), r.datum(), r.gueltigAb(), abgeloestDurch, text);
    }

    private static String rundeName(Regelwerksdefinition d, String runde) {
        return d.runden().stream().filter(x -> x.schluessel().equals(runde)).map(Runde::name).findFirst().orElse(runde);
    }

    /** Name der Klasse im Regelwerk, z. B. „Recurve Damen“. Fällt auf Bogen und Altersklasse zurück. */
    static String klasseName(Regelwerksdefinition d, Rekord r) {
        Optional<Runde> runde = d.runden().stream().filter(x -> x.schluessel().equals(r.runde())).findFirst();
        if (runde.isPresent()) {
            try {
                String n = d.klasse(runde.get(), r.klasse()).name();
                if (n != null && !n.isBlank()) return n;
            } catch (RuntimeException e) {
                // Klasse ist in dieser Runde nicht ausgeschrieben, dann aus den Teilen
            }
        }
        String bogen = d.rekordBogenklassen().stream().filter(b -> b.schluessel().equals(r.klasse().bogenklasse()))
                .map(b -> b.name()).findFirst().orElse(r.klasse().bogenklasse());
        String alter = d.altersgruppen().stream().filter(a -> a.schluessel().equals(r.klasse().altersgruppe()))
                .map(a -> a.name(r.klasse().geschlecht())).findFirst().orElse(r.klasse().altersgruppe());
        return bogen + " " + alter;
    }
}
