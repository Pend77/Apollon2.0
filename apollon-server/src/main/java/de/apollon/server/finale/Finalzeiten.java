package de.apollon.server.finale;

import de.apollon.domain.finale.Finalbaum;
import de.apollon.domain.finale.Wettbewerb;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Geplante Uhrzeit je Finalrunde (13 B5). Sie steht auf dem Finalzettel und im Finalbaum und steuert nichts. Gespeichert
 * wird sie je Größe der Runde ({@link Finalbaum#feld}), so bleibt sie erhalten, wenn der Finalbaum neu entsteht.
 */
@Repository
public class Finalzeiten {

    private final JdbcTemplate jdbc;

    public Finalzeiten(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Uhrzeit je {@link Finalbaum#feld}. */
    Map<Integer, LocalTime> lese(long klasseId, Wettbewerb w) {
        Map<Integer, LocalTime> out = new HashMap<>();
        jdbc.query("SELECT feld, uhrzeit FROM finalzeit WHERE klasse_id = ? AND wettbewerb = ?",
                rs -> { out.put(rs.getInt(1), rs.getObject(2, LocalTime.class)); }, klasseId, w.name());
        return out;
    }

    /** @param uhrzeit null = keine Angabe */
    void setze(long klasseId, Wettbewerb w, int feld, LocalTime uhrzeit) {
        jdbc.update("DELETE FROM finalzeit WHERE klasse_id = ? AND wettbewerb = ? AND feld = ?", klasseId, w.name(), feld);
        if (uhrzeit != null) {
            jdbc.update("INSERT INTO finalzeit (klasse_id, wettbewerb, feld, uhrzeit) VALUES (?, ?, ?, ?)", klasseId, w.name(), feld,
                    uhrzeit.withSecond(0).withNano(0));
        }
    }
}
