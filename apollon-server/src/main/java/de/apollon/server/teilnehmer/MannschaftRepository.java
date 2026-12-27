package de.apollon.server.teilnehmer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MannschaftRepository extends JpaRepository<Mannschaft, Long> {

    @Query("select distinct m from Mannschaft m left join fetch m.mitglieder where m.turnier.id = :turnier and m.art = de.apollon.server.teilnehmer.Mannschaft.Art.TEAM order by m.name")
    List<Mannschaft> alleImTurnier(@Param("turnier") long turnierId);

    /** In Wizard 6 gebildete Mixed-Teams (Frau und Mann). */
    @Query("select distinct m from Mannschaft m left join fetch m.mitglieder where m.turnier.id = :turnier and m.art = de.apollon.server.teilnehmer.Mannschaft.Art.MIXED order by m.name")
    List<Mannschaft> mixedImTurnier(@Param("turnier") long turnierId);

    /** Mixed Mannschaften des DFBV zu fünft (14 M19). */
    @Query("select distinct m from Mannschaft m left join fetch m.mitglieder where m.turnier.id = :turnier and m.art = de.apollon.server.teilnehmer.Mannschaft.Art.FUENFER order by m.name")
    List<Mannschaft> fuenferImTurnier(@Param("turnier") long turnierId);

    /** Jede Art, z. B. für das Änderungsprotokoll und den Abschluss. */
    @Query("select distinct m from Mannschaft m left join fetch m.mitglieder where m.turnier.id = :turnier order by m.art, m.name")
    List<Mannschaft> jedeArtImTurnier(@Param("turnier") long turnierId);

    Optional<Mannschaft> findByIdAndTurnierId(long id, long turnierId);

    @Query("select m from Mannschaft m join m.mitglieder t where t.id = :teilnehmer")
    List<Mannschaft> mitMitglied(@Param("teilnehmer") long teilnehmerId);
}
