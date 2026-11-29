package de.apollon.server.teilnehmer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MannschaftRepository extends JpaRepository<Mannschaft, Long> {

    @Query("select distinct m from Mannschaft m left join fetch m.mitglieder where m.turnier.id = :turnier order by m.name")
    List<Mannschaft> alleImTurnier(@Param("turnier") long turnierId);

    Optional<Mannschaft> findByIdAndTurnierId(long id, long turnierId);

    @Query("select m from Mannschaft m join m.mitglieder t where t.id = :teilnehmer")
    List<Mannschaft> mitMitglied(@Param("teilnehmer") long teilnehmerId);
}
