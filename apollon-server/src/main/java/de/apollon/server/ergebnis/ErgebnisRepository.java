package de.apollon.server.ergebnis;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ErgebnisRepository extends JpaRepository<Ergebnis, Long> {

    @Query("select e from Ergebnis e join fetch e.teilnehmer t where t.turnier.id = :turnier")
    List<Ergebnis> imTurnier(@Param("turnier") long turnierId);

    @Query("select count(e) from Ergebnis e where e.teilnehmer.turnier.id = :turnier")
    long anzahlImTurnier(@Param("turnier") long turnierId);

    /** Auch ein Zwischenstand vom Tablet zählt. */
    long countByTeilnehmerId(long teilnehmerId);

    @Modifying
    @Query("delete from Ergebnis e where e.teilnehmer.id in (select t.id from Teilnehmer t where t.turnier.id = :turnier and t.durchgang = :durchgang)")
    int loescheDurchgang(@Param("turnier") long turnierId, @Param("durchgang") int durchgang);

    @Modifying
    @Query("delete from Ergebnis e where e.teilnehmer.id = :teilnehmer")
    int loescheVonTeilnehmer(@Param("teilnehmer") long teilnehmerId);
}
