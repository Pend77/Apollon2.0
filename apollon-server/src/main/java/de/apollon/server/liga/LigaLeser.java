package de.apollon.server.liga;

import de.apollon.domain.liga.Aufstellung;
import de.apollon.domain.liga.Ausschreibung;
import de.apollon.domain.liga.Ligamatch;
import de.apollon.domain.liga.Ligamatch.Grund;
import de.apollon.domain.liga.Ligamatch.Wertung;
import de.apollon.domain.liga.Ligaregel;
import de.apollon.domain.liga.Ligatabelle;
import de.apollon.domain.liga.Startnummern;
import de.apollon.domain.model.Bogenart;
import de.apollon.server.liga.LigaDaten.Abschluss;
import de.apollon.server.liga.LigaDaten.Begegnung;
import de.apollon.server.liga.LigaDaten.Kopf;
import de.apollon.server.liga.LigaDaten.Mannschaft;
import de.apollon.server.liga.LigaDaten.Meldung;
import de.apollon.server.liga.LigaDaten.Satz;
import de.apollon.server.liga.LigaDaten.Seite;
import de.apollon.server.liga.LigaDaten.Status;
import de.apollon.server.liga.LigaDaten.Tag;
import de.apollon.server.liga.LigaDaten.Zeile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Liest eine Liga aus der Datenbank und rechnet Stände und Tabelle mit dem Fachkern. */
@Component
class LigaLeser {

    /** Alles zu einer Liga, einmal gelesen. */
    record Stand(Kopf kopf, List<Mannschaft> mannschaften, List<Tag> tage, List<Begegnung> begegnungen, Map<Long, Integer> abzuege) {

        Mannschaft mannschaft(long id) {
            return mannschaften.stream().filter(m -> m.id() == id).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Diese Mannschaft gibt es in der Liga nicht."));
        }

        Tag tag(int nummer) {
            return tage.stream().filter(t -> t.nummer() == nummer).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Diesen Wettkampftag gibt es nicht."));
        }

        List<Begegnung> amTag(int nummer) {
            return begegnungen.stream().filter(b -> b.tag() == nummer).toList();
        }

        Begegnung begegnung(long id) {
            return begegnungen.stream().filter(b -> b.id() == id).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Dieses Match gibt es nicht."));
        }

        /** Tabelle nach allen beendeten Matches bis zu diesem Wettkampftag. */
        List<Ligatabelle.Zeile> rechne(int bisTag) {
            return Ligatabelle.berechne(fuerTabelle(bisTag), begegnungen.stream()
                    .filter(b -> b.tag() <= bisTag && b.a() != null && b.b() != null)
                    .map(b -> new Ligatabelle.Begegnung(b.tag(), b.a().id(), b.b().id(), b.stand())).toList(), kopf.ausschreibung(), tage.size());
        }

        private List<Ligatabelle.Mannschaft> fuerTabelle(int bisTag) {
            return mannschaften.stream().map(m -> new Ligatabelle.Mannschaft(m.id(), m.setzplatz(),
                    bisTag == 0 ? 0 : abzuege.getOrDefault(m.id(), 0), bisTag == 0 ? null : m.stechen(), m.gestrichen() != null)).toList();
        }

        /**
         * @param letzterTag nur nach dem letzten Wettkampftag wird gestochen (DSB 2.3 d)
         */
        List<Zeile> tabelle(int bisTag) {
            boolean letzterFertig = !tage.isEmpty() && bisTag >= tage.size() && tage.stream().allMatch(Tag::fertig);
            return rechne(bisTag).stream().map(z -> {
                Mannschaft m = mannschaft(z.id());
                return new Zeile(z.platz(), z.id(), m.name(), z.matches(), z.matchpunkte(), z.gegenMatchpunkte(), z.satzpunkte(),
                        z.gegenSatzpunkte(), z.differenz(), z.gleich() && letzterFertig && z.matches() > 0, m.gestrichen());
            }).toList();
        }

        boolean vorlaeufig(int bisTag) {
            return begegnungen.stream().anyMatch(b -> b.tag() <= bisTag && b.status() == Status.VORLAEUFIG);
        }

        /** Der Wettkampftag, an dem gerade geschossen wird: der erste mit Spielplan und offenen Matches. */
        Tag laufend() {
            return tage.stream().filter(t -> t.gesetzt() && !t.fertig()).findFirst().orElse(null);
        }

        /** Das erste Match eines Tages, das noch nicht alle zu Ende geschossen haben. */
        Integer aktuellesMatch(int tag) {
            return amTag(tag).stream().filter(b -> b.status() == Status.OFFEN || b.status() == Status.LAEUFT)
                    .map(Begegnung::match).min(Integer::compare).orElse(null);
        }
    }

    private final JdbcTemplate jdbc;

    LigaLeser(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    static String saisonText(int saison) {
        return saison + "/" + String.format("%02d", (saison + 1) % 100);
    }

    static String bogen(String schluessel) {
        for (Bogenart b : Bogenart.values()) if (b.name().equals(schluessel)) return b.bezeichnung();
        return schluessel;
    }

    List<Long> alle() {
        return jdbc.queryForList("SELECT id FROM liga ORDER BY saison DESC, name, id", Long.class);
    }

    Stand lies(long id) {
        List<Mannschaft> ohneMeldungen = jdbc.query("SELECT m.*, v.name AS verein FROM liga_mannschaft m LEFT JOIN verein v ON v.id = m.verein_id "
                + "WHERE m.liga_id = ? ORDER BY m.setzplatz, m.id", (rs, i) -> new Mannschaft(rs.getLong("id"), rs.getString("name"),
                rs.getObject("verein_id", Long.class), rs.getString("verein"), rs.getInt("setzplatz"), rs.getInt("nummer"), rs.getObject("stechen", Integer.class),
                rs.getString("gestrichen_grund"), 0, false, List.of()), id);
        Map<Long, Mannschaft> nachId = ohneMeldungen.stream().collect(Collectors.toMap(Mannschaft::id, m -> m));
        Map<Long, Map<Integer, Integer>> plaetze = new HashMap<>();
        Map<Long, Integer> abzuege = new HashMap<>();
        jdbc.query("SELECT s.*, t.nummer FROM liga_setzplatz s JOIN liga_tag t ON t.id = s.tag_id WHERE t.liga_id = ?", rs -> {
            plaetze.computeIfAbsent(rs.getLong("mannschaft_id"), k -> new HashMap<>()).put(rs.getInt("nummer"), rs.getInt("platz"));
            abzuege.merge(rs.getLong("mannschaft_id"), rs.getInt("abzug"), Integer::sum);
        }, id);

        Map<Long, List<Satz>> zettel = saetze(id, "ZETTEL");
        Map<Long, List<Satz>> tablet = saetze(id, "TABLET");
        List<Begegnung> begegnungen = jdbc.query("SELECT b.*, t.nummer FROM liga_begegnung b JOIN liga_tag t ON t.id = b.tag_id "
                + "WHERE t.liga_id = ? ORDER BY t.nummer, b.match_nr, b.scheibe", (rs, i) -> {
            int tag = rs.getInt("nummer");
            Seite a = seite(rs, "mannschaft_a", tag, nachId, plaetze);
            Seite b = seite(rs, "mannschaft_b", tag, nachId, plaetze);
            long bid = rs.getLong("id");
            boolean amtlich = rs.getBoolean("amtlich");
            Wertung w = Wertung.valueOf(rs.getString("wertung"));
            // Kampflos zählt nur, was das Büro für die angetretene Mannschaft eingetragen hat
            List<Satz> s = zettel.getOrDefault(bid, amtlich || w != Wertung.GESCHOSSEN ? List.of() : tablet.getOrDefault(bid, List.of()));
            Ligamatch.Stand stand = Ligamatch.werte(w, s.stream().map(Satz::gewertet).toList());
            List<String> jeSatz = new ArrayList<>();
            for (int n = 1; n <= s.size() && w == Wertung.GESCHOSSEN; n++) {
                Ligamatch.Stand z = Ligamatch.werte(w, s.subList(0, n).stream().map(Satz::gewertet).toList());
                jeSatz.add(z.satzpunkteA() + " : " + z.satzpunkteB());
            }
            Status status;
            if (a == null || b == null) status = Status.SPIELFREI;
            else if (nachId.get(a.id()).gestrichen() != null || nachId.get(b.id()).gestrichen() != null) status = Status.GESTRICHEN;
            else if (amtlich) status = Status.AMTLICH;
            else if (stand.fertig()) status = Status.VORLAEUFIG;
            else status = s.isEmpty() ? Status.OFFEN : Status.LAEUFT;
            String g = rs.getString("grund");
            return new Begegnung(bid, tag, rs.getInt("match_nr"), rs.getInt("scheibe"), a, b, w, g == null ? null : Grund.valueOf(g), s, stand,
                    jeSatz, status, rs.getLong("version"));
        }, id);

        List<Tag> tage = jdbc.query("SELECT * FROM liga_tag WHERE liga_id = ? ORDER BY nummer", (rs, i) -> {
            int n = rs.getInt("nummer");
            List<Begegnung> hier = begegnungen.stream().filter(b -> b.tag() == n && b.status() != Status.SPIELFREI && b.status() != Status.GESTRICHEN).toList();
            int amtlich = (int) hier.stream().filter(b -> b.status() == Status.AMTLICH).count();
            boolean gesetzt = begegnungen.stream().anyMatch(b -> b.tag() == n);
            return new Tag(n, rs.getObject("datum", LocalDate.class), rs.getString("ort"), rs.getString("ausrichter"), gesetzt, hier.size(), amtlich,
                    gesetzt && amtlich == hier.size());
        }, id);

        Kopf kopf = jdbc.query("SELECT * FROM liga WHERE id = ?", (rs, i) -> {
            String ab = rs.getString("abschluss");
            Integer laeuft = tage.stream().filter(t -> t.gesetzt() && !t.fertig()).map(Tag::nummer).findFirst().orElse(null);
            LocalDate naechstes = tage.stream().filter(t -> !t.fertig()).map(Tag::datum).filter(Objects::nonNull).findFirst().orElse(null);
            return new Kopf(id, rs.getString("name"), rs.getInt("saison"), saisonText(rs.getInt("saison")), rs.getString("stufe"),
                    Ausschreibung.valueOf(rs.getString("ausschreibung")), Startnummern.valueOf(rs.getString("startnummern")),
                    rs.getString("bogenklasse"), bogen(rs.getString("bogenklasse")), Ligamatch.pfeilwerte(rs.getString("bogenklasse")), ab == null ? null : Abschluss.valueOf(ab), tage.size(),
                    (int) tage.stream().filter(Tag::fertig).count(), laeuft, naechstes);
        }, id).stream().findFirst().orElseThrow(() -> new IllegalArgumentException("Diese Liga gibt es nicht."));

        Map<Long, List<Meldung>> meldungen = meldungen(kopf);
        List<Mannschaft> mannschaften = ohneMeldungen.stream().map(m -> {
            int ausfaelle = (int) begegnungen.stream().filter(b -> b.grund() == Grund.NICHT_ANGETRETEN && verliert(b, m.id())).map(Begegnung::tag).distinct().count();
            return new Mannschaft(m.id(), m.name(), m.vereinId(), m.verein(), m.setzplatz(), m.nummer(), m.stechen(), m.gestrichen(), ausfaelle,
                    m.gestrichen() == null && ausfaelle > Ligaregel.NICHT_ANGETRETEN_ERLAUBT, meldungen.getOrDefault(m.id(), List.of()));
        }).toList();
        return new Stand(kopf, mannschaften, tage, begegnungen, abzuege);
    }

    static boolean verliert(Begegnung b, long mannschaft) {
        boolean a = b.a() != null && b.a().id() == mannschaft;
        boolean istB = b.b() != null && b.b().id() == mannschaft;
        return b.wertung() == Wertung.BEIDE_VERLIEREN ? a || istB : (b.wertung() == Wertung.A_VERLIERT && a) || (b.wertung() == Wertung.B_VERLIERT && istB);
    }

    private static Seite seite(ResultSet rs, String spalte, int tag, Map<Long, Mannschaft> nachId, Map<Long, Map<Integer, Integer>> plaetze) throws SQLException {
        Long id = rs.getObject(spalte, Long.class);
        return id == null ? null : new Seite(id, nachId.get(id).name(), plaetze.getOrDefault(id, Map.of()).getOrDefault(tag, 0));
    }

    private static List<String> pfeile(String s) {
        return s == null || s.isEmpty() ? null : List.of(s.split(","));
    }

    private Map<Long, List<Satz>> saetze(long ligaId, String quelle) {
        Map<Long, List<Satz>> out = new HashMap<>();
        jdbc.query("SELECT s.* FROM liga_satz s JOIN liga_begegnung b ON b.id = s.begegnung_id JOIN liga_tag t ON t.id = b.tag_id "
                + "WHERE t.liga_id = ? AND s.quelle = ? ORDER BY s.begegnung_id, s.satz", rs -> {
            out.computeIfAbsent(rs.getLong("begegnung_id"), k -> new ArrayList<>()).add(new Satz(rs.getInt("ringe_a"), rs.getInt("ringe_b"),
                    rs.getInt("abzug_a"), rs.getInt("abzug_b"), pfeile(rs.getString("pfeile_a")), pfeile(rs.getString("pfeile_b"))));
        }, ligaId, quelle);
        return out;
    }

    List<Satz> tablet(long ligaId, long begegnungId) {
        return saetze(ligaId, "TABLET").getOrDefault(begegnungId, List.of());
    }

    /** Meldungen in der Aufstellung eines Matches, für beide Mannschaften. */
    List<Long> aufstellung(long begegnungId) {
        return jdbc.queryForList("SELECT a.meldung_id FROM liga_aufstellung a JOIN liga_meldung m ON m.id = a.meldung_id "
                + "WHERE a.begegnung_id = ? ORDER BY m.startnummer", Long.class, begegnungId);
    }

    /** Wer in anderen Matches dieses Wettkampftages geschossen hat. */
    java.util.Set<Long> andereMatches(Begegnung b, long ligaId) {
        return new java.util.HashSet<>(jdbc.queryForList("SELECT a.meldung_id FROM liga_aufstellung a JOIN liga_begegnung b ON b.id = a.begegnung_id "
                + "JOIN liga_tag t ON t.id = b.tag_id WHERE t.liga_id = ? AND t.nummer = ? AND b.id <> ?", Long.class, ligaId, b.tag(), b.id()));
    }

    /** Einsätze der Schützen eines Matches in anderen Ligen derselben Saison und Bogenart (RSB-A 3.7), nach Schütze. */
    Map<Long, List<Aufstellung.Einsatz>> andereLigen(Kopf kopf, long begegnungId) {
        Map<Long, List<Aufstellung.Einsatz>> out = new HashMap<>();
        jdbc.query("SELECT DISTINCT e.schuetze_id, l.id, l.name, l.stufe, t.nummer, t.datum FROM liga_aufstellung a JOIN liga_meldung e ON e.id = a.meldung_id "
                + "JOIN liga_begegnung b ON b.id = a.begegnung_id JOIN liga_tag t ON t.id = b.tag_id JOIN liga l ON l.id = t.liga_id "
                + "WHERE l.id <> ? AND l.saison = ? AND l.bogenklasse = ? AND e.schuetze_id IN (SELECT m.schuetze_id FROM liga_aufstellung x "
                + "JOIN liga_meldung m ON m.id = x.meldung_id WHERE x.begegnung_id = ?) ORDER BY t.nummer, l.name", rs -> {
            out.computeIfAbsent(rs.getLong("schuetze_id"), k -> new ArrayList<>())
                    .add(new Aufstellung.Einsatz(rs.getString("name"), rs.getString("stufe"), rs.getInt("nummer"), rs.getObject("datum", LocalDate.class)));
        }, kopf.id(), kopf.saison(), kopf.bogenklasse(), begegnungId);
        return out;
    }

    private Map<Long, List<Meldung>> meldungen(Kopf kopf) {
        // Wer in derselben Saison und Bogenart für einen anderen Verein gemeldet ist (RSB 3.4)
        Map<Long, String> anderswo = new HashMap<>();
        jdbc.query("SELECT e.id, am.name FROM liga_meldung e JOIN liga_mannschaft em ON em.id = e.mannschaft_id "
                + "JOIN liga_meldung a ON a.schuetze_id = e.schuetze_id AND a.id <> e.id JOIN liga_mannschaft am ON am.id = a.mannschaft_id "
                + "JOIN liga al ON al.id = am.liga_id WHERE em.liga_id = ? AND al.saison = ? AND al.bogenklasse = ? "
                + "AND (am.verein_id IS NULL OR em.verein_id IS NULL OR am.verein_id <> em.verein_id)", rs -> {
            anderswo.put(rs.getLong(1), rs.getString(2));
        }, kopf.id(), kopf.saison(), kopf.bogenklasse());
        Map<Long, List<Meldung>> out = new HashMap<>();
        jdbc.query("SELECT e.*, s.vorname, s.nachname, EXISTS(SELECT 1 FROM liga_aufstellung a WHERE a.meldung_id = e.id) AS eingesetzt "
                + "FROM liga_meldung e JOIN schuetze s ON s.id = e.schuetze_id JOIN liga_mannschaft m ON m.id = e.mannschaft_id "
                + "WHERE m.liga_id = ? ORDER BY e.mannschaft_id, e.startnummer", rs -> {
            List<Meldung> liste = out.computeIfAbsent(rs.getLong("mannschaft_id"), k -> new ArrayList<>());
            LocalDate am = rs.getObject("gemeldet_am", LocalDate.class);
            long id = rs.getLong("id");
            liste.add(new Meldung(id, rs.getLong("schuetze_id"), rs.getInt("startnummer"), rs.getString("vorname"), rs.getString("nachname"),
                    rs.getBoolean("auslaender"), rs.getBoolean("gesperrt"), am, rs.getBoolean("eingesetzt"),
                    Aufstellung.pruefeMeldung(kopf.saison(), liste.size() + 1, am, anderswo.get(id))));
        }, kopf.id());
        return out;
    }
}
