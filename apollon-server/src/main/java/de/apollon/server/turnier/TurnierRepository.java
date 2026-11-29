package de.apollon.server.turnier;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TurnierRepository extends JpaRepository<Turnier, Long> {

    List<Turnier> findAllByOrderByDatumDesc();

    Optional<Turnier> findFirstByMeisterschaftTrueOrderByErstelltAmDesc();
}
