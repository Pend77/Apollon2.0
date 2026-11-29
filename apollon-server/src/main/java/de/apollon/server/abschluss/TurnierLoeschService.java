package de.apollon.server.abschluss;

import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Löscht ein abgeschlossenes Turnier mit allen Teilnahmen, Ergebnissen, Mannschaften und Finals.
 * Schützenstamm und Vereine bleiben erhalten, sie gehören keinem Turnier.
 * Gelöscht wird in fester Reihenfolge, weil nicht jede Fremdschlüssel-Beziehung kaskadiert.
 */
@Service
@Transactional
public class TurnierLoeschService {

    private final TurnierRepository turniere;
    private final JdbcTemplate jdbc;
    private final EntityManager em;

    public TurnierLoeschService(TurnierRepository turniere, JdbcTemplate jdbc, EntityManager em) {
        this.turniere = turniere;
        this.jdbc = jdbc;
        this.em = em;
    }

    public void loeschen(long turnierId) {
        Turnier t = turniere.findById(turnierId).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
        if (!t.isAbgeschlossen()) {
            throw new IllegalArgumentException("Nur abgeschlossene Turniere lassen sich löschen. Vorher in der Station Abschluss abschließen.");
        }
        em.flush();
        em.clear();
        String teilnehmer = "SELECT id FROM teilnehmer WHERE turnier_id = ?";
        jdbc.update("DELETE FROM ergebnis_protokoll WHERE ergebnis_id IN (SELECT id FROM ergebnis WHERE teilnehmer_id IN (" + teilnehmer + "))", turnierId);
        jdbc.update("DELETE FROM ergebnis WHERE teilnehmer_id IN (" + teilnehmer + ")", turnierId);
        jdbc.update("DELETE FROM finalmatch WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM auslosung WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM mannschaft_mitglied WHERE mannschaft_id IN (SELECT id FROM mannschaft WHERE turnier_id = ?)", turnierId);
        jdbc.update("DELETE FROM mannschaft WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM vereinsmannschaft_regel WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM teilnehmer WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM klasse WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM durchgang WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM turnier WHERE id = ?", turnierId);
    }
}
