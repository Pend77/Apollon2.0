package de.apollon.server.stamm;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SchuetzeRepository extends JpaRepository<Schuetze, Long> {

    /** Kandidaten, bei denen ein Wort in Vorname, Nachname oder Verein vorkommt. Zuletzt gestartete zuerst. */
    @Query("""
            select s from Schuetze s left join fetch s.verein v
            where s.ausgeblendet = false and s.geloescht = false and (lower(s.vorname) like lower(concat('%', :wort, '%'))
               or lower(s.nachname) like lower(concat('%', :wort, '%'))
               or lower(v.name) like lower(concat('%', :wort, '%')))
            order by s.zuletztAm desc nulls last, s.nachname, s.vorname
            """)
    List<Schuetze> kandidaten(@Param("wort") String wort, Pageable seite);

    List<Schuetze> findByNachnameIgnoreCase(String nachname);

    List<Schuetze> findByPassnummer(String passnummer);
}
