package de.apollon.server.finale;

import de.apollon.server.finale.Finalmatch.Quelle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FinalpfeilRepository extends JpaRepository<Finalpfeil, Long> {

    @Query("select p from Finalpfeil p where p.match.id = :match and p.quelle = :quelle order by p.seite, p.satz, p.pfeil")
    List<Finalpfeil> vom(@Param("match") long matchId, @Param("quelle") Quelle quelle);

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("delete from Finalpfeil p where p.match.id = :match and p.quelle = :quelle")
    void loesche(@Param("match") long matchId, @Param("quelle") Quelle quelle);

    @Modifying(flushAutomatically = true)
    @Query("delete from Finalpfeil p where p.match.id = :match")
    void loescheAlle(@Param("match") long matchId);
}
