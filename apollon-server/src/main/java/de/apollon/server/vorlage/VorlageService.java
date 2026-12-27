package de.apollon.server.vorlage;

import tools.jackson.databind.ObjectMapper;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Wettkampfklasse;
import de.apollon.domain.vorlage.Vorjahr;
import de.apollon.server.rekord.RekordpruefungService;
import de.apollon.server.turnier.Durchgang;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Vorlagen und „Turnier wie letztes Jahr“ (07 Aufgabe G1). Eine Vorlage sind die Einstellungen eines Turniers ohne
 * Teilnehmer und Ergebnisse ({@link Turniervorlage}). W1 füllt seinen Entwurf aus der {@link Vorbelegung} und schickt die
 * Vorlage beim Anlegen mit, damit auch die Einstellungen späterer Stationen übernommen werden ({@link #anwenden}).
 */
@Service
public class VorlageService {

    /** Wird geworfen, wenn eine Vorlage dieses Namens schon besteht. Die Oberfläche fragt dann nach dem Ersetzen. */
    public static class NameVergeben extends RuntimeException {
        public NameVergeben(String name) {
            super("Eine Vorlage „" + name + "“ gibt es schon. Soll sie ersetzt werden?");
        }
    }

    /**
     * Woraus ein neues Turnier entstehen kann.
     *
     * @param quelle „vorlage:3“ oder „turnier:5“
     */
    public record Quelle(String quelle, String name, String beschreibung) {
    }

    public record Quellen(List<Quelle> vorlagen, List<Quelle> turniere) {
    }

    public record Termin(LocalDate datum, LocalTime uhrzeit) {
    }

    /**
     * @param plaetze   Plätze der Klasse aus der Vorlage (11 L1)
     * @param meldungen Meldungen im Turnier der Vorlage, Anteil für den Vorschlag der Plätze (04 Nr. 62)
     */
    public record KlasseWahl(String bogenklasse, String altersgruppe, de.apollon.domain.model.Geschlecht geschlecht,
                             int finalgroesse, Integer durchgang, Integer plaetze, Integer meldungen, String mannschaftIn) {
    }

    /**
     * Alles, was W1 in seinen Entwurf übernimmt, Schlüssel wie in der Anfrage zum Anlegen.
     *
     * @param hinweise was sich nicht übernehmen ließ, z. B. Klassen, die es nicht mehr gibt
     * @param vorlage  geht beim Anlegen mit zurück
     * @param vorjahr  Turnier, aus dem die Vorlage stammt, für die Teilnehmer des Vorjahres in W2
     */
    public record Vorbelegung(String quelle, String quelleName, Regelwerk regelwerk, String runde, Turniertyp typ,
                              String name, LocalDate datum, String ort, String veranstalter, int durchgaenge,
                              int distanzen, List<Termin> termine, boolean meisterschaft, boolean finale,
                              boolean rekorde, boolean mannschaften, Ebene ebene, boolean international,
                              List<KlasseWahl> klassen, String mannschaftsregel, boolean vereinsmannschaften,
                              BigDecimal startgeld, Integer qualiRinge, Integer qualiAnzahl, String einladung,
                              String bankverbindung, String startkarte,
                              List<RekordpruefungService.Angabe> rekordebenen, List<String> hinweise,
                              Turniervorlage vorlage, Long vorjahr,
                              de.apollon.domain.planung.Schiessleitung schiessleitung,
                              Turniervorlage.Platzplanung plaetze, boolean nurMannschaften, Long logo,
                              BigDecimal startgeldMannschaft) {
    }

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final TurnierRepository turniere;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final RekordpruefungService rekordpruefung;
    private final de.apollon.server.logo.LogoService logos;
    private final de.apollon.server.ausschreibung.AusschreibungService ausschreibung;

    public VorlageService(TurnierRepository turniere, JdbcTemplate jdbc, ObjectMapper json,
                          RekordpruefungService rekordpruefung,
                          de.apollon.server.ausschreibung.AusschreibungService ausschreibung,
                          de.apollon.server.logo.LogoService logos) {
        this.logos = logos;
        this.ausschreibung = ausschreibung;
        this.turniere = turniere;
        this.jdbc = jdbc;
        this.json = json;
        this.rekordpruefung = rekordpruefung;
    }

    // ------------------------------------------------------------------ Liste

    @Transactional(readOnly = true)
    public Quellen quellen() {
        List<Quelle> vorlagen = jdbc.query("SELECT id, name, inhalt FROM vorlage ORDER BY LOWER(name)",
                (rs, i) -> new Quelle("vorlage:" + rs.getLong("id"), rs.getString("name"),
                        beschreibung(lies(rs.getString("inhalt")))));
        List<Quelle> letzte = turniere.findAllByOrderByDatumDesc().stream().limit(20)
                .map(t -> new Quelle("turnier:" + t.getId(), t.getName(), beschreibung(t))).toList();
        return new Quellen(vorlagen, letzte);
    }

    private static String beschreibung(Turnier t) {
        return t.getRegelwerk().bezeichnung() + ", " + t.runde().name() + ", " + TAG.format(t.getDatum())
                + (t.getOrt() == null ? "" : ", " + t.getOrt());
    }

    private static String beschreibung(Turniervorlage v) {
        String runde;
        try {
            runde = v.regelwerk().definition().runde(v.runde()).name();
        } catch (RuntimeException e) {
            runde = v.runde();
        }
        return v.regelwerk().bezeichnung() + ", " + runde + (v.meisterschaft() ? ", Meisterschaft" : "")
                + ", " + v.klassen().size() + (v.klassen().size() == 1 ? " Klasse" : " Klassen");
    }

    // ------------------------------------------------------------------ Aus einem Turnier

    /** Die Einstellungen eines Turniers als Vorlage. */
    @Transactional(readOnly = true)
    public Turniervorlage ausTurnier(long turnierId, String name) {
        Turnier t = turnier(turnierId);
        List<Turniervorlage.Startgruppe> gruppen = t.getDurchgangsplan().stream()
                .sorted(java.util.Comparator.comparingInt(Durchgang::getNummer))
                .map(d -> new Turniervorlage.Startgruppe(Vorjahr.tagVersatz(d.getDatum(), t.getDatum()),
                        d.getStartzeit() == null ? null : d.getStartzeit().toLocalTime()))
                .toList();
        Map<Long, Integer> meldungen = new java.util.HashMap<>();
        jdbc.query("SELECT klasse_id, COUNT(*) FROM teilnehmer WHERE klasse_id IN (SELECT id FROM klasse WHERE turnier_id = ?) "
                + "GROUP BY klasse_id", rs -> { meldungen.put(rs.getLong(1), rs.getInt(2)); }, turnierId);
        List<Turniervorlage.KlasseVorlage> klassen = t.getKlassen().stream().map(k -> new Turniervorlage.KlasseVorlage(
                k.getBogenklasse(), k.getAltersgruppe(), k.getGeschlecht(), k.getFinalEinzel(), k.getDurchgang(),
                k.getStartgeld(), k.getQualiRinge(), k.getQualiAnzahl(), k.getLimitScheiben(), k.getZulassungRinge(),
                k.getPlaetze(), meldungen.getOrDefault(k.getId(), 0), k.getPflockFestgelegt(), k.getWeitermeldungAls(),
                k.getMannschaftIn() == null ? null : de.apollon.domain.mannschaft.Klassengruppen.schluessel(t.mannschaftsklasse(k).kennung()))).toList();
        return new Turniervorlage(Turniervorlage.ART, Turniervorlage.FORMAT, name, t.getName(), t.getDatum(),
                t.getRegelwerk(), t.runde().schluessel(), t.getOrt(), t.getVeranstalter(), t.getDistanzen(), gruppen,
                t.isMeisterschaft(), t.isFinale(), t.isRekorde(), t.isMannschaften(), t.getEbene(), t.isInternational(),
                t.getAushangfrist(), t.getMannschaftsregel(), t.isVereinsmannschaften(), t.getEroeffnungMindestens(),
                t.getEroeffnungMindestensJugend(), t.getLimitScheiben(), t.getLimitJeScheibe(), t.getEinladungText(),
                t.getBankverbindung(), t.getStartkartenText(), t.getMonitorTempo(), t.isMonitorNaechste(), klassen,
                rekordpruefung.angaben(t.getId()), t.getSchiessleitung(),
                new Turniervorlage.Platzplanung(t.getScheiben(), t.getSchuetzenJeScheibe(), t.isPlaetzeJeKlasse(),
                        t.getMindestzahlKlasse()), ausschreibung.angaben(turnierId).ohneMeldeschluss(), t.isNurMannschaften(), t.getLogoId(),
                t.getStartgeldMannschaft());
    }

    // ------------------------------------------------------------------ Speichern, Datei, Löschen

    /** „Einstellungen als Vorlage speichern“: Name wie „Kreismeisterschaft Halle“. */
    @Transactional
    public Quelle speichern(long turnierId, String name, boolean ersetzen) {
        String n = name(name);
        return ablegen(ausTurnier(turnierId, n), turnierId, ersetzen);
    }

    /** Liest eine Vorlage aus einer Datei eines anderen Vereins. Ohne Name gilt der aus der Datei. */
    @Transactional
    public Quelle importieren(byte[] datei, String name, boolean ersetzen) {
        Turniervorlage v;
        try {
            v = json.readValue(datei, Turniervorlage.class);
        } catch (tools.jackson.core.JacksonException e) {
            throw new IllegalArgumentException("Die Datei ist keine Vorlage von Apollon. Ist es die richtige Datei?");
        }
        if (v == null || !Turniervorlage.ART.equals(v.art())) {
            throw new IllegalArgumentException("Die Datei ist keine Vorlage von Apollon. Ist es die richtige Datei?");
        }
        if (v.format() > Turniervorlage.FORMAT) {
            throw new IllegalArgumentException("Die Vorlage stammt aus einer neueren Version von Apollon. Bitte Apollon aktualisieren.");
        }
        pruefe(v, new ArrayList<>());
        String n = name == null || name.isBlank() ? v.name() : name;
        return ablegen(v.mitName(name(n)).ohneLogo(), null, ersetzen);
    }

    private Quelle ablegen(Turniervorlage v, Long turnierId, boolean ersetzen) {
        Long vorhanden = jdbc.query("SELECT id FROM vorlage WHERE LOWER(name) = LOWER(?)",
                rs -> rs.next() ? rs.getLong(1) : null, v.name());
        if (vorhanden != null && !ersetzen) throw new NameVergeben(v.name());
        if (vorhanden != null) jdbc.update("DELETE FROM vorlage WHERE id = ?", vorhanden);
        var schluessel = new org.springframework.jdbc.support.GeneratedKeyHolder();
        String inhalt = schreibe(v);
        jdbc.update(con -> {
            var ps = con.prepareStatement("INSERT INTO vorlage (name, inhalt, turnier_id, erstellt_am) VALUES (?, ?, ?, ?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, v.name());
            ps.setString(2, inhalt);
            if (turnierId == null) ps.setNull(3, java.sql.Types.BIGINT);
            else ps.setLong(3, turnierId);
            ps.setObject(4, LocalDateTime.now());
            return ps;
        }, schluessel);
        long id = Objects.requireNonNull(schluessel.getKey()).longValue();
        return new Quelle("vorlage:" + id, v.name(), beschreibung(v));
    }

    /** Die Vorlage als Datei für andere Vereine. Ohne Bezug auf das eigene Turnier. */
    @Transactional(readOnly = true)
    public byte[] datei(long id) {
        return schreibe(vorlage(id).vorlage().ohneLogo()).getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public String dateiname(long id) {
        return "Vorlage " + vorlage(id).vorlage().name().replaceAll("[\\\\/:*?\"<>|]", " ").replaceAll("\\s+", " ").trim() + ".json";
    }

    @Transactional
    public void loeschen(long id) {
        if (jdbc.update("DELETE FROM vorlage WHERE id = ?", id) == 0) {
            throw new IllegalArgumentException("Diese Vorlage gibt es nicht mehr.");
        }
    }

    private static String name(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Unter welchem Namen soll die Vorlage gespeichert werden?");
        String n = name.trim();
        if (n.length() > 200) throw new IllegalArgumentException("Der Name ist zu lang, höchstens 200 Zeichen.");
        return n;
    }

    // ------------------------------------------------------------------ Vorbelegung für W1

    /**
     * Füllt W1 aus einer Vorlage oder einem früheren Turnier. Ohne Datum schlägt sie bei einem Turnier denselben
     * Wochentag ein Jahr später vor.
     */
    @Transactional(readOnly = true)
    public Vorbelegung vorbelegung(String quelle, LocalDate datum) {
        Gespeichert g = quelle(quelle);
        return vorbelegung(g.vorlage(), quelle, g.name(), g.turnierId(), datum, true, List.of());
    }

    /**
     * Vorbelegung aus einer Vorlage, die nicht gespeichert ist, z. B. aus einer Ausschreibung, die die KI gelesen hat
     * (07 I2). Klassen, die es in der Runde nicht gibt, fallen mit Hinweis weg.
     *
     * @param mitVorlage false = die Vorlage geht beim Anlegen nicht mit zurück, {@link #anwenden} entfällt
     * @param vorab      Hinweise, die vor den eigenen stehen
     */
    public Vorbelegung vorbelegung(Turniervorlage v, String quelle, String quelleName, Long turnierId, LocalDate datum,
                                   boolean mitVorlage, List<String> vorab) {
        List<String> hinweise = new ArrayList<>(vorab);
        Runde runde = pruefe(v, hinweise);
        Regelwerksdefinition regeln = v.regelwerk().definition();

        LocalDate neu = datum != null ? datum
                : v.datum() != null ? Vorjahr.datum(v.datum(), LocalDate.now()) : null;
        LocalDate beginn = neu == null ? LocalDate.now() : neu;
        String name = v.datum() == null || neu == null ? v.turniername() : Vorjahr.name(v.turniername(), v.datum(), neu);

        List<Turniervorlage.Startgruppe> gruppen = v.startgruppen() == null || v.startgruppen().isEmpty()
                ? List.of(new Turniervorlage.Startgruppe(0, null)) : v.startgruppen();
        List<Termin> termine = gruppen.stream()
                .map(s -> new Termin(beginn.plusDays(Math.max(0, s.tag())), s.uhrzeit())).toList();

        int distanzen = Math.min(Math.max(1, v.distanzen()), runde.maxDistanzen());
        if (distanzen != v.distanzen()) hinweise.add("Durchgänge je Startgruppe auf " + distanzen + " gesetzt.");

        Set<Klassenkennung> erlaubt = new HashSet<>(regeln.katalog(runde, null).stream().map(Wettkampfklasse::kennung).toList());
        List<KlasseWahl> klassen = new ArrayList<>();
        for (Turniervorlage.KlasseVorlage k : v.klassen() == null ? List.<Turniervorlage.KlasseVorlage>of() : v.klassen()) {
            Klassenkennung kennung = new Klassenkennung(k.bogenklasse(), k.altersgruppe(), k.geschlecht());
            if (!erlaubt.contains(kennung)) {
                hinweise.add("Die Klasse " + klassenname(regeln, kennung) + " gibt es bei " + runde.name() + " nicht mehr.");
                continue;
            }
            Integer gruppe = k.startgruppe() != null && k.startgruppe() >= 1 && k.startgruppe() <= gruppen.size()
                    ? k.startgruppe() : null;
            klassen.add(new KlasseWahl(k.bogenklasse(), k.altersgruppe(), k.geschlecht(), k.finalgroesse(), gruppe,
                    k.plaetze(), k.meldungen(), k.mannschaftIn()));
        }
        Turniervorlage.KlasseVorlage erste = v.klassen() == null || v.klassen().isEmpty() ? null : v.klassen().get(0);
        boolean finale = v.finale() && runde.finaleMoeglich();
        return new Vorbelegung(quelle, quelleName, v.regelwerk(), runde.schluessel(), runde.grundform(), name, neu,
                v.ort(), v.veranstalter(), gruppen.size(), distanzen, termine, v.meisterschaft(), finale, v.rekorde(),
                v.mannschaften(), v.meisterschaft() ? v.ebene() : null, v.international(), klassen,
                v.mannschaftsregel(), v.vereinsmannschaften(), erste == null ? null : erste.startgeld(),
                erste == null ? null : erste.qualiRinge(), erste == null ? null : erste.qualiAnzahl(), v.einladung(),
                v.bankverbindung(), v.startkarte(), v.rekordebenen() == null ? List.of() : v.rekordebenen(), hinweise,
                mitVorlage ? v : null, turnierId,
                v.schiessleitung() == null ? null : de.apollon.domain.planung.Schiessleitung.fuer(runde, v.schiessleitung()),
                platzplanung(v.plaetze(), runde, hinweise), v.mannschaften() && v.nurMannschaften(),
                v.logo() != null && logos.vorhanden(v.logo()) ? v.logo() : null, v.startgeldMannschaft());
    }

    /** Scheiben und Plätze der Vorlage, höchstens so viele Scheiben, wie die Runde erlaubt (11 L1). */
    private static Turniervorlage.Platzplanung platzplanung(Turniervorlage.Platzplanung p, Runde runde, List<String> hinweise) {
        if (p == null || p.scheiben() == null) return p;
        if (p.scheiben() <= runde.maxScheiben()) return p;
        hinweise.add(Turnier.scheibenwort(runde) + " auf " + runde.maxScheiben() + " gesetzt.");
        return new Turniervorlage.Platzplanung(runde.maxScheiben(), p.schuetzenJeScheibe(), p.plaetzeJeKlasse(), p.mindestzahlKlasse());
    }

    /** Prüft Regelwerk und Runde einer Vorlage. Fehlt etwas Wichtiges, gibt es eine Meldung. */
    private static Runde pruefe(Turniervorlage v, List<String> hinweise) {
        if (v.regelwerk() == null) throw new IllegalArgumentException("In der Vorlage fehlt das Regelwerk.");
        if (v.runde() == null || v.runde().isBlank()) throw new IllegalArgumentException("In der Vorlage fehlt die Runde.");
        try {
            return v.regelwerk().definition().runde(v.runde());
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Die Runde „" + v.runde() + "“ gibt es bei " + v.regelwerk().bezeichnung() + " nicht.");
        }
    }

    private static String klassenname(Regelwerksdefinition regeln, Klassenkennung k) {
        try {
            return regeln.bogenklasse(k.bogenklasse()).name() + " " + regeln.altersgruppe(k.altersgruppe()).name(k.geschlecht());
        } catch (RuntimeException e) {
            return k.bogenklasse() + " " + k.altersgruppe();
        }
    }

    // ------------------------------------------------------------------ Beim Anlegen

    /**
     * Übernimmt nach dem Anlegen, was W1 nicht fragt: Aushangfrist, Klasseneröffnung, Limitrechner, Monitor und je
     * Klasse Limitzahlen, Startgeld und Zulassung. Startgeld und Limitzahl je Klasse nur, wenn das Büro in W1 Schritt 7
     * den Vorschlag (Wert der ersten Klasse) nicht geändert hat.
     */
    public void anwenden(Turnier t, Turniervorlage v, Long vorjahr) {
        if (vorjahr != null) {
            if (!turniere.existsById(vorjahr)) throw new IllegalArgumentException("Das Turnier des Vorjahres gibt es nicht mehr.");
            t.setVorjahrId(vorjahr);
        }
        if (v == null) return;
        if (v.aushangfrist() != null) t.setAushangfrist(v.aushangfrist());
        t.setEroeffnung(v.eroeffnungMindestens(), v.eroeffnungMindestensJugend());
        t.setLimitPlanung(v.limitScheiben(), v.limitJeScheibe());
        if (v.monitorTempo() != null) {
            t.setMonitor(t.getMonitorAnsicht(), t.getMonitorMeldung(), v.monitorTempo(), Boolean.TRUE.equals(v.monitorNaechste()));
        }
        if (v.klassen() == null || v.klassen().isEmpty()) return;
        Turniervorlage.KlasseVorlage erste = v.klassen().get(0);
        for (Turniervorlage.KlasseVorlage kv : v.klassen()) {
            var k = t.klasse(new Klassenkennung(kv.bogenklasse(), kv.altersgruppe(), kv.geschlecht()));
            if (k.isEmpty()) continue;
            Klasse x = k.get();
            if (gleich(x.getStartgeld(), erste.startgeld())) x.setStartgeld(kv.startgeld());
            if (Objects.equals(x.getQualiRinge(), erste.qualiRinge())) x.setQualiRinge(kv.qualiRinge());
            if (Objects.equals(x.getQualiAnzahl(), erste.qualiAnzahl())) x.setQualiAnzahl(kv.qualiAnzahl());
            x.setLimitScheiben(kv.limitScheiben());
            if (kv.pflock() != null && x.pflockWaehlbar()) x.setPflockFestgelegt(kv.pflock());
            x.setZulassungRinge(kv.zulassungRinge());
            x.setWeitermeldungAls(kv.weitermeldungAls());
        }
    }

    /** Angaben der Ausschreibung aus der Vorlage, erst nach dem Speichern des Turniers (11 L3 Punkt 8). */
    public void ausschreibungAnwenden(Turnier gespeichert, Turniervorlage v) {
        if (v != null && v.ausschreibung() != null) {
            ausschreibung.ablegen(gespeichert.getId(), v.ausschreibung().ohneMeldeschluss());
        }
    }

    private static boolean gleich(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    // ------------------------------------------------------------------ Hilfen

    private record Gespeichert(String name, Turniervorlage vorlage, Long turnierId) {
    }

    private Gespeichert quelle(String quelle) {
        if (quelle == null || !quelle.contains(":")) throw new IllegalArgumentException("Welche Vorlage soll es sein?");
        String art = quelle.substring(0, quelle.indexOf(':'));
        long id;
        try {
            id = Long.parseLong(quelle.substring(quelle.indexOf(':') + 1));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Welche Vorlage soll es sein?");
        }
        return switch (art) {
            case "vorlage" -> vorlage(id);
            case "turnier" -> {
                Turnier t = turnier(id);
                yield new Gespeichert(t.getName(), ausTurnier(id, t.getName()), id);
            }
            default -> throw new IllegalArgumentException("Welche Vorlage soll es sein?");
        };
    }

    private Gespeichert vorlage(long id) {
        List<Gespeichert> l = jdbc.query("SELECT name, inhalt, turnier_id FROM vorlage WHERE id = ?",
                (rs, i) -> new Gespeichert(rs.getString("name"), lies(rs.getString("inhalt")).mitName(rs.getString("name")),
                        rs.getObject("turnier_id") == null ? null : rs.getLong("turnier_id")), id);
        if (l.isEmpty()) throw new IllegalArgumentException("Diese Vorlage gibt es nicht mehr.");
        return l.get(0);
    }

    private Turniervorlage lies(String inhalt) {
        try {
            return json.readValue(inhalt, Turniervorlage.class);
        } catch (tools.jackson.core.JacksonException e) {
            throw new IllegalStateException("Gespeicherte Vorlage ist nicht lesbar", e);
        }
    }

    private String schreibe(Turniervorlage v) {
        try {
            return json.writerWithDefaultPrettyPrinter().writeValueAsString(v);
        } catch (tools.jackson.core.JacksonException e) {
            throw new IllegalStateException("Vorlage lässt sich nicht schreiben", e);
        }
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
