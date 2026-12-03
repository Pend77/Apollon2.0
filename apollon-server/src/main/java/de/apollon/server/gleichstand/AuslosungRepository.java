package de.apollon.server.gleichstand;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuslosungRepository extends JpaRepository<Auslosung, Long> {

    List<Auslosung> findByKlasseIdAndWettbewerbOrderByAusgelostAm(long klasseId, de.apollon.domain.finale.Wettbewerb wettbewerb);

    default List<Auslosung> findByKlasseIdOrderByAusgelostAm(long klasseId) {
        return findByKlasseIdAndWettbewerbOrderByAusgelostAm(klasseId, de.apollon.domain.finale.Wettbewerb.EINZEL);
    }
}
