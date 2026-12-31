package de.apollon.server.protokoll;

import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.domain.protokoll.Begruendungspflicht;
import de.apollon.domain.protokoll.Pruefkette;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Turnier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Änderungshistorie gegen Regress (07_Neue_Anforderungen A2).
 * <p>
 * Die Dienste rufen {@link #protokolliere} selbst auf, nicht über JPA-Listener, damit Begründung und Gerät aus der
 * Anfrage zur Verfügung stehen ({@link Aenderungskontext}). Protokolliert wird ab dem ersten Ergebnis eines Turniers.
 * Fehlt eine nötige Begründung ({@link Begruendungspflicht}), wird die ganze Änderung abgelehnt, die Transaktion
 * rollt zurück und die Oberfläche fragt nach.
 * <p>
 * Für Teilnehmer und Mannschaften gibt es einen Vorher-Nachher-Vergleich ({@link #bild}, {@link #vergleiche}). So
 * erfasst eine Stelle alle Felder, egal welcher Dienst sie ändert (Klasse, Startplatz, Stechen, Los ...).
 */
@Service
@Transactional
public class AenderungService {

    /** Ein Feld mit Art und lesbarem Wert. null = nicht gesetzt. */
    record Wert(Aenderungsart art, String text) {
    }

    /** Ein Teilnehmer oder eine Mannschaft zu einem Zeitpunkt. */
    record Objektbild(Aenderungsart art, Long objektId, String betrifft, Integer startgruppe, String teilnahme,
                      Map<String, Wert> felder) {
    }

    /** Stand aller Teilnehmer und Mannschaften eines Turniers. null-Inhalt = Protokoll noch nicht aktiv. */
    public record Bild(Map<String, Objektbild> objekte) {
    }

    public record Pruefung(boolean unveraendert, Long ersterBruch, int eintraege, String text) {
    }

    public record Eintrag(long id, LocalDateTime zeitpunkt, String geraet, Aenderungsart art, String artBezeichnung,
                          String betrifft, String feld, String alt, String neu, String grund) {
    }

    public record AushangInfo(Integer durchgang, LocalDateTime zeitpunkt, String geraet, boolean amtlich) {
    }

    public record Protokoll(Pruefung pruefung, List<Eintrag> eintraege, List<AushangInfo> aushaenge) {
    }

    private final AenderungRepository aenderungen;
    private final AushangRepository aushaenge;
    private final TeilnehmerRepository teilnehmer;
    private final MannschaftRepository mannschaften;
    private final JdbcTemplate jdbc;

    public AenderungService(AenderungRepository aenderungen, AushangRepository aushaenge, TeilnehmerRepository teilnehmer,
                            MannschaftRepository mannschaften, JdbcTemplate jdbc) {
        this.aenderungen = aenderungen;
        this.aushaenge = aushaenge;
        this.teilnehmer = teilnehmer;
        this.mannschaften = mannschaften;
        this.jdbc = jdbc;
    }

    /** Ab dem ersten Ergebnis wird protokolliert. */
    @Transactional(readOnly = true)
    public boolean aktiv(long turnierId) {
        Boolean da = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM ergebnis e JOIN teilnehmer t ON t.id = e.teilnehmer_id "
                + "WHERE t.turnier_id = ?)", Boolean.class, turnierId);
        return Boolean.TRUE.equals(da);
    }

    /**
     * Protokolliert eine Änderung und prüft vorher, ob eine Begründung nötig ist.
     *
     * @param startgruppe Startgruppe des Betroffenen, null wenn die Änderung keiner Startgruppe gehört (Finale, Klasse)
     * @param alt         null = vorher nicht gesetzt, dann ist es keine Korrektur
     */
    public void protokolliere(Turnier t, Aenderungsart art, Long objektId, String betrifft, Integer startgruppe,
                              String feld, Object alt, Object neu) {
        eintragen(t, art, objektId, betrifft, startgruppe, feld, text(alt), text(neu), true, null);
    }

    /**
     * Protokolliert ohne Prüfung der Begründung. Für Folgen einer schon geprüften Änderung (z. B. Stechen wird
     * zurückgesetzt, weil ein Ergebnis korrigiert wurde) und für den Abschluss selbst.
     *
     * @param hinweis steht als Begründung im Protokoll, wenn die Anfrage keine mitbringt
     */
    public void protokolliereOhnePruefung(Turnier t, Aenderungsart art, Long objektId, String betrifft, String feld,
                                          Object alt, Object neu, String hinweis) {
        eintragen(t, art, objektId, betrifft, null, feld, text(alt), text(neu), false, hinweis);
    }

    private void eintragen(Turnier t, Aenderungsart art, Long objektId, String betrifft, Integer startgruppe, String feld,
                           String alt, String neu, boolean pruefen, String hinweis) {
        if (Objects.equals(alt, neu) || !aktiv(t.getId())) return;
        Aenderungskontext.Daten k = Aenderungskontext.aktuell();
        if (pruefen) {
            Begruendungspflicht.pruefe(Begruendungspflicht.stufe(art, alt != null, ausgehaengt(t.getId(), startgruppe, art, objektId, betrifft),
                    t.isAbgeschlossen() || zweiteAbgeschlossen(t, art)), k.grund(), k.bestaetigt());
        }
        // Einträge eines Turniers nacheinander, sonst hätten zwei gleichzeitige denselben Vorgänger
        jdbc.queryForObject("SELECT id FROM turnier WHERE id = ? FOR UPDATE", Long.class, t.getId());
        String vorgaenger = jdbc.query("SELECT pruefsumme FROM aenderung WHERE turnier_id = ? ORDER BY id DESC LIMIT 1",
                rs -> rs.next() ? rs.getString(1) : null, t.getId());
        // Millisekunden: so liest die Datenbank den Zeitpunkt genau so zurück, wie er in die Prüfsumme ging
        LocalDateTime jetzt = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        String grund = k.grund() != null ? k.grund() : hinweis;
        Aenderung a = aenderungen.save(new Aenderung(t.getId(), jetzt, k.geraet(), art, objektId, kurz(betrifft, 200), kurz(feld, 100),
                kurz(alt, 1000), kurz(neu, 1000), kurz(grund, 1000), vorgaenger));
        // Weitergezählt, nie nachgezählt: Ein vorher gelöschter Eintrag soll auch nach dem nächsten auffallen (13 B10)
        if (jdbc.update("UPDATE aenderung_stand SET anzahl = anzahl + 1, pruefsumme = ? WHERE turnier_id = ?", a.getPruefsumme(), t.getId()) == 0) {
            jdbc.update("INSERT INTO aenderung_stand (turnier_id, anzahl, pruefsumme) VALUES (?, 1, ?)", t.getId(), a.getPruefsumme());
        }
        if (t.getAbgeschlossenAm() != null && art != Aenderungsart.ABSCHLUSS && art != Aenderungsart.REKORD
                && art != Aenderungsart.DATENSCHUTZ) t.geaendertNachAbschluss(jetzt);
        if (art.wirktAufErgebnisliste()) {
            jdbc.update("UPDATE turnier SET geaendert_nach_abschluss = ? WHERE erste_runde_id = ? AND abgeschlossen_am IS NOT NULL", jetzt, t.getId());
        }
    }

    /** Die erste Runde zählt in der zweiten mit. Ist die abgeschlossen, ändert eine Korrektur hier auch deren Endergebnis (14 M20). */
    private boolean zweiteAbgeschlossen(Turnier t, Aenderungsart art) {
        return art.wirktAufErgebnisliste() && Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT COUNT(*) > 0 FROM turnier WHERE erste_runde_id = ? AND abgeschlossen", Boolean.class, t.getId()));
    }

    // ---- Vorher-Nachher für Teilnehmer und Mannschaften

    /** Stand vor einer Änderung. Vor dem ersten Ergebnis leer, dann vergleicht {@link #vergleiche} nichts. */
    @Transactional(readOnly = true)
    public Bild bild(long turnierId) {
        if (!aktiv(turnierId)) return new Bild(null);
        Map<String, Objektbild> m = new LinkedHashMap<>();
        for (Teilnehmer x : teilnehmer.alleImTurnier(turnierId)) m.put("t" + x.getId(), bild(x));
        List<Mannschaft> alle = mannschaften.jedeArtImTurnier(turnierId);
        // Schlüssel ohne ID: automatisch neu gebildete Mannschaften gleichen Namens gelten als dieselbe
        for (Mannschaft x : alle) m.put("m" + x.getKlasse().getId() + "|" + x.getArt() + "|" + x.getName(), bild(x));
        return new Bild(m);
    }

    /** Vergleicht mit dem Stand vorher und protokolliert jede Abweichung, mit Prüfung der Begründung. */
    public void vergleiche(Turnier t, Bild vorher) {
        if (vorher.objekte() == null) return;
        Map<String, Objektbild> nachher = bild(t.getId()).objekte();
        for (var e : vorher.objekte().entrySet()) {
            Objektbild a = e.getValue();
            Objektbild n = nachher.get(e.getKey());
            if (n == null) {
                protokolliere(t, a.art(), a.objektId(), a.betrifft(), a.startgruppe(), "Teilnahme", a.teilnahme(), null);
                continue;
            }
            for (var f : n.felder().entrySet()) {
                Wert alt = a.felder().get(f.getKey());
                protokolliere(t, f.getValue().art(), n.objektId(), n.betrifft(), a.startgruppe(), f.getKey(),
                        alt == null ? null : alt.text(), f.getValue().text());
            }
        }
        for (var e : nachher.entrySet()) {
            if (vorher.objekte().containsKey(e.getKey())) continue;
            Objektbild n = e.getValue();
            protokolliere(t, n.art(), n.objektId(), n.betrifft(), n.startgruppe(), "Teilnahme", null, n.teilnahme());
        }
    }

    private static Objektbild bild(Teilnehmer x) {
        Map<String, Wert> f = new LinkedHashMap<>();
        f.put("Name", new Wert(Aenderungsart.TEILNEHMER, x.anzeigename()));
        f.put("Verein", new Wert(Aenderungsart.TEILNEHMER, x.vereinsname()));
        f.put("Klasse", new Wert(Aenderungsart.KLASSE, x.getKlasse().getName()));
        f.put("Startgruppe", new Wert(Aenderungsart.STARTGRUPPE, x.getDurchgang() + ". Startgruppe"));
        f.put("Startplatz", new Wert(Aenderungsart.STARTPLATZ, x.startplatz() == null ? null : x.startplatz().toString()));
        f.put("Auflage", new Wert(Aenderungsart.AUFLAGE, x.getAuflage() == null ? null : x.getAuflage().kurz()));
        // Beide Zustände ausgeschrieben: Abmelden nach dem Aushang ist eine Korrektur der Liste
        f.put("Einzelwertung", new Wert(Aenderungsart.ABMELDUNG, x.isAbmeldungEinzel() ? "abgemeldet" : "angemeldet"));
        f.put("Mannschaftswertung", new Wert(Aenderungsart.ABMELDUNG, x.isAbmeldungMannschaft() ? "abgemeldet" : "angemeldet"));
        f.put("Gaststarter", new Wert(Aenderungsart.TEILNEHMER, x.isGaststarter() ? "ja" : null));
        f.put("Weitermeldung", new Wert(Aenderungsart.TEILNEHMER,
                x.getWeitermeldung() == de.apollon.domain.meldung.Weitermeldung.Wunsch.NEIN ? "verzichtet" : null));
        f.put("Vorleistung", new Wert(Aenderungsart.TEILNEHMER, x.getVorleistung() == null ? null : x.getVorleistung() + " Ringe"));
        f.put("Nation", new Wert(Aenderungsart.TEILNEHMER, x.nation()));
        f.put("Stechen", new Wert(Aenderungsart.STECHEN, stechen(x.getStechen())));
        f.put("Los", new Wert(Aenderungsart.LOS, x.getLos() == 0 ? null : "Los " + x.getLos()));
        return new Objektbild(Aenderungsart.TEILNEHMER, x.getId(), x.nachname() + ", " + x.vorname(), x.getDurchgang(),
                x.getKlasse().getName() + ", " + x.getDurchgang() + ". Startgruppe", f);
    }

    private static Objektbild bild(Mannschaft x) {
        Map<String, Wert> f = new LinkedHashMap<>();
        String mitglieder = x.getMitglieder().stream().map(Teilnehmer::anzeigename).collect(Collectors.joining(", "));
        f.put("Mitglieder", new Wert(Aenderungsart.MANNSCHAFT, mitglieder));
        f.put("Stechen", new Wert(Aenderungsart.STECHEN, stechen(x.getStechen())));
        f.put("Los", new Wert(Aenderungsart.LOS, x.getLos() == 0 ? null : "Los " + x.getLos()));
        String name = switch (x.getArt()) {
            case MIXED -> "Mixed ";
            case FUENFER -> "Mixed Mannschaft ";
            case TEAM -> "Mannschaft ";
        } + x.getName();
        return new Objektbild(Aenderungsart.MANNSCHAFT, x.getId(), name, null,
                x.getArt() == Mannschaft.Art.FUENFER ? mitglieder : x.getKlasse().getName() + ": " + mitglieder, f);
    }

    /** Stechwerte aus {@code Gleichstandspruefung.stechenWerte}: 2 = weiter, 1 = ausgeschieden. */
    private static String stechen(int wert) {
        return switch (wert) {
            case 0 -> null;
            case 1 -> "ausgeschieden";
            case 2 -> "kommt weiter";
            default -> String.valueOf(wert);
        };
    }

    // ---- Persönliche Daten löschen (04 Nr. 67)

    /**
     * Ersetzt die Namen eines gelöschten Schützen im Protokoll eines Turniers und rechnet die Prüfsummen neu. Ein
     * eigener Eintrag am Ende sagt, dass es geschehen ist. Frühere Veränderungen von außen bleiben sichtbar
     * ({@link Pruefkette#neuRechnen}).
     *
     * @param namen      Schreibweisen, die ersetzt werden
     * @param objektIds  nur Einträge dieser Teilnehmer ändern, null = alle Einträge des Turniers
     * @return Zahl der geänderten Einträge
     */
    public int namenLoeschen(Turnier t, java.util.Collection<String> namen, java.util.Set<Long> objektIds, String ersatz) {
        List<Aenderung> alle = aenderungen.findByTurnierIdOrderByIdAsc(t.getId());
        List<Pruefkette.Glied> alt = alle.stream().map(a -> new Pruefkette.Glied(a.kettenfelder(), a.getPruefsumme())).toList();
        List<List<String>> neu = new ArrayList<>();
        java.util.Set<Integer> betroffen = new java.util.HashSet<>();
        for (int i = 0; i < alle.size(); i++) {
            Aenderung a = alle.get(i);
            List<String> felder = new ArrayList<>(a.kettenfelder());
            if (objektIds == null || objektIds.contains(a.getObjektId())) {
                // Felder 5, 7, 8 und 9: betrifft, alt, neu und Begründung (Aenderung.kettenfelder)
                for (int f : new int[]{5, 7, 8, 9}) {
                    String s = felder.get(f);
                    if (s == null) continue;
                    for (String n : namen) s = s.replace(n, ersatz);
                    if (!s.equals(felder.get(f))) betroffen.add(i);
                    felder.set(f, s);
                }
            }
            neu.add(felder);
        }
        if (betroffen.isEmpty()) return 0;
        List<String> summen = Pruefkette.neuRechnen(alt, neu);
        for (int i = 0; i < alle.size(); i++) {
            List<String> f = neu.get(i);
            jdbc.update("UPDATE aenderung SET betrifft = ?, alt = ?, neu = ?, grund = ?, pruefsumme = ? WHERE id = ?",
                    f.get(5), f.get(7), f.get(8), f.get(9), summen.get(i), alle.get(i).getId());
        }
        // Passte das Ende vorher nicht, bleibt es unstimmig
        jdbc.update("UPDATE aenderung_stand SET pruefsumme = ? WHERE turnier_id = ? AND pruefsumme = ?", summen.getLast(), t.getId(),
                alt.getLast().pruefsumme());
        protokolliereOhnePruefung(t, Aenderungsart.DATENSCHUTZ, null, null, "Persönliche Daten", null,
                "Ein Schütze wurde gelöscht. Sein Name ist in " + betroffen.size()
                        + (betroffen.size() == 1 ? " Eintrag" : " Einträgen") + " ersetzt, die Prüfsummen sind neu gerechnet.", null);
        return betroffen.size();
    }

    // ---- Aushang

    /** "Wird diese Liste ausgehängt?" Ja. */
    public void aushang(long turnierId, Integer durchgang, boolean amtlich) {
        // Abgeschnitten wie in eintragen(): Die Datenbank rundet sonst auch nach oben, und der Aushang läge in der Zukunft
        LocalDateTime jetzt = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        aushaenge.save(new Aushang(turnierId, durchgang, jetzt, Aenderungskontext.aktuell().geraet(), amtlich));
    }

    @Transactional(readOnly = true)
    public boolean ausgehaengt(long turnierId, Integer startgruppe) {
        return aushaenge.findByTurnierIdOrderByZeitpunkt(turnierId).stream()
                .anyMatch(a -> a.getDurchgang() == null || startgruppe == null || a.getDurchgang().equals(startgruppe));
    }

    /** Wie oben, Entscheidungen nach der Qualifikation zählen erst ab einem späteren Aushang (Begruendungspflicht.ausgehaengt). */
    private boolean ausgehaengt(long turnierId, Integer startgruppe, Aenderungsart art, Long objektId, String betrifft) {
        List<LocalDateTime> passend = aushaenge.findByTurnierIdOrderByZeitpunkt(turnierId).stream()
                .filter(a -> a.getDurchgang() == null || startgruppe == null || a.getDurchgang().equals(startgruppe))
                .map(Aushang::getZeitpunkt).toList();
        LocalDateTime letzte = !art.nachDerQualifikation() || passend.isEmpty() ? null : objektId == null
                ? jdbc.queryForObject("SELECT MAX(zeitpunkt) FROM aenderung WHERE turnier_id = ? AND objekt = ? AND objekt_id IS NULL",
                        LocalDateTime.class, turnierId, art.name())
                : jdbc.queryForObject("SELECT MAX(zeitpunkt) FROM aenderung WHERE turnier_id = ? AND objekt = ? AND objekt_id = ?",
                        LocalDateTime.class, turnierId, art.name(), objektId);
        // Neu gebildete Vereinsmannschaften haben eine neue ID, gelten aber als dieselbe (siehe bild)
        if (letzte == null && art.nachDerQualifikation() && !passend.isEmpty() && betrifft != null) {
            letzte = jdbc.queryForObject("SELECT MAX(zeitpunkt) FROM aenderung WHERE turnier_id = ? AND objekt = ? AND betrifft = ?",
                    LocalDateTime.class, turnierId, art.name(), kurz(betrifft, 200));
        }
        return Begruendungspflicht.ausgehaengt(art, letzte, passend);
    }

    // ---- Lesen und prüfen

    @Transactional(readOnly = true)
    public Protokoll protokoll(long turnierId) {
        List<Aenderung> alle = aenderungen.findByTurnierIdOrderByIdAsc(turnierId);
        List<Eintrag> eintraege = alle.stream().map(a -> new Eintrag(a.getId(), a.getZeitpunkt(), a.getGeraet(), a.getObjekt(),
                a.getObjekt().bezeichnung(), a.getBetrifft(), a.getFeld(), a.getAlt(), a.getNeu(), a.getGrund())).toList();
        List<AushangInfo> aus = aushaenge.findByTurnierIdOrderByZeitpunkt(turnierId).stream()
                .map(a -> new AushangInfo(a.getDurchgang(), a.getZeitpunkt(), a.getGeraet(), a.isAmtlich())).toList();
        return new Protokoll(pruefen(alle, stand(turnierId)), eintraege, aus);
    }

    /** Meldet, ob ein Eintrag nachträglich in der Datenbank verändert oder mittendrin gelöscht wurde. */
    @Transactional(readOnly = true)
    public Pruefung pruefen(long turnierId) {
        return pruefen(aenderungen.findByTurnierIdOrderByIdAsc(turnierId), stand(turnierId));
    }

    private Pruefkette.Stand stand(long turnierId) {
        return jdbc.query("SELECT anzahl, pruefsumme FROM aenderung_stand WHERE turnier_id = ?",
                rs -> rs.next() ? new Pruefkette.Stand(rs.getInt(1), rs.getString(2)) : null, turnierId);
    }

    private static Pruefung pruefen(List<Aenderung> alle, Pruefkette.Stand stand) {
        List<Pruefkette.Glied> kette = alle.stream().map(a -> new Pruefkette.Glied(a.kettenfelder(), a.getPruefsumme())).toList();
        int bruch = Pruefkette.ersterBruch(kette);
        Pruefkette.Ende ende = Pruefkette.ende(kette, stand);
        if (bruch < 0 && ende == Pruefkette.Ende.EINTRAEGE_FEHLEN) {
            int fehlen = stand.anzahl() - alle.size();
            return new Pruefung(false, null, alle.size(), "Achtung: Das Protokoll wurde außerhalb von Apollon verändert. "
                    + (fehlen == 1 ? "Ein Eintrag fehlt." : fehlen + " Einträge fehlen."));
        }
        if (bruch < 0 && ende == Pruefkette.Ende.VERAENDERT) {
            return new Pruefung(false, null, alle.size(), "Achtung: Das Protokoll wurde außerhalb von Apollon verändert. "
                    + "Die letzten Einträge sind nicht verlässlich.");
        }
        if (bruch < 0) {
            return new Pruefung(true, null, alle.size(), alle.isEmpty() ? "Noch keine Änderungen."
                    : "Das Protokoll ist vollständig und unverändert.");
        }
        Aenderung a = alle.get(bruch);
        return new Pruefung(false, a.getId(), alle.size(), "Achtung: Das Protokoll wurde außerhalb von Apollon verändert. "
                + "Ab dem Eintrag vom " + a.getZeitpunkt().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"))
                + " ist es nicht mehr verlässlich.");
    }

    private static String text(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o);
        return s.isBlank() ? null : s;
    }

    private static String kurz(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
