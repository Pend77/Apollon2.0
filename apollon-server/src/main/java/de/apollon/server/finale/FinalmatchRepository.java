package de.apollon.server.finale;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FinalmatchRepository extends JpaRepository<Finalmatch, Long> {

    @Query("select m from Finalmatch m where m.klasse.id = :klasse order by m.runde, m.nummer")
    List<Finalmatch> derKlasse(@Param("klasse") long klasseId);

    @Query("select m from Finalmatch m where m.turnier.id = :turnier order by m.klasse.nummer, m.runde, m.nummer")
    List<Finalmatch> imTurnier(@Param("turnier") long turnierId);

    Optional<Finalmatch> findByIdAndTurnierId(long id, long turnierId);

    default boolean begonnen(long klasseId) {
        return derKlasse(klasseId).stream().anyMatch(Finalmatch::begonnen);
    }
}
