package de.apollon.server.protokoll;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AushangRepository extends JpaRepository<Aushang, Long> {

    List<Aushang> findByTurnierIdOrderByZeitpunkt(long turnierId);
}
