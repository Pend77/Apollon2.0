package de.apollon.server.protokoll;

import org.springframework.data.repository.Repository;

import java.util.List;

/**
 * Nur Anlegen und Lesen. Bewusst kein JpaRepository, damit es keine Methode zum Ändern oder Löschen gibt.
 * Gelöscht wird nur mit dem ganzen Turnier, nach der Sicherung als PDF ({@code TurnierLoeschService}).
 */
public interface AenderungRepository extends Repository<Aenderung, Long> {

    Aenderung save(Aenderung a);

    List<Aenderung> findByTurnierIdOrderByIdAsc(long turnierId);
}
