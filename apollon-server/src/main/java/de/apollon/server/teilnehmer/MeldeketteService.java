package de.apollon.server.teilnehmer;

import de.apollon.domain.meldung.Meldeabgleich;
import de.apollon.domain.meldung.Meldeabgleich.Art;
import de.apollon.domain.meldung.Meldeabgleich.Feld;
import de.apollon.domain.meldung.Meldeabgleich.Unterschied;
import de.apollon.domain.meldung.Meldeabgleich.Werte;
import de.apollon.domain.model.Ebene;
import de.apollon.server.datei.Tabellendatei;
import de.apollon.server.ergebnis.ErgebnisRepository;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.teilnehmer.TeilnehmerService.Angaben;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * W2 „Meldungen der unteren Meisterschaften“ (14 Aufgabe M9, 02_Wizards „Meldekette“). Liest die Meldedateien mehrerer
 * Kreise oder Bezirke, merkt sich je Herkunft die gemeldeten Werte und zeigt beim erneuten Einlesen nur den Unterschied.
 * Der Vergleich steht im Fachkern ({@link Meldeabgleich}). Von Hand Geändertes wird nie still überschrieben.
 */
@Service
@Transactional
public class MeldeketteService {

    /**
     * @param gemeldet       Teilnehmer in der Datei dieser Herkunft, die noch im Turnier stehen
     * @param nichtGestartet davon abgemeldet
     * @param woanders       davon zählt die Meldung einer anderen Meisterschaft
     */
    public record Herkunft(long id, String name, LocalDateTime stand, LocalDateTime eingelesenAm, int gemeldet,
                           int nichtGestartet, int woanders) {
    }

    /** @param aktiv nur bei Meisterschaften über der Vereinsebene */
    public record Uebersicht(boolean aktiv, List<Herkunft> herkuenfte) {
    }

    /**
     * @param id          Schlüssel für die Auswahl
     * @param vorher      heutiger Stand, leer bei neuen
     * @param nachher     was die Datei sagt
     * @param vorgewaehlt Vorschlag für den Haken
     * @param waehlbar    false, wenn die Zeile nur zur Kenntnis da ist
     */
    public record Zeile(String id, String art, String name, String klasse, String vorher, String nachher,
                        boolean vorgewaehlt, boolean waehlbar, String hinweis) {
    }

    /**
     * @param herkunft    Vorschlag aus der Datei oder die gewählte Herkunft
     * @param bekannt     true, wenn von dieser Herkunft schon eingelesen wurde
     * @param stand       Stand laut Datei, null ohne Angabe
     * @param aelter      Hinweis, wenn die Datei älter ist als die zuletzt gelesene, sonst null
     * @param gleich      Zahl der unveränderten Schützen
     * @param zweistellig Beispiel eines zweistelligen Geburtsjahrs, das bestätigt werden muss
     * @param kennung     geht beim Übernehmen zurück, damit nur übernommen wird, was das Büro gesehen hat
     */
    public record Vorschau(String herkunft, boolean bekannt, LocalDateTime stand, String aelter, int gleich,
                           List<Zeile> zeilen, String zweistellig, String kennung) {
    }

    private record Meldung(long herkunft, long teilnehmer, Werte werte, boolean gilt) {
    }

    /** Alles, was Vorschau und Übernahme gemeinsam brauchen. */
    private record Plan(Vorschau vorschau, Map<String, Unterschied> auswahl, Map<Integer, Angaben> angaben,
                        Map<Integer, Werte> werte, Map<Integer, Long> zuordnung) {
    }

    private final TeilnehmerService service;
    private final TeilnehmerRepository teilnehmer;
    private final MannschaftRepository mannschaften;
    private final ErgebnisRepository ergebnisse;
    private final AenderungService protokoll;
    private final JdbcTemplate jdbc;

    public MeldeketteService(TeilnehmerService service, TeilnehmerRepository teilnehmer, MannschaftRepository mannschaften,
                             ErgebnisRepository ergebnisse, AenderungService protokoll, JdbcTemplate jdbc) {
        this.service = service;
        this.teilnehmer = teilnehmer;
        this.mannschaften = mannschaften;
        this.ergebnisse = ergebnisse;
        this.protokoll = protokoll;
        this.jdbc = jdbc;
    }

    /** Nur wer Meldungen von unten bekommt: Meisterschaften über der Vereinsebene. */
    public static boolean aktiv(Turnier t) {
        return t.isMeisterschaft() && t.getEbene() != null && t.getEbene() != Ebene.VEREIN;
    }

    @Transactional(readOnly = true)
    public Uebersicht uebersicht(long turnierId) {
        Turnier t = service.turnier(turnierId);
        if (!aktiv(t)) return new Uebersicht(false, List.of());
        return new Uebersicht(true, jdbc.query("""
                SELECT h.id, h.name, h.stand, h.eingelesen_am, COUNT(m.id) AS gemeldet,
                       COALESCE(SUM(CASE WHEN t.abmeldung_einzel THEN 1 ELSE 0 END), 0) AS weg,
                       COALESCE(SUM(CASE WHEN m.gilt THEN 0 ELSE 1 END), 0) AS woanders
                  FROM meldung_herkunft h LEFT JOIN meldung m ON m.herkunft_id = h.id LEFT JOIN teilnehmer t ON t.id = m.teilnehmer_id
                 WHERE h.turnier_id = ? GROUP BY h.id, h.name, h.stand, h.eingelesen_am ORDER BY h.name""",
                (rs, i) -> new Herkunft(rs.getLong("id"), rs.getString("name"), zeit(rs.getTimestamp("stand")),
                        zeit(rs.getTimestamp("eingelesen_am")), rs.getInt("gemeldet"), rs.getInt("weg"),
                        rs.getInt("gemeldet") == 0 ? 0 : rs.getInt("woanders")), turnierId));
    }

    /** @param herkunft null = Name aus der Datei */
    @Transactional(readOnly = true)
    public Vorschau pruefen(long turnierId, byte[] daten, String dateiname, String herkunft, boolean zweistellig) {
        return plan(turnierId, daten, dateiname, herkunft, zweistellig).vorschau();
    }

    /**
     * @param wahl    Schlüssel der Zeilen, die übernommen werden
     * @param kennung aus der Vorschau
     */
    public Uebersicht uebernehmen(long turnierId, byte[] daten, String dateiname, String herkunft, boolean zweistellig,
                                  Collection<String> wahl, String kennung) {
        if (herkunft == null || herkunft.isBlank()) {
            throw new IllegalArgumentException("Von welcher Meisterschaft kommt diese Datei?");
        }
        Turnier t = service.turnier(turnierId);
        Plan p = plan(turnierId, daten, dateiname, herkunft, zweistellig);
        if (!p.vorschau().kennung().equals(kennung)) {
            throw new IllegalArgumentException("Inzwischen hat sich an den Teilnehmern etwas geändert. Bitte die Datei noch einmal wählen.");
        }
        var vorher = protokoll.bild(turnierId);
        long h = herkunftSpeichern(turnierId, herkunft.trim(), p.vorschau().stand());
        Set<String> gewaehlt = new HashSet<>(wahl);
        List<Teilnehmer> neue = new ArrayList<>();
        for (var e : p.auswahl().entrySet()) {
            Unterschied u = e.getValue();
            boolean ja = gewaehlt.contains(e.getKey()) && u.waehlbar();
            Werte w = u.zeile() == null ? null : p.werte().get(u.zeile());
            switch (u.art()) {
                case NEU -> {
                    if (!ja) continue;
                    Teilnehmer tn = service.anlegenOhneProtokoll(turnierId, p.angaben().get(u.zeile()), true);
                    if (p.angaben().get(u.zeile()).durchgang() == null) neue.add(tn);
                    teilnehmer.flush();
                    merken(h, tn.getId(), w, true);
                }
                case GEAENDERT, VON_HAND -> {
                    if (!ja) continue;
                    felderSetzen(t, service.laden(turnierId, u.teilnehmer()), w, u.felder());
                    felderMerken(h, u.teilnehmer(), w, u.felder());
                }
                case DOPPELT -> {
                    // Auch die nicht gewählte Meldung merken, sonst fragt dieselbe Datei jedes Mal wieder
                    merken(h, u.teilnehmer(), w, ja);
                    if (!ja) continue;
                    felderSetzen(t, service.laden(turnierId, u.teilnehmer()), w, u.felder());
                    jdbc.update("UPDATE meldung SET gilt = FALSE WHERE teilnehmer_id = ? AND herkunft_id <> ?", u.teilnehmer(), h);
                }
                case ENTFAELLT -> {
                    if (ja) abziehen(t, h, u.teilnehmer());
                }
            }
        }
        // Meldungen, die nicht zählten und aus der Datei verschwunden sind, braucht niemand mehr
        Set<Long> inDatei = new HashSet<>(p.zuordnung().values());
        for (Meldung m : meldungen(turnierId)) {
            if (m.herkunft() == h && !m.gilt() && !inDatei.contains(m.teilnehmer())) {
                jdbc.update("DELETE FROM meldung WHERE herkunft_id = ? AND teilnehmer_id = ?", h, m.teilnehmer());
            }
        }
        service.startgruppenVerteilen(t, neue);
        teilnehmer.flush();
        protokoll.vergleiche(t, vorher);
        teilnehmer.flush();
        return uebersicht(turnierId);
    }

    /**
     * Nimmt eine Herkunft ganz zurück. Wer nur von dort kam, wird aus dem Turnier gelöscht. Wer auch woanders gemeldet ist
     * oder schon ein Ergebnis hat, bleibt.
     */
    public Uebersicht entfernen(long turnierId, long herkunftId) {
        Turnier t = service.turnier(turnierId);
        Integer da = jdbc.queryForObject("SELECT COUNT(*) FROM meldung_herkunft WHERE id = ? AND turnier_id = ?", Integer.class, herkunftId, turnierId);
        if (da == null || da == 0) throw new IllegalArgumentException("Diese Meldung gibt es nicht mehr.");
        var vorher = protokoll.bild(turnierId);
        for (Meldung m : meldungen(turnierId)) {
            if (m.herkunft() != herkunftId || !m.gilt() || ergebnisse.countByTeilnehmerId(m.teilnehmer()) > 0) continue;
            abziehen(t, herkunftId, m.teilnehmer());
        }
        teilnehmer.flush();
        jdbc.update("DELETE FROM meldung_herkunft WHERE id = ?", herkunftId);
        protokoll.vergleiche(t, vorher);
        teilnehmer.flush();
        return uebersicht(turnierId);
    }

    /** Diese Herkunft meldet ihn nicht mehr: Dann zählt die Meldung einer anderen, sonst ist er nicht mehr dabei. */
    private void abziehen(Turnier t, long herkunft, long id) {
        Meldung ersatz = ersatz(meldungen(t.getId()), herkunft, id);
        jdbc.update("DELETE FROM meldung WHERE herkunft_id = ? AND teilnehmer_id = ?", herkunft, id);
        if (ersatz == null) {
            service.loeschenOhneProtokoll(t.getId(), id);
            return;
        }
        felderSetzen(t, service.laden(t.getId(), id), ersatz.werte(), Set.of(Feld.values()));
        jdbc.update("UPDATE meldung SET gilt = TRUE WHERE herkunft_id = ? AND teilnehmer_id = ?", ersatz.herkunft(), id);
    }

    /** Beste andere Meldung derselben Person, null = keine. */
    private static Meldung ersatz(List<Meldung> alle, long herkunft, long id) {
        return alle.stream().filter(m -> m.teilnehmer() == id && m.herkunft() != herkunft)
                .max(java.util.Comparator.comparingInt(m -> m.werte().vorleistung() == null ? -1 : m.werte().vorleistung())).orElse(null);
    }

    private void felderSetzen(Turnier t, Teilnehmer tn, Werte w, Set<Feld> felder) {
        if (felder.contains(Feld.KLASSE)) service.umsetzen(tn, t.klasse(w.klasse()));
        if (felder.contains(Feld.VORLEISTUNG) && w.vorleistung() != null) tn.setVorleistung(w.vorleistung());
        if (felder.contains(Feld.VEREIN) && w.verein() != null) service.vereinSetzen(tn, w.verein());
    }

    private void merken(long herkunft, long id, Werte w, boolean gilt) {
        teilnehmer.flush();
        jdbc.update("DELETE FROM meldung WHERE herkunft_id = ? AND teilnehmer_id = ?", herkunft, id);
        jdbc.update("INSERT INTO meldung (herkunft_id, teilnehmer_id, klasse_nummer, vorleistung, verein, gilt) VALUES (?, ?, ?, ?, ?, ?)",
                herkunft, id, w.klasse(), w.vorleistung(), w.verein(), gilt);
    }

    /** Nur die übernommenen Felder gelten als gelesen, der Rest wird beim nächsten Mal wieder gefragt. */
    private void felderMerken(long herkunft, long id, Werte w, Set<Feld> felder) {
        for (Feld f : felder) {
            String spalte = switch (f) {
                case KLASSE -> "klasse_nummer";
                case VORLEISTUNG -> "vorleistung";
                case VEREIN -> "verein";
            };
            Object wert = switch (f) {
                case KLASSE -> w.klasse();
                case VORLEISTUNG -> w.vorleistung();
                case VEREIN -> w.verein();
            };
            jdbc.update("UPDATE meldung SET " + spalte + " = ? WHERE herkunft_id = ? AND teilnehmer_id = ?", wert, herkunft, id);
        }
    }

    private long herkunftSpeichern(long turnierId, String name, LocalDateTime stand) {
        Long id = herkunftId(turnierId, name);
        if (id == null) {
            jdbc.update("INSERT INTO meldung_herkunft (turnier_id, name, stand, eingelesen_am) VALUES (?, ?, ?, ?)", turnierId,
                    name, stand, LocalDateTime.now());
            return herkunftId(turnierId, name);
        }
        jdbc.update("UPDATE meldung_herkunft SET stand = ?, eingelesen_am = ? WHERE id = ?", stand, LocalDateTime.now(), id);
        return id;
    }

    private Long herkunftId(long turnierId, String name) {
        return jdbc.queryForList("SELECT id FROM meldung_herkunft WHERE turnier_id = ? AND LOWER(name) = LOWER(?)", Long.class,
                turnierId, name.trim()).stream().findFirst().orElse(null);
    }

    private List<Meldung> meldungen(long turnierId) {
        return jdbc.query("SELECT m.* FROM meldung m JOIN meldung_herkunft h ON h.id = m.herkunft_id WHERE h.turnier_id = ? ORDER BY m.id",
                (rs, i) -> new Meldung(rs.getLong("herkunft_id"), rs.getLong("teilnehmer_id"), new Werte(rs.getInt("klasse_nummer"),
                        rs.getObject("vorleistung", Integer.class), rs.getString("verein")), rs.getBoolean("gilt")), turnierId);
    }

    private Plan plan(long turnierId, byte[] daten, String dateiname, String gewuenscht, boolean zweistellig) {
        Turnier t = service.turnier(turnierId);
        if (!aktiv(t)) {
            throw new IllegalArgumentException("Meldungen von unteren Meisterschaften gibt es nur bei Meisterschaften über der Vereinsebene.");
        }
        TeilnehmerImport.Ergebnis datei = TeilnehmerImport.lies(Tabellendatei.lies(daten, dateiname), Map.of(), t.regeln(),
                t.getDatum().getYear(), zweistellig);
        if (datei.fehlt() != null) {
            throw new IllegalArgumentException("Die Spalten Vorname und Nachname fehlen. Listen mit anderen Spaltennamen gehen unter „Datei importieren“.");
        }
        String herkunft = gewuenscht != null && !gewuenscht.isBlank() ? gewuenscht.trim() : datei.herkunft();
        Long h = herkunft == null ? null : herkunftId(turnierId, herkunft);
        LocalDateTime zuletzt = h == null ? null : zeit(jdbc.queryForObject("SELECT stand FROM meldung_herkunft WHERE id = ?", Timestamp.class, h));

        List<Zeile> zeilen = new ArrayList<>();
        Map<Integer, Angaben> angaben = new HashMap<>();
        Map<Integer, Werte> werte = new HashMap<>();
        Map<Integer, String> hinweise = new HashMap<>();
        List<Meldeabgleich.Dateizeile> gelesen = new ArrayList<>();
        for (TeilnehmerImport.Zeile z : datei.zeilen()) {
            String name = z.angaben() == null ? "Zeile " + z.nummer() : name(z.angaben());
            try {
                if (z.fehler() != null) throw new IllegalArgumentException(z.fehler());
                var a = service.mitMeldeklasse(t, z);
                Klasse k = service.klasseFuer(t, a.angaben());
                Angaben mitKlasse = a.angaben().mitKlasse(k.getNummer());
                angaben.put(z.nummer(), mitKlasse);
                Werte w = new Werte(k.getNummer(), mitKlasse.vorleistung(), mitKlasse.verein());
                werte.put(z.nummer(), w);
                hinweise.put(z.nummer(), java.util.stream.Stream.of(a.hinweis(), z.hinweis()).filter(x -> x != null)
                        .collect(Collectors.joining(" ")));
                gelesen.add(new Meldeabgleich.Dateizeile(z.nummer(), new de.apollon.domain.klassen.Dubletten.Person(mitKlasse.vorname(),
                        mitKlasse.nachname(), mitKlasse.geburtsdatum(), mitKlasse.passnummer()), k.getBogenklasse(), w));
            } catch (IllegalArgumentException e) {
                zeilen.add(new Zeile("f" + z.nummer(), "FEHLER", name, null, null, null, false, false, e.getMessage()));
            }
        }

        List<Meldung> alle = meldungen(turnierId);
        Map<Long, Meldung> eigene = new HashMap<>();
        Map<Long, String> von = new HashMap<>();
        Map<Long, String> namen = new HashMap<>();
        uebersicht(turnierId).herkuenfte().forEach(x -> namen.put(x.id(), x.name()));
        for (Meldung m : alle) {
            if (h != null && m.herkunft() == h) eigene.put(m.teilnehmer(), m);
            if (m.gilt()) von.put(m.teilnehmer(), namen.get(m.herkunft()));
        }
        Map<Long, Teilnehmer> da = new LinkedHashMap<>();
        teilnehmer.alleImTurnier(turnierId).forEach(x -> da.put(x.getId(), x));
        Set<Long> mitErgebnis = new HashSet<>(jdbc.queryForList("SELECT DISTINCT e.teilnehmer_id FROM ergebnis e JOIN teilnehmer t "
                + "ON t.id = e.teilnehmer_id WHERE t.turnier_id = ?", Long.class, turnierId));
        var abgleich = Meldeabgleich.vergleiche(gelesen, da.values().stream().map(x -> {
            Meldung m = eigene.get(x.getId());
            var s = x.getSchuetze();
            return new Meldeabgleich.Gemeldet(x.getId(), new de.apollon.domain.klassen.Dubletten.Person(x.vorname(), x.nachname(),
                    s.getGeburtsdatum(), s.getPassnummer()), x.getKlasse().getBogenklasse(),
                    new Werte(x.getKlasse().getNummer(), x.getVorleistung(), x.vereinsname()), m == null ? null : m.werte(),
                    m != null && m.gilt(), mitErgebnis.contains(x.getId()));
        }).toList());

        Map<String, Unterschied> auswahl = new LinkedHashMap<>();
        for (Unterschied u : abgleich.unterschiede()) {
            String id = u.art().name().charAt(0) + String.valueOf(u.zeile() == null ? u.teilnehmer() : u.zeile());
            auswahl.put(id, u);
            Teilnehmer tn = u.teilnehmer() == null ? null : da.get(u.teilnehmer());
            Werte w = u.zeile() == null ? null : werte.get(u.zeile());
            String name = tn != null ? tn.anzeigename() : name(angaben.get(u.zeile()));
            Klasse k = tn != null ? tn.getKlasse() : t.klasse(w.klasse());
            Werte heute = tn == null ? null : new Werte(tn.getKlasse().getNummer(), tn.getVorleistung(), tn.vereinsname());
            List<String> h2 = new ArrayList<>();
            if (u.zeile() != null && !hinweise.get(u.zeile()).isBlank()) h2.add(hinweise.get(u.zeile()));
            String vorher = null;
            String nachher = null;
            switch (u.art()) {
                case NEU -> nachher = w.vorleistung() == null ? "ohne Vorleistung" : w.vorleistung() + " Ringe";
                case GEAENDERT, VON_HAND -> {
                    vorher = text(t, heute, u.felder());
                    nachher = text(t, w, u.felder());
                }
                case DOPPELT -> {
                    String quelle = von.get(tn.getId());
                    vorher = (quelle == null ? "von Hand gemeldet" : quelle) + ": " + text(t, heute, Set.of(Feld.KLASSE, Feld.VORLEISTUNG));
                    nachher = (herkunft == null ? "Datei" : herkunft) + ": " + text(t, w, Set.of(Feld.KLASSE, Feld.VORLEISTUNG));
                    if (quelle != null) {
                        h2.add("Bei zwei Meisterschaften derselben Stufe darf niemand starten (SpO 0.7.4.1).");
                    }
                }
                case ENTFAELLT -> {
                    vorher = "gemeldet";
                    Meldung ersatz = ersatz(alle, h, tn.getId());
                    nachher = ersatz == null ? "nicht mehr in der Datei"
                            : "es gilt wieder " + namen.get(ersatz.herkunft()) + ": " + text(t, ersatz.werte(), Set.of(Feld.KLASSE, Feld.VORLEISTUNG));
                    if (!u.waehlbar()) h2.add("Hat schon ein Ergebnis und bleibt deshalb im Turnier.");
                    else if (!mannschaften.mitMitglied(tn.getId()).isEmpty()) {
                        h2.add("Steht in " + mannschaften.mitMitglied(tn.getId()).stream().map(Mannschaft::getName).collect(Collectors.joining(" und ")) + ".");
                    }
                }
            }
            if (tn != null && mitErgebnis.contains(tn.getId()) && u.felder().contains(Feld.KLASSE)) {
                h2.add("Hat schon ein Ergebnis. Mit der Klasse ändern sich die Ranglisten.");
            }
            zeilen.add(new Zeile(id, u.art().name(), name, k.getName(), vorher, nachher, u.vorgewaehlt(), u.waehlbar(),
                    h2.isEmpty() ? null : String.join(" ", h2)));
        }
        for (int n : abgleich.mehrfach()) {
            zeilen.add(new Zeile("m" + n, "FEHLER", name(angaben.get(n)), t.klasse(werte.get(n).klasse()).getName(), null, null,
                    false, false, "Steht in der Datei zweimal, gelesen wird die erste Zeile."));
        }
        String aelter = zuletzt != null && datei.stand() != null && datei.stand().isBefore(zuletzt)
                ? "Diese Datei ist älter als die zuletzt eingelesene. Ist es die richtige?" : null;
        Vorschau v = new Vorschau(herkunft, h != null, datei.stand(), aelter, abgleich.gleich().size(), zeilen, datei.zweistellig(),
                Integer.toHexString((herkunft + zeilen).hashCode()));
        return new Plan(v, auswahl, angaben, werte, abgleich.zuordnung());
    }

    private static String text(Turnier t, Werte w, Set<Feld> felder) {
        List<String> s = new ArrayList<>();
        if (felder.contains(Feld.KLASSE)) s.add(t.klasse(w.klasse()).getName());
        if (felder.contains(Feld.VORLEISTUNG)) s.add(w.vorleistung() == null ? "ohne Vorleistung" : w.vorleistung() + " Ringe");
        if (felder.contains(Feld.VEREIN)) s.add(w.verein() == null || w.verein().isBlank() ? "ohne Verein" : w.verein());
        return String.join(", ", s);
    }

    private static String name(Angaben a) {
        return ((a.vorname() == null ? "" : a.vorname()) + " " + (a.nachname() == null ? "" : a.nachname())).trim();
    }

    private static LocalDateTime zeit(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }
}
