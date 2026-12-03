package de.apollon.server.stamm;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface HoehermeldungRepository extends JpaRepository<Hoehermeldung, Long> {

    Optional<Hoehermeldung> findBySchuetzeIdAndSportjahr(long schuetzeId, int sportjahr);
}
