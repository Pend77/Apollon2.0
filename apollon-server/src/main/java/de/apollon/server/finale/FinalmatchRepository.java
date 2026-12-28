package de.apollon.server.finale;

import de.apollon.domain.finale.Wettbewerb;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FinalmatchRepository extends JpaRepository<Finalmatch, Long> {

    @Query("select m from Finalmatch m where m.klasse.id = :klasse and m.wettbewerb = :wettbewerb order by m.runde, m.nummer")
    List<Finalmatch> derKlasse(@Param("klasse") long klasseId, @Param("wettbewerb") Wettbewerb wettbewerb);

    /** Matches des Einzelfinales einer Klasse. */
    default List<Finalmatch> derKlasse(long klasseId) {
        return derKlasse(klasseId, Wettbewerb.EINZEL);
    }

    @Query("select m from Finalmatch m where m.turnier.id = :turnier order by m.klasse.nummer, m.runde, m.nummer")
    List<Finalmatch> imTurnier(@Param("turnier") long turnierId);

    /** Turniere mit Finalbaum, die nicht abgeschlossen sind. */
    @Query("select distinct m.turnier.id from Finalmatch m where m.turnier.abgeschlossen = false")
    List<Long> offeneTurniere();

    Optional<Finalmatch> findByIdAndTurnierId(long id, long turnierId);

    default boolean begonnen(long klasseId) {
        return begonnen(klasseId, Wettbewerb.EINZEL);
    }

    default boolean begonnen(long klasseId, Wettbewerb wettbewerb) {
        return derKlasse(klasseId, wettbewerb).stream().anyMatch(Finalmatch::begonnen);
    }
}
