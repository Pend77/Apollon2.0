package de.apollon.server.stamm;

import de.apollon.domain.klassen.Dubletten;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.rekord.Rekordliste;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.stamm.StammProtokoll.Art;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Turnier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Schützen pflegen: ändern, ausblenden, zusammenführen, Auskunft und Löschen (14 M4, 04 Nr. 67). */
@Service
@Transactional
public class SchuetzeService {

    public record Zeile(long id, String vorname, String nachname, Geschlecht geschlecht, LocalDate geburtsdatum, String passnummer,
                        Long vereinId, String verein, String nation, LocalDate zuletztAm, boolean ausgeblendet, int teilnahmen) {
    }

    public record Paar(Zeile a, Zeile b, String grund) {
    }

    /** @param gesamt Zahl der Treffer, angezeigt werden höchstens {@value #HOECHSTENS} */
    public record Liste(List<Zeile> schuetzen, int gesamt) {
    }

    public record Angaben(String vorname, String nachname, Geschlecht geschlecht, LocalDate geburtsdatum, String passnummer,
                          Long vereinId, String nation) {
    }

    /** @param hindernis warum es nicht geht, null = geht */
    public record Vorschau(Zeile bleibt, Zeile weg, List<String> teilnahmen, int hoehermeldungen, String hindernis, List<String> hinweise) {
    }

    /**
     * @param hindernis  warum gerade nicht gelöscht werden kann, null = geht
     * @param teilnahmen Turniere, in denen danach „Gelöschter Schütze“ steht
     * @param rekorde    Rekorde mit diesem Namen, das Büro entscheidet, ob sie zu dieser Person gehören
     * @param zettelfotos Fotos von Schießzetteln, auf denen er steht. Sie werden ganz gelöscht (13 B9)
     */
    public record LoeschVorschau(Zeile schuetze, String hindernis, List<String> teilnahmen, List<String> rekorde, int zettelfotos) {
    }

    public static final int HOECHSTENS = 200;
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String SPALTEN = "SELECT s.id, s.vorname, s.nachname, s.geschlecht, s.geburtsdatum, s.passnummer, s.verein_id, "
            + "v.name AS verein, s.nation, s.zuletzt_am, s.ausgeblendet, (SELECT COUNT(*) FROM teilnehmer t WHERE t.schuetze_id = s.id) AS n "
            + "FROM schuetze s LEFT JOIN verein v ON v.id = s.verein_id WHERE s.geloescht = FALSE ";

    private final SchuetzeRepository schuetzen;
    private final VereinRepository vereine;
    private final TeilnehmerRepository teilnehmer;
    private final HoehermeldungRepository hoehermeldungen;
    private final AenderungService aenderungen;
    private final StammProtokoll protokoll;
    private final StammWirkung wirkung;
    private final Stammsicherung sicherung;
    private final JdbcTemplate jdbc;

    public SchuetzeService(SchuetzeRepository schuetzen, VereinRepository vereine, TeilnehmerRepository teilnehmer,
                           HoehermeldungRepository hoehermeldungen, AenderungService aenderungen, StammProtokoll protokoll,
                           StammWirkung wirkung, Stammsicherung sicherung, JdbcTemplate jdbc) {
        this.schuetzen = schuetzen;
        this.vereine = vereine;
        this.teilnehmer = teilnehmer;
        this.hoehermeldungen = hoehermeldungen;
        this.aenderungen = aenderungen;
        this.protokoll = protokoll;
        this.wirkung = wirkung;
        this.sicherung = sicherung;
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ Suchen

    /**
     * @param suche      alle Wörter müssen in Name, Verein oder Passnummer vorkommen
     * @param seitJahren nur wer so viele Jahre nicht gestartet ist, null = alle
     */
    @Transactional(readOnly = true)
    public Liste liste(String suche, Long vereinId, Integer seitJahren, boolean mitAusgeblendeten) {
        StringBuilder sql = new StringBuilder(SPALTEN);
        List<Object> p = new ArrayList<>();
        if (!mitAusgeblendeten) sql.append("AND s.ausgeblendet = FALSE ");
        for (String w : suche == null ? new String[0] : suche.trim().split("\\s+")) {
            if (w.isEmpty()) continue;
            sql.append("AND LOCATE(LOWER(?), LOWER(s.vorname || ' ' || s.nachname || ' ' || COALESCE(v.name, '') || ' ' || COALESCE(s.passnummer, ''))) > 0 ");
            p.add(w);
        }
        if (vereinId != null) {
            sql.append("AND s.verein_id = ? ");
            p.add(vereinId);
        }
        if (seitJahren != null) {
            sql.append("AND (s.zuletzt_am IS NULL OR s.zuletzt_am < ?) ");
            p.add(LocalDate.now().minusYears(seitJahren));
        }
        List<Zeile> alle = zeilen(sql + "ORDER BY LOWER(s.nachname), LOWER(s.vorname)", p.toArray());
        return new Liste(alle.stream().limit(HOECHSTENS).toList(), alle.size());
    }

    /** Paare, die dieselbe Person sein können ({@link Dubletten}). */
    @Transactional(readOnly = true)
    public List<Paar> vorschlaege() {
        List<Zeile> alle = zeilen(SPALTEN + "ORDER BY LOWER(s.nachname), LOWER(s.vorname)");
        Map<String, List<Zeile>> gruppen = new LinkedHashMap<>();
        for (Zeile z : alle) {
            gruppen.computeIfAbsent("n" + Rekordliste.normal(z.nachname() + "|" + z.vorname()), k -> new ArrayList<>()).add(z);
            if (z.passnummer() != null) gruppen.computeIfAbsent("p" + Rekordliste.normal(z.passnummer()), k -> new ArrayList<>()).add(z);
        }
        List<Paar> paare = new ArrayList<>();
        Set<String> schon = new LinkedHashSet<>();
        for (List<Zeile> g : gruppen.values()) {
            for (int i = 0; i < g.size(); i++) {
                for (int j = i + 1; j < g.size(); j++) {
                    Zeile a = g.get(i);
                    Zeile b = g.get(j);
                    boolean gleich = Dubletten.gleich(person(a), person(b));
                    if (!gleich && !Dubletten.vielleicht(person(a), person(b))) continue;
                    if (!schon.add(Math.min(a.id(), b.id()) + "-" + Math.max(a.id(), b.id()))) continue;
                    // Bleiben soll, wer öfter gestartet ist
                    paare.add(new Paar(a.teilnahmen() >= b.teilnahmen() ? a : b, a.teilnahmen() >= b.teilnahmen() ? b : a,
                            gleich ? "Gleicher Name und Geburtsdatum oder gleiche Passnummer" : "Gleicher Name, ein Geburtsdatum fehlt"));
                }
            }
        }
        return paare;
    }

    private static Dubletten.Person person(Zeile z) {
        return new Dubletten.Person(z.vorname(), z.nachname(), z.geburtsdatum(), z.passnummer());
    }

    private List<Zeile> zeilen(String sql, Object... p) {
        return jdbc.query(sql, (rs, i) -> new Zeile(rs.getLong("id"), rs.getString("vorname"), rs.getString("nachname"),
                Geschlecht.valueOf(rs.getString("geschlecht")), rs.getObject("geburtsdatum", LocalDate.class), rs.getString("passnummer"),
                rs.getObject("verein_id", Long.class), rs.getString("verein"), rs.getString("nation"),
                rs.getObject("zuletzt_am", LocalDate.class), rs.getBoolean("ausgeblendet"), rs.getInt("n")), p);
    }

    private Zeile zeile(long id) {
        return zeilen(SPALTEN + "AND s.id = ?", id).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Diesen Schützen gibt es nicht mehr."));
    }

    // ------------------------------------------------------------------ Ändern

    /** Ändert den Stamm. In offenen Turnieren gilt der neue Name sofort, abgeschlossene bleiben, wie sie waren. */
    public Zeile aendern(long id, Angaben a) {
        Zeile alt = zeile(id);
        if (a.geburtsdatum() != null && a.geburtsdatum().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Das Geburtsdatum liegt in der Zukunft.");
        }
        wirkung.mitProtokoll(wirkung.turniereMitSchuetze(id), () -> {
            Schuetze s = laden(id);
            s.aendern(a.vorname(), a.nachname(), a.geschlecht());
            s.setGeburtsdatum(a.geburtsdatum());
            s.setPassnummer(a.passnummer());
            s.setNation(a.nation());
            s.setVerein(a.vereinId() == null ? null : vereine.findById(a.vereinId())
                    .orElseThrow(() -> new IllegalArgumentException("Diesen Verein gibt es nicht mehr.")));
        });
        Zeile neu = zeile(id);
        String wer = name(neu);
        protokoll.schreibe(Art.SCHUETZE, id, wer, "Name", name(alt), wer);
        protokoll.schreibe(Art.SCHUETZE, id, wer, "Geschlecht", alt.geschlecht() == Geschlecht.WEIBLICH ? "weiblich" : "männlich",
                neu.geschlecht() == Geschlecht.WEIBLICH ? "weiblich" : "männlich");
        protokoll.schreibe(Art.SCHUETZE, id, wer, "Geburtsdatum", tag(alt.geburtsdatum()), tag(neu.geburtsdatum()));
        protokoll.schreibe(Art.SCHUETZE, id, wer, "Passnummer", alt.passnummer(), neu.passnummer());
        protokoll.schreibe(Art.SCHUETZE, id, wer, "Verein", alt.verein(), neu.verein());
        protokoll.schreibe(Art.SCHUETZE, id, wer, "Nation", alt.nation(), neu.nation());
        return neu;
    }

    public void ausblenden(long id, boolean aus) {
        Schuetze s = laden(id);
        protokoll.schreibe(Art.SCHUETZE, id, s.getVorname() + " " + s.getNachname(), "Ausgeblendet", s.isAusgeblendet() ? "ja" : "nein", aus ? "ja" : "nein");
        s.setAusgeblendet(aus);
    }

    // ------------------------------------------------------------------ Zusammenführen

    @Transactional(readOnly = true)
    public Vorschau vorschau(long bleibt, long weg) {
        if (bleibt == weg) throw new IllegalArgumentException("Bitte zwei verschiedene Schützen wählen.");
        Zeile b = zeile(bleibt);
        Zeile w = zeile(weg);
        // Dieselbe Person darf in einer Klasse nur einmal stehen (Dublette in W2)
        List<String> doppelt = jdbc.queryForList("SELECT DISTINCT tu.name || ' (' || k.name || ')' FROM teilnehmer x "
                + "JOIN teilnehmer y ON y.turnier_id = x.turnier_id AND y.klasse_id = x.klasse_id AND y.schuetze_id = ? "
                + "JOIN turnier tu ON tu.id = x.turnier_id JOIN klasse k ON k.id = x.klasse_id WHERE x.schuetze_id = ?", String.class, weg, bleibt);
        String hindernis = doppelt.isEmpty() ? null : "Beide starten im selben Turnier in derselben Klasse: " + String.join(", ", doppelt)
                + ". Sind es wirklich dieselben Personen, bitte dort zuerst einen Start löschen.";
        // Dieselbe Person kann in einem Ligamatch nicht zweimal schießen (14 M21)
        if (hindernis == null && !jdbc.queryForList("SELECT a.begegnung_id FROM liga_aufstellung a JOIN liga_meldung m ON m.id = a.meldung_id AND m.schuetze_id = ? "
                + "JOIN liga_aufstellung b ON b.begegnung_id = a.begegnung_id JOIN liga_meldung n ON n.id = b.meldung_id AND n.schuetze_id = ?", Long.class, bleibt, weg).isEmpty()) {
            hindernis = "Beide haben in der Liga im selben Match geschossen. Dann sind es zwei verschiedene Personen.";
        }
        Map<Integer, String> jahre = new HashMap<>();
        for (Hoehermeldung h : hoehermeldungen.findAll()) {
            if (h.getSchuetze().getId() == bleibt) jahre.put(h.getSportjahr(), h.getAltersklasse().name());
        }
        int hoeher = 0;
        for (Hoehermeldung h : hoehermeldungen.findAll()) {
            if (h.getSchuetze().getId() != weg) continue;
            hoeher++;
            String andere = jahre.get(h.getSportjahr());
            if (hindernis == null && andere != null && !andere.equals(h.getAltersklasse().name())) {
                hindernis = "Beide sind für das Sportjahr " + h.getSportjahr() + " verschieden höher gemeldet. Bitte zuerst eine Höhermeldung in Station 2 aufheben.";
            }
        }
        List<String> hinweise = new ArrayList<>();
        if (b.geburtsdatum() != null && w.geburtsdatum() != null && !b.geburtsdatum().equals(w.geburtsdatum())) {
            hinweise.add("Die Geburtsdaten sind verschieden: " + tag(b.geburtsdatum()) + " und " + tag(w.geburtsdatum()) + ". Es bleibt das erste.");
        }
        if (b.geschlecht() != w.geschlecht()) hinweise.add("Das Geschlecht ist verschieden eingetragen. Es bleibt das erste.");
        if (b.passnummer() != null && w.passnummer() != null && !b.passnummer().equals(w.passnummer())) {
            hinweise.add("Die Passnummern sind verschieden: " + b.passnummer() + " und " + w.passnummer() + ". Es bleibt die erste.");
        }
        if (!Objects.equals(b.vereinId(), w.vereinId()) && b.verein() != null && w.verein() != null) {
            hinweise.add("Die Vereine sind verschieden: " + b.verein() + " und " + w.verein() + ". Es bleibt der erste.");
        }
        return new Vorschau(b, w, teilnahmen(weg), hoeher, hindernis, hinweise);
    }

    /** @return Name der Sicherung von vorher, null ohne Datenbankdatei */
    public String zusammenfuehren(long bleibt, long weg) {
        Vorschau p = vorschau(bleibt, weg);
        if (p.hindernis() != null) throw new IllegalArgumentException(p.hindernis());
        String datei = sicherung.vorher();
        List<Long> betroffen = new ArrayList<>(wirkung.turniereMitSchuetze(bleibt));
        wirkung.turniereMitSchuetze(weg).stream().filter(x -> !betroffen.contains(x)).forEach(betroffen::add);
        wirkung.mitProtokoll(betroffen, () -> {
            laden(bleibt).ergaenzen(laden(weg));
            wirkung.schreiben();
            jdbc.update("UPDATE teilnehmer SET schuetze_id = ? WHERE schuetze_id = ?", bleibt, weg);
            // Liga: Stehen beide auf derselben Meldeliste, bleibt eine Meldung mit den Einsätzen beider (14 M21)
            jdbc.update("UPDATE liga_aufstellung a SET meldung_id = (SELECT n.id FROM liga_meldung m JOIN liga_meldung n ON n.mannschaft_id = m.mannschaft_id "
                    + "AND n.schuetze_id = ? WHERE m.id = a.meldung_id) WHERE meldung_id IN (SELECT m.id FROM liga_meldung m JOIN liga_meldung n "
                    + "ON n.mannschaft_id = m.mannschaft_id AND n.schuetze_id = ? WHERE m.schuetze_id = ?)", bleibt, bleibt, weg);
            jdbc.update("DELETE FROM liga_meldung WHERE schuetze_id = ? AND mannschaft_id IN (SELECT mannschaft_id FROM liga_meldung WHERE schuetze_id = ?)", weg, bleibt);
            jdbc.update("UPDATE liga_meldung SET schuetze_id = ? WHERE schuetze_id = ?", bleibt, weg);
            jdbc.update("UPDATE zettelfoto_person SET schuetze_id = ? WHERE schuetze_id = ?", bleibt, weg);
            jdbc.update("DELETE FROM hoehermeldung WHERE schuetze_id = ? AND sportjahr IN (SELECT sportjahr FROM hoehermeldung WHERE schuetze_id = ?)", weg, bleibt);
            jdbc.update("UPDATE hoehermeldung SET schuetze_id = ? WHERE schuetze_id = ?", bleibt, weg);
            jdbc.update("UPDATE stamm_aenderung SET objekt_id = ? WHERE art = 'SCHUETZE' AND objekt_id = ?", bleibt, weg);
            jdbc.update("DELETE FROM schuetze WHERE id = ?", weg);
        });
        protokoll.schreibe(Art.SCHUETZE, bleibt, name(p.bleibt()), "Zusammengeführt mit", null,
                name(p.weg()) + (p.weg().verein() == null ? "" : ", " + p.weg().verein()));
        return datei;
    }

    // ------------------------------------------------------------------ Auskunft und Löschen

    private List<String> teilnahmen(long id) {
        return jdbc.query("SELECT tu.name, tu.datum, k.name AS klasse FROM teilnehmer x JOIN turnier tu ON tu.id = x.turnier_id "
                + "JOIN klasse k ON k.id = x.klasse_id WHERE x.schuetze_id = ? ORDER BY tu.datum, tu.id", (rs, i) ->
                rs.getString(1) + ", " + tag(rs.getObject(2, LocalDate.class)) + ", " + rs.getString(3), id);
    }

    private record Rekordzeile(long id, String inhaber, String text) {
    }

    /** Rekorde stehen nur mit dem Namen im Stamm, ohne Verweis auf den Schützen. */
    private List<Rekordzeile> rekorde(Set<String> namen) {
        Set<String> gesucht = namen.stream().map(Rekordliste::normal).collect(Collectors.toSet());
        return jdbc.query("SELECT id, inhaber, inhaber_verein, ringe, datum, bezeichnung_klasse FROM (SELECT r.*, "
                        + "COALESCE(r.bogenklasse, '') || ' ' || COALESCE(r.altersgruppe, '') AS bezeichnung_klasse FROM rekord r)",
                (rs, i) -> new Rekordzeile(rs.getLong("id"), rs.getString("inhaber"), rs.getInt("ringe") + " Ringe"
                        + (rs.getObject("datum", LocalDate.class) == null ? "" : ", " + tag(rs.getObject("datum", LocalDate.class)))
                        + (rs.getString("inhaber_verein") == null ? "" : ", " + rs.getString("inhaber_verein"))))
                .stream().filter(r -> r.inhaber() != null && gesucht.contains(Rekordliste.normal(r.inhaber()))).toList();
    }

    @Transactional(readOnly = true)
    public LoeschVorschau loeschVorschau(long id) {
        Zeile z = zeile(id);
        // Ein laufendes oder geplantes Turnier braucht den Namen noch. Alte, nie abgeschlossene Turniere halten nicht auf
        List<String> offen = jdbc.queryForList("SELECT DISTINCT tu.name FROM teilnehmer x JOIN turnier tu ON tu.id = x.turnier_id "
                + "WHERE x.schuetze_id = ? AND tu.abgeschlossen = FALSE AND GREATEST(tu.datum, COALESCE((SELECT MAX(d.datum) FROM durchgang d "
                + "WHERE d.turnier_id = tu.id), tu.datum)) >= ?", String.class, id, LocalDate.now());
        offen = new ArrayList<>(offen);
        offen.addAll(jdbc.queryForList("SELECT DISTINCT l.name FROM liga_meldung m JOIN liga_mannschaft t ON t.id = m.mannschaft_id "
                + "JOIN liga l ON l.id = t.liga_id WHERE m.schuetze_id = ? AND l.abschluss IS NULL", String.class, id));
        String hindernis = offen.isEmpty() ? null : "Der Schütze ist noch gemeldet bei: " + String.join(", ", offen)
                + ". Bitte dort zuerst löschen oder das Turnier abschließen.";
        return new LoeschVorschau(z, hindernis, teilnahmen(id), rekorde(namen(id)).stream().map(Rekordzeile::text).toList(), zettelfotos(id));
    }

    private int zettelfotos(long id) {
        return jdbc.queryForObject("SELECT COUNT(DISTINCT foto_id) FROM zettelfoto_person WHERE schuetze_id = ?", Integer.class, id);
    }

    /** Alle Schreibweisen: heute, früher und in alten Turnieren, je „Vorname Nachname“ und „Nachname, Vorname“. */
    private Set<String> namen(long id) {
        Set<String> n = new LinkedHashSet<>();
        Zeile z = zeile(id);
        beide(n, z.vorname(), z.nachname());
        jdbc.query("SELECT DISTINCT fest_vorname, fest_nachname FROM teilnehmer WHERE schuetze_id = ? AND fest_nachname IS NOT NULL",
                rs -> { beide(n, rs.getString(1), rs.getString(2)); }, id);
        for (String sql : List.of("SELECT alt FROM stamm_aenderung WHERE art = 'SCHUETZE' AND feld = 'Name' AND objekt_id = ?",
                "SELECT a.alt FROM aenderung a JOIN teilnehmer x ON x.id = a.objekt_id AND x.turnier_id = a.turnier_id "
                        + "WHERE a.objekt = 'TEILNEHMER' AND a.feld = 'Name' AND x.schuetze_id = ?")) {
            for (String s : jdbc.queryForList(sql, String.class, id)) {
                if (s == null || s.isBlank()) continue;
                n.add(s);
                // „Anna Maria Müller“: jede Trennung kommt als „Nachname, Vorname“ in Frage
                for (int i = s.indexOf(' '); i > 0; i = s.indexOf(' ', i + 1)) n.add(s.substring(i + 1) + ", " + s.substring(0, i));
            }
        }
        return n;
    }

    private static void beide(Set<String> n, String vorname, String nachname) {
        n.add(vorname + " " + nachname);
        n.add(nachname + ", " + vorname);
    }

    /**
     * Löscht alle persönlichen Daten (04 Nr. 67). In alten Turnieren steht danach „Gelöschter Schütze“ mit Ringen, Platz
     * und Verein, damit Platzierungen und Mannschaften stimmen. Namen im Änderungsprotokoll werden ersetzt.
     *
     * @param mitRekorden Rekorde mit diesem Namen gehören zu dieser Person und verlieren ihn ebenfalls
     */
    public void loeschen(long id, boolean mitRekorden) {
        LoeschVorschau p = loeschVorschau(id);
        if (p.hindernis() != null) throw new IllegalArgumentException(p.hindernis());
        Set<String> namen = namen(id);
        // Längere zuerst, sonst bliebe von „Anna Maria Müller“ ein Rest
        List<String> sortiert = namen.stream().sorted((a, b) -> b.length() - a.length()).toList();
        Schuetze s = laden(id);
        String ersatz = Schuetze.geloeschtVorname(s.getGeschlecht()) + " " + Schuetze.geloeschtNachname(s.getGeschlecht());
        List<Rekordzeile> rekorde = mitRekorden ? rekorde(namen) : List.of();

        List<Teilnehmer> starts = teilnehmer.findBySchuetzeId(id);
        Set<Long> ids = starts.stream().map(Teilnehmer::getId).collect(Collectors.toSet());
        // Andere Personen mit demselben Namen behalten ihn
        List<Long> namensgleiche = zeilen(SPALTEN + "AND s.id <> ?", id).stream()
                .filter(z -> namen.contains(name(z))).map(Zeile::id).toList();
        boolean namensgleich = !namensgleiche.isEmpty();
        Map<Long, Turnier> turniere = new LinkedHashMap<>();
        for (Teilnehmer x : starts) {
            x.namenLoeschen();
            turniere.put(x.getTurnier().getId(), x.getTurnier());
        }
        // Auch Turniere, aus denen er vor dem Abschluss wieder gelöscht wurde, nennen ihn im Protokoll. Startet im selben
        // Turnier eine zweite Person mit dem Namen, werden dort nur seine eigenen Einträge geändert.
        wirkung.schreiben();
        if (namensgleich) {
            Set<Long> dort = namensgleiche.stream().flatMap(n -> teilnehmer.findBySchuetzeId(n).stream())
                    .map(x -> x.getTurnier().getId()).collect(Collectors.toSet());
            turniere.values().forEach(t -> aenderungen.namenLoeschen(t, sortiert, dort.contains(t.getId()) ? ids : null, ersatz));
        } else {
            wirkung.alleTurniere().forEach(t -> aenderungen.namenLoeschen(t, sortiert, null, ersatz));
        }
        for (Rekordzeile r : rekorde) {
            jdbc.update("UPDATE rekord SET inhaber = ? WHERE id = ?", ersatz, r.id());
            protokoll.nameInRekordenErsetzen(r.inhaber(), ersatz, r.id());
            sortiert.forEach(n -> protokoll.nameInRekordenErsetzen(n, ersatz, r.id()));
        }
        // Gelöschte oder umgeschriebene Rekorde nennen den Namen noch im Protokoll. Er bleibt nur, wenn das Büro sagt, dass
        // die Rekorde mit diesem Namen jemand anderem gehören, oder wenn noch jemand so heißt.
        if (!namensgleich && (mitRekorden || rekorde(namen).isEmpty())) {
            sortiert.forEach(n -> protokoll.nameInRekordenErsetzen(n, ersatz, null));
        }

        jdbc.update("DELETE FROM hoehermeldung WHERE schuetze_id = ?", id);
        // Auf dem Foto eines Zettels steht sein Name
        jdbc.update("DELETE FROM zettelfoto WHERE id IN (SELECT foto_id FROM zettelfoto_person WHERE schuetze_id = ?)", id);
        protokoll.leeren(id, ersatz);
        // Auch die Einträge „Zusammengeführt mit“ und Namen bei anderen, falls niemand sonst so heißt
        if (!namensgleich) {
            for (String n : sortiert) {
                jdbc.update("UPDATE stamm_aenderung SET alt = REPLACE(alt, ?, ?), neu = REPLACE(neu, ?, ?) WHERE art = 'SCHUETZE'", n, ersatz, n, ersatz);
            }
        }
        protokoll.schreibe(Art.SCHUETZE, id, ersatz, "Schütze", "vorhanden", "gelöscht");
        if (!namensgleich) sortiert.forEach(n -> protokoll.nameInLigenErsetzen(n, ersatz));
        // In abgeschlossenen Ligen steht danach „Gelöschter Schütze“, Aufstellungen bleiben vollständig (14 M21)
        boolean inLiga = !jdbc.queryForList("SELECT id FROM liga_meldung WHERE schuetze_id = ?", Long.class, id).isEmpty();
        if (starts.isEmpty() && !inLiga) schuetzen.delete(s);
        else s.loeschen();
    }

    /** Auskunft nach Art. 15 DSGVO: alles, was Apollon zu dieser Person gespeichert hat, als Textdatei. */
    @Transactional(readOnly = true)
    public String auskunft(long id) {
        Zeile z = zeile(id);
        StringBuilder sb = new StringBuilder("\uFEFF");
        zeile(sb, "Auskunft über gespeicherte Daten");
        zeile(sb, "Stand: " + tag(LocalDate.now()));
        zeile(sb, "");
        zeile(sb, "Name: " + name(z));
        zeile(sb, "Geschlecht: " + (z.geschlecht() == Geschlecht.WEIBLICH ? "weiblich" : "männlich"));
        zeile(sb, "Geburtsdatum: " + oder(tag(z.geburtsdatum())));
        zeile(sb, "Verein: " + oder(z.verein()));
        zeile(sb, "Passnummer: " + oder(z.passnummer()));
        zeile(sb, "Nation: " + oder(z.nation()));
        zeile(sb, "Zuletzt gestartet: " + oder(tag(z.zuletztAm())));
        abschnitt(sb, "Teilnahmen und Ergebnisse");
        jdbc.query("SELECT x.id, tu.name, tu.datum, k.name AS klasse, COALESCE(x.fest_verein, '') AS verein FROM teilnehmer x "
                + "JOIN turnier tu ON tu.id = x.turnier_id JOIN klasse k ON k.id = x.klasse_id WHERE x.schuetze_id = ? ORDER BY tu.datum, tu.id", rs -> {
            zeile(sb, tag(rs.getObject(3, LocalDate.class)) + ", " + rs.getString(2) + ", " + rs.getString(4)
                    + (rs.getString(5).isEmpty() ? "" : ", für " + rs.getString(5)));
            jdbc.query("SELECT distanz, ringe, pfeile FROM ergebnis WHERE teilnehmer_id = ? ORDER BY distanz", r -> {
                zeile(sb, "   " + r.getInt(1) + ". Durchgang: " + r.getInt(2) + " Ringe" + (r.getString(3) == null ? "" : ", Pfeile " + r.getString(3)));
            }, rs.getLong(1));
        }, id);
        abschnitt(sb, "Ligen");
        jdbc.query("SELECT l.name, l.saison, t.name AS mannschaft, m.startnummer, m.gemeldet_am, (SELECT COUNT(*) FROM liga_aufstellung a WHERE a.meldung_id = m.id) AS n "
                + "FROM liga_meldung m JOIN liga_mannschaft t ON t.id = m.mannschaft_id JOIN liga l ON l.id = t.liga_id WHERE m.schuetze_id = ? ORDER BY l.saison, l.id", rs -> {
            zeile(sb, rs.getString(1) + ", Saison " + rs.getInt(2) + ", für " + rs.getString(3) + ", Startnummer " + rs.getInt(4)
                    + (rs.getObject(5, LocalDate.class) == null ? "" : ", gemeldet am " + tag(rs.getObject(5, LocalDate.class))) + ", " + rs.getInt(6) + " Matches");
        }, id);
        abschnitt(sb, "Höhermeldungen");
        jdbc.query("SELECT sportjahr, altersklasse FROM hoehermeldung WHERE schuetze_id = ? ORDER BY sportjahr", rs -> {
            zeile(sb, "Sportjahr " + rs.getInt(1) + ": " + rs.getString(2));
        }, id);
        abschnitt(sb, "Rekorde mit diesem Namen");
        rekorde(namen(id)).forEach(r -> zeile(sb, r.text()));
        abschnitt(sb, "Fotos von Schießzetteln");
        zeile(sb, zettelfotos(id) + (zettelfotos(id) == 1 ? " Foto" : " Fotos"));
        abschnitt(sb, "Änderungen an den Stammdaten");
        protokoll.lies(Art.SCHUETZE, id).forEach(e -> zeile(sb, tag(e.zeitpunkt().toLocalDate()) + ", " + e.feld() + ": "
                + oder(e.alt()) + " zu " + oder(e.neu())));
        abschnitt(sb, "Änderungen in Turnieren");
        jdbc.query("SELECT a.zeitpunkt, a.feld, a.alt, a.neu, a.grund FROM aenderung a JOIN teilnehmer x ON x.id = a.objekt_id AND x.turnier_id = a.turnier_id "
                + "WHERE x.schuetze_id = ? AND a.betrifft = COALESCE(x.fest_nachname, ?) || ', ' || COALESCE(x.fest_vorname, ?) ORDER BY a.id", rs -> {
            zeile(sb, tag(rs.getTimestamp(1).toLocalDateTime().toLocalDate()) + ", " + rs.getString(2) + ": " + oder(rs.getString(3)) + " zu "
                    + oder(rs.getString(4)) + (rs.getString(5) == null ? "" : ", Begründung: " + rs.getString(5)));
        }, id, z.nachname(), z.vorname());
        if (sb.toString().endsWith(":\r\n")) sb.append("keine\r\n");
        return sb.toString();
    }

    private static void abschnitt(StringBuilder sb, String titel) {
        if (sb.toString().endsWith(":\r\n")) sb.append("keine\r\n");
        sb.append("\r\n").append(titel).append(":\r\n");
    }

    private static void zeile(StringBuilder sb, String s) {
        sb.append(s).append("\r\n");
    }

    private static String oder(String s) {
        return s == null || s.isBlank() ? "nicht angegeben" : s;
    }

    private static String tag(LocalDate d) {
        return d == null ? null : TAG.format(d);
    }

    private static String name(Zeile z) {
        return z.vorname() + " " + z.nachname();
    }

    private Schuetze laden(long id) {
        return schuetzen.findById(id).filter(s -> !s.isGeloescht())
                .orElseThrow(() -> new IllegalArgumentException("Diesen Schützen gibt es nicht mehr."));
    }
}
