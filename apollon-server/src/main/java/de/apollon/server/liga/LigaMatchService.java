package de.apollon.server.liga;

import de.apollon.domain.liga.Aufstellung;
import de.apollon.domain.liga.Ligamatch;
import de.apollon.domain.liga.Ligamatch.Wertung;
import de.apollon.domain.protokoll.Begruendungspflicht;
import de.apollon.server.liga.LigaDaten.Begegnung;
import de.apollon.server.liga.LigaDaten.Mannschaft;
import de.apollon.server.liga.LigaDaten.Match;
import de.apollon.server.liga.LigaDaten.MatchAngabe;
import de.apollon.server.liga.LigaDaten.Meldung;
import de.apollon.server.liga.LigaDaten.Satz;
import de.apollon.server.liga.LigaDaten.Status;
import de.apollon.server.liga.LigaDaten.TabletAngabe;
import de.apollon.server.liga.LigaDaten.Tabletmatch;
import de.apollon.server.protokoll.Aenderungskontext;
import de.apollon.server.stamm.StammProtokoll;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ein Match der Liga erfassen. Das Tablet ist vorläufig, amtlich wird das Match mit dem Zettel im Büro, der wie bei den
 * Turnieren führt (07 D1). Danach nimmt das Tablet nichts mehr an.
 */
@Service
@Transactional
public class LigaMatchService {

    private final JdbcTemplate jdbc;
    private final LigaLeser leser;
    private final StammProtokoll protokoll;

    public LigaMatchService(JdbcTemplate jdbc, LigaLeser leser, StammProtokoll protokoll) {
        this.jdbc = jdbc;
        this.leser = leser;
        this.protokoll = protokoll;
    }

    @Transactional(readOnly = true)
    public Match lesen(long ligaId, long matchId) {
        LigaLeser.Stand s = leser.lies(ligaId);
        Begegnung b = s.begegnung(matchId);
        List<Meldung> a = b.a() == null ? List.of() : s.mannschaft(b.a().id()).meldungen();
        List<Meldung> c = b.b() == null ? List.of() : s.mannschaft(b.b().id()).meldungen();
        Set<Long> dabei = new HashSet<>(leser.aufstellung(matchId));
        List<Meldung> imA = a.stream().filter(m -> dabei.contains(m.id())).toList();
        List<Meldung> imB = c.stream().filter(m -> dabei.contains(m.id())).toList();
        Set<Long> andere = leser.andereMatches(b, ligaId);
        Long naechstes = s.amTag(b.tag()).stream().filter(x -> x.id() != matchId)
                .filter(x -> x.status() == Status.OFFEN || x.status() == Status.LAEUFT || x.status() == Status.VORLAEUFIG).map(Begegnung::id).findFirst().orElse(null);
        return new Match(b, leser.tablet(ligaId, matchId), a, c, ids(imA), ids(imB), pruefe(imA, a, andere), pruefe(imB, c, andere), naechstes);
    }

    private static List<Long> ids(List<Meldung> m) {
        return m.stream().map(Meldung::id).toList();
    }

    /** Ohne Aufstellung keine Hinweise, sie wird oft erst nach dem Match eingetragen. */
    private static List<String> pruefe(List<Meldung> imMatch, List<Meldung> liste, Set<Long> andere) {
        if (imMatch.isEmpty()) return List.of();
        Set<Long> eigene = liste.stream().map(Meldung::id).filter(andere::contains).collect(Collectors.toSet());
        return Aufstellung.pruefe(imMatch.stream().map(m -> new Aufstellung.Schuetze(m.id(), m.name(), m.auslaender(), m.gesperrt())).toList(), eigene);
    }

    /** Büro: Zettel, Aufstellung und Wertung. Ein amtliches Match ändert sich nur mit Begründung. */
    public Match speichern(long ligaId, long matchId, MatchAngabe a) {
        LigaLeser.Stand s = leser.lies(ligaId);
        LigaService.pruefeOffen(s);
        Begegnung b = s.begegnung(matchId);
        if (b.a() == null || b.b() == null) throw new IllegalArgumentException("Diese Mannschaft ist in diesem Match spielfrei.");
        if (b.status() == Status.GESTRICHEN) throw new IllegalArgumentException("Eine der Mannschaften ist gestrichen. Dieses Match zählt nicht.");
        Wertung w = a.wertung() == null ? Wertung.GESCHOSSEN : a.wertung();
        if (w != Wertung.GESCHOSSEN && a.grund() == null) throw new IllegalArgumentException("Warum verliert die Mannschaft das Match?");
        List<Satz> saetze = w == Wertung.GESCHOSSEN ? pruefeSaetze(a.saetze()) : List.of();
        Ligamatch.Stand stand = Ligamatch.werte(w, saetze.stream().map(Satz::gewertet).toList());
        if (a.amtlich() && !stand.fertig()) throw new IllegalArgumentException("Das Match ist noch nicht zu Ende. Es fehlen Sätze.");

        List<Long> vorherA = lesen(ligaId, matchId).aufstellungA();
        List<Long> vorherB = lesen(ligaId, matchId).aufstellungB();
        boolean aufstellungNeu = (a.aufstellungA() != null && !new HashSet<>(a.aufstellungA()).equals(new HashSet<>(vorherA)))
                || (a.aufstellungB() != null && !new HashSet<>(a.aufstellungB()).equals(new HashSet<>(vorherB)));
        boolean war = b.status() == Status.AMTLICH;
        String alt = text(b.wertung(), b.grund(), b.saetze(), b.stand());
        String neu = text(w, a.grund(), saetze, stand);
        if (war && (!alt.equals(neu) || !a.amtlich() || aufstellungNeu)) {
            Begruendungspflicht.verlange("Dieses Match ist schon amtlich.", Aenderungskontext.aktuell().grund());
        }
        erhoehe(matchId, a.version());
        jdbc.update("UPDATE liga_begegnung SET wertung = ?, grund = ?, amtlich = ? WHERE id = ?", w.name(), w == Wertung.GESCHOSSEN ? null : a.grund().name(), a.amtlich(), matchId);
        schreibeSaetze(matchId, "ZETTEL", saetze);
        aufstellung(matchId, s.mannschaft(b.a().id()), a.aufstellungA());
        aufstellung(matchId, s.mannschaft(b.b().id()), a.aufstellungB());
        jdbc.update("UPDATE schuetze SET zuletzt_am = (SELECT t.datum FROM liga_begegnung b JOIN liga_tag t ON t.id = b.tag_id WHERE b.id = ?) "
                + "WHERE id IN (SELECT m.schuetze_id FROM liga_aufstellung x JOIN liga_meldung m ON m.id = x.meldung_id WHERE x.begegnung_id = ?) "
                + "AND (zuletzt_am IS NULL OR zuletzt_am < (SELECT t.datum FROM liga_begegnung b JOIN liga_tag t ON t.id = b.tag_id WHERE b.id = ?))", matchId, matchId, matchId);

        String wo = b.tag() + ". Wettkampftag, Match " + b.match() + ", " + b.a().name() + " gegen " + b.b().name();
        String grund = Aenderungskontext.aktuell().grund();
        // Auch die Abweichung des Zettels vom Tablet steht im Protokoll
        if (war || (a.amtlich() && !b.saetze().isEmpty())) protokoll.schreibe(StammProtokoll.Art.LIGA, ligaId, wo, "Ergebnis", alt, neu, grund);
        if (war) {
            protokoll.schreibe(StammProtokoll.Art.LIGA, ligaId, wo, "Amtlich", "ja", a.amtlich() ? "ja" : "nein", grund);
            if (aufstellungNeu) {
                protokoll.schreibe(StammProtokoll.Art.LIGA, ligaId, wo, "Startnummern", nummern(s, vorherA, vorherB),
                        nummern(s, a.aufstellungA() == null ? vorherA : a.aufstellungA(), a.aufstellungB() == null ? vorherB : a.aufstellungB()), grund);
            }
        }
        return lesen(ligaId, matchId);
    }

    private static String nummern(LigaLeser.Stand s, List<Long> a, List<Long> b) {
        List<String> teile = new ArrayList<>();
        for (List<Long> seite : List.of(a, b)) {
            teile.add(s.mannschaften().stream().flatMap(m -> m.meldungen().stream()).filter(m -> seite.contains(m.id()))
                    .map(m -> String.valueOf(m.startnummer())).collect(Collectors.joining(", ")));
        }
        return String.join(" gegen ", teile);
    }

    private static String text(Wertung w, Ligamatch.Grund grund, List<Satz> saetze, Ligamatch.Stand stand) {
        String punkte = stand.satzpunkteA() + " : " + stand.satzpunkteB();
        if (w != Wertung.GESCHOSSEN) return punkte + " (" + (w == Wertung.BEIDE_VERLIEREN ? "beide " : "") + (grund == null ? "" : grund.bezeichnung()) + ")";
        return punkte + saetze.stream().map(s -> s.ringeA() + (s.abzugA() > 0 ? "-" + s.abzugA() : "") + ":" + s.ringeB() + (s.abzugB() > 0 ? "-" + s.abzugB() : ""))
                .collect(Collectors.joining(", ", " (", ")"));
    }

    private void aufstellung(long matchId, Mannschaft m, List<Long> neu) {
        if (neu == null) return;
        for (long x : neu) {
            if (m.meldungen().stream().noneMatch(y -> y.id() == x)) throw new IllegalArgumentException("Ein Schütze steht nicht auf der Meldeliste von " + m.name() + ".");
        }
        if (new HashSet<>(neu).size() != neu.size()) throw new IllegalArgumentException("Ein Schütze steht doppelt in der Aufstellung.");
        jdbc.update("DELETE FROM liga_aufstellung WHERE begegnung_id = ? AND meldung_id IN (SELECT id FROM liga_meldung WHERE mannschaft_id = ?)", matchId, m.id());
        for (long x : neu) jdbc.update("INSERT INTO liga_aufstellung (begegnung_id, meldung_id) VALUES (?,?)", matchId, x);
    }

    // ------------------------------------------------------------------ Tablet

    @Transactional(readOnly = true)
    public Tabletmatch tablet(long ligaId, long matchId) {
        Match m = lesen(ligaId, matchId);
        Begegnung b = m.begegnung();
        Set<Long> a = new HashSet<>(m.aufstellungA());
        Set<Long> c = new HashSet<>(m.aufstellungB());
        return new Tabletmatch(b, m.tablet(), m.meldelisteA().stream().filter(x -> a.contains(x.id())).map(Meldung::name).toList(),
                m.meldelisteB().stream().filter(x -> c.contains(x.id())).map(Meldung::name).toList(), sperre(ligaId, b));
    }

    private String sperre(long ligaId, Begegnung b) {
        if (leser.lies(ligaId).kopf().abschluss() != null) return "Die Saison ist abgeschlossen.";
        return switch (b.status()) {
            case SPIELFREI -> "In diesem Match ist die Mannschaft spielfrei.";
            case GESTRICHEN -> "Dieses Match zählt nicht mehr.";
            case AMTLICH -> "Der Zettel ist im Büro erfasst. Änderungen gehen nur noch dort.";
            default -> b.wertung() == Wertung.GESCHOSSEN ? null : "Dieses Match wird nicht geschossen.";
        };
    }

    public Tabletmatch tabletSpeichern(long ligaId, long matchId, TabletAngabe a) {
        Begegnung b = leser.lies(ligaId).begegnung(matchId);
        String sperre = sperre(ligaId, b);
        if (sperre != null) throw new IllegalArgumentException(sperre);
        List<Satz> saetze = pruefeSaetze(a.saetze());
        Ligamatch.werte(Wertung.GESCHOSSEN, saetze.stream().map(Satz::gewertet).toList());
        erhoehe(matchId, a.version());
        schreibeSaetze(matchId, "TABLET", saetze);
        // Hat das Büro schon Sätze eingetragen, aber noch nicht amtlich, gilt wieder der neueste Stand vom Tablet
        jdbc.update("DELETE FROM liga_satz WHERE begegnung_id = ? AND quelle = 'ZETTEL'", matchId);
        return tablet(ligaId, matchId);
    }

    // ------------------------------------------------------------------ Hilfen

    /** Sind Pfeile da, kommt die Summe aus ihnen. */
    private static List<Satz> pruefeSaetze(List<Satz> saetze) {
        List<Satz> out = new ArrayList<>();
        for (Satz s : saetze == null ? List.<Satz>of() : saetze) {
            List<String> a = s.pfeileA() == null || s.pfeileA().isEmpty() ? null : s.pfeileA();
            List<String> b = s.pfeileB() == null || s.pfeileB().isEmpty() ? null : s.pfeileB();
            out.add(new Satz(a == null ? s.ringeA() : Ligamatch.ringe(a), b == null ? s.ringeB() : Ligamatch.ringe(b), s.abzugA(), s.abzugB(), a, b));
        }
        return out;
    }

    private void erhoehe(long matchId, long version) {
        if (jdbc.update("UPDATE liga_begegnung SET version = version + 1 WHERE id = ? AND version = ?", matchId, version) == 0) {
            throw new ObjectOptimisticLockingFailureException("liga_begegnung", matchId);
        }
    }

    private void schreibeSaetze(long matchId, String quelle, List<Satz> saetze) {
        jdbc.update("DELETE FROM liga_satz WHERE begegnung_id = ? AND quelle = ?", matchId, quelle);
        for (int i = 0; i < saetze.size(); i++) {
            Satz s = saetze.get(i);
            jdbc.update("INSERT INTO liga_satz (begegnung_id, quelle, satz, ringe_a, ringe_b, abzug_a, abzug_b, pfeile_a, pfeile_b) VALUES (?,?,?,?,?,?,?,?,?)",
                    matchId, quelle, i + 1, s.ringeA(), s.ringeB(), s.abzugA(), s.abzugB(), text(s.pfeileA()), text(s.pfeileB()));
        }
    }

    private static String text(List<String> pfeile) {
        return pfeile == null ? null : pfeile.stream().map(p -> p.trim().toUpperCase(java.util.Locale.ROOT)).collect(Collectors.joining(","));
    }
}
