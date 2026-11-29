package de.apollon.server.gleichstand;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuslosungRepository extends JpaRepository<Auslosung, Long> {

    List<Auslosung> findByKlasseIdOrderByAusgelostAm(long klasseId);
}
