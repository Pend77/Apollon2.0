package de.apollon.server.stamm;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VereinRepository extends JpaRepository<Verein, Long> {

    Optional<Verein> findFirstByNameIgnoreCase(String name);

    List<Verein> findTop20ByNameContainingIgnoreCaseOrderByName(String teil);
}
