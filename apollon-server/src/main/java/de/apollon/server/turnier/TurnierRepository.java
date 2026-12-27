package de.apollon.server.turnier;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TurnierRepository extends JpaRepository<Turnier, Long> {

    List<Turnier> findAllByOrderByDatumDesc();

    /** Die zweite Runde zu diesem Turnier (14 M20). */
    Optional<Turnier> findByErsteRundeId(long ersteRundeId);

    Optional<Turnier> findFirstByMeisterschaftTrueOrderByErstelltAmDesc();
}
