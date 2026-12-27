package de.apollon.server.stamm;

import de.apollon.server.protokoll.Aenderungskontext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** Protokoll der Änderungen an Schützen und Vereinen (14 M4 Punkt 7). Es gehört zu keinem Turnier. */
@Component
public class StammProtokoll {

    public enum Art { SCHUETZE, VEREIN }

    public record Eintrag(LocalDateTime zeitpunkt, String geraet, Art art, String betrifft, String feld, String alt, String neu) {
    }

    private final JdbcTemplate jdbc;

    StammProtokoll(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    void schreibe(Art art, long objektId, String betrifft, String feld, Object alt, Object neu) {
        String a = text(alt);
        String n = text(neu);
        if (Objects.equals(a, n)) return;
        jdbc.update("INSERT INTO stamm_aenderung (zeitpunkt, geraet, art, objekt_id, betrifft, feld, alt, neu) VALUES (?,?,?,?,?,?,?,?)",
                LocalDateTime.now(), Aenderungskontext.aktuell().geraet(), art.name(), objektId, betrifft, feld, a, n);
    }

    /** @param art null = alle */
    List<Eintrag> lies(Art art, Long objektId) {
        return jdbc.query("SELECT * FROM stamm_aenderung WHERE (? IS NULL OR art = ?) AND (? IS NULL OR objekt_id = ?) ORDER BY id DESC LIMIT 500",
                (rs, i) -> new Eintrag(rs.getTimestamp("zeitpunkt").toLocalDateTime(), rs.getString("geraet"),
                        Art.valueOf(rs.getString("art")), rs.getString("betrifft"), rs.getString("feld"), rs.getString("alt"), rs.getString("neu")),
                art == null ? null : art.name(), art == null ? null : art.name(), objektId, objektId);
    }

    /** Entfernt alles Persönliche aus den Einträgen eines gelöschten Schützen. Dass es sie gab, bleibt. */
    void leeren(long schuetzeId, String ersatz) {
        jdbc.update("UPDATE stamm_aenderung SET betrifft = ?, alt = NULL, neu = NULL WHERE art = 'SCHUETZE' AND objekt_id = ?", ersatz, schuetzeId);
    }

    private static String text(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o);
        return s.isBlank() ? null : s;
    }
}
