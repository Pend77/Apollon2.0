package de.apollon.server.ergebnis;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ErgebnisProtokollRepository extends JpaRepository<ErgebnisProtokoll, Long> {

    List<ErgebnisProtokoll> findByErgebnisIdInOrderByGeaendertAmDesc(List<Long> ergebnisIds);
}
