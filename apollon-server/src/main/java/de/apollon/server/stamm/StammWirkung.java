package de.apollon.server.stamm;

import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Eine Änderung am Stamm wirkt auf alle Turniere, die noch nicht festgehalten sind. Dort gilt sie wie eine Änderung am
 * Teilnehmer: Sie steht im Protokoll und braucht nach dem Aushang eine Begründung (07 A2, 14 M4).
 */
@Component
class StammWirkung {

    private final AenderungService protokoll;
    private final TurnierRepository turniere;
    private final JdbcTemplate jdbc;
    private final EntityManager em;

    StammWirkung(AenderungService protokoll, TurnierRepository turniere, JdbcTemplate jdbc, EntityManager em) {
        this.protokoll = protokoll;
        this.turniere = turniere;
        this.jdbc = jdbc;
        this.em = em;
    }

    List<Long> turniereMitVerein(long vereinId) {
        return jdbc.queryForList("SELECT DISTINCT t.turnier_id FROM teilnehmer t JOIN schuetze s ON s.id = t.schuetze_id "
                + "WHERE s.verein_id = ? AND t.fest_nachname IS NULL", Long.class, vereinId);
    }

    List<Long> turniereMitSchuetze(long schuetzeId) {
        return jdbc.queryForList("SELECT DISTINCT turnier_id FROM teilnehmer WHERE schuetze_id = ? AND fest_nachname IS NULL", Long.class, schuetzeId);
    }

    List<Turnier> alleTurniere() {
        return turniere.findAll();
    }

    /** Offene Änderungen in die Datenbank schreiben, bevor SQL direkt folgt. */
    void schreiben() {
        em.flush();
    }

    void mitProtokoll(List<Long> turnierIds, Runnable aenderung) {
        Map<Long, AenderungService.Bild> vorher = new LinkedHashMap<>();
        for (long id : turnierIds) vorher.put(id, protokoll.bild(id));
        aenderung.run();
        em.flush();
        // SQL am Hibernate-Stand vorbei: alles frisch lesen
        em.clear();
        vorher.forEach((id, bild) -> {
            Turnier t = turniere.findById(id).orElseThrow();
            protokoll.vergleiche(t, bild);
        });
        em.flush();
    }
}
