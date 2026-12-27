package de.apollon.server.stamm;

import de.apollon.server.protokoll.Aenderungskontext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** Protokoll der Änderungen an Schützen, Vereinen (14 M4 Punkt 7) und Rekorden (14 M23). Es gehört zu keinem Turnier. */
@Component
public class StammProtokoll {

    public enum Art { SCHUETZE, VEREIN, REKORD, LIGA }

    public record Eintrag(LocalDateTime zeitpunkt, String geraet, Art art, String betrifft, String feld, String alt, String neu, String grund) {
    }

    private final JdbcTemplate jdbc;

    StammProtokoll(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void schreibe(Art art, long objektId, String betrifft, String feld, Object alt, Object neu) {
        schreibe(art, objektId, betrifft, feld, alt, neu, null);
    }

    /** @param grund Begründung, z. B. zu einem amtlichen Match der Liga (14 M21) */
    public void schreibe(Art art, long objektId, String betrifft, String feld, Object alt, Object neu, String grund) {
        String a = text(alt);
        String n = text(neu);
        if (Objects.equals(a, n)) return;
        jdbc.update("INSERT INTO stamm_aenderung (zeitpunkt, geraet, art, objekt_id, betrifft, feld, alt, neu, grund) VALUES (?,?,?,?,?,?,?,?,?)",
                LocalDateTime.now(), Aenderungskontext.aktuell().geraet(), art.name(), objektId, betrifft, feld, a, n, text(grund));
    }

    /** @param art null = alle */
    public List<Eintrag> lies(Art art, Long objektId) {
        return jdbc.query("SELECT * FROM stamm_aenderung WHERE (? IS NULL OR art = ?) AND (? IS NULL OR objekt_id = ?) ORDER BY id DESC LIMIT 500",
                (rs, i) -> new Eintrag(rs.getTimestamp("zeitpunkt").toLocalDateTime(), rs.getString("geraet"),
                        Art.valueOf(rs.getString("art")), rs.getString("betrifft"), rs.getString("feld"), rs.getString("alt"), rs.getString("neu"), rs.getString("grund")),
                art == null ? null : art.name(), art == null ? null : art.name(), objektId, objektId);
    }

    /** Entfernt alles Persönliche aus den Einträgen eines gelöschten Schützen. Dass es sie gab, bleibt. */
    void leeren(long schuetzeId, String ersatz) {
        jdbc.update("UPDATE stamm_aenderung SET betrifft = ?, alt = NULL, neu = NULL WHERE art = 'SCHUETZE' AND objekt_id = ?", ersatz, schuetzeId);
    }

    /**
     * Ersetzt einen Namen in den Einträgen der Rekorde (DSGVO, 04 Nr. 67). Auch gelöschte Rekorde nennen dort noch ihren
     * Inhaber.
     *
     * @param rekordId nur dieser Rekord, null = alle
     */
    void nameInRekordenErsetzen(String name, String ersatz, Long rekordId) {
        jdbc.update("UPDATE stamm_aenderung SET alt = REPLACE(alt, ?, ?), neu = REPLACE(neu, ?, ?) WHERE art = 'REKORD' "
                + "AND (? IS NULL OR objekt_id = ?)", name, ersatz, name, ersatz, rekordId, rekordId);
    }

    /** Ersetzt einen Namen in den Einträgen der Ligen, er kann dort nur in einer Begründung oder im Grund einer Streichung stehen. */
    void nameInLigenErsetzen(String name, String ersatz) {
        jdbc.update("UPDATE stamm_aenderung SET alt = REPLACE(alt, ?, ?), neu = REPLACE(neu, ?, ?), grund = REPLACE(grund, ?, ?) WHERE art = 'LIGA'",
                name, ersatz, name, ersatz, name, ersatz);
    }

    private static String text(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o);
        return s.isBlank() ? null : s;
    }
}
