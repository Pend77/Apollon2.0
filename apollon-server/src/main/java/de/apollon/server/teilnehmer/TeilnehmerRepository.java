package de.apollon.server.teilnehmer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TeilnehmerRepository extends JpaRepository<Teilnehmer, Long> {

    @Query("""
            select t from Teilnehmer t join fetch t.schuetze s left join fetch s.verein join fetch t.klasse k
            where t.turnier.id = :turnier
            order by t.durchgang, t.scheibe nulls last, t.position, s.nachname, s.vorname
            """)
    List<Teilnehmer> alleImTurnier(@Param("turnier") long turnierId);

    Optional<Teilnehmer> findByIdAndTurnierId(long id, long turnierId);

    List<Teilnehmer> findBySchuetzeId(long schuetzeId);

    long countByTurnierId(long turnierId);

    long countByKlasseId(long klasseId);
}
