package de.apollon.server.finale;

import de.apollon.domain.finale.Matchstatus;
import de.apollon.domain.finale.Matchwertung;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.model.Nationen;
import de.apollon.server.finale.Finalmatch.Quelle;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Öffentlicher Finalbaum (07 D4): alle Finals des Turniers nur zum Lesen, für Handys im WLAN und den Monitor.
 * Enthält nichts, was nur das Büro braucht (Unterschriften, Hinweise, Versionen).
 */
@Service
public class FinalbaumService {

    /**
     * @param flagge Dateiname der Flagge (07 C5), null bei nationalen Turnieren
     * @param vereinszusatz Vereine eines Mixed-Teams, wenn sein Name sie nicht nennt, sonst null
     */
    public record Seite(String name, String verein, Integer setz, List<String> mitglieder, String nation, String flagge,
                        String vereinszusatz) {
    }

    /**
     * @param saetzeA    Summe je Satz, Passe oder Ziel
     * @param stechenA   Pfeile im Stechen (Einzel einer, Team einer je Mitglied), leer ohne Stechen
     * @param laeuft     das Match wird gerade geschossen
     * @param vorlaeufig entschieden, aber der unterschriebene Zettel ist noch nicht im Büro erfasst
     * @param freilos    es kann keinen Gegner geben
     * @param entfallen  auf keine Seite kann jemand kommen
     * @param nichtAngetreten wer nicht angetreten ist, sonst null
     */
    public record Match(long id, int nummer, Integer scheibe, Seite a, Seite b, List<Integer> saetzeA,
                        List<Integer> saetzeB, int punkteA, int punkteB, List<String> stechenA, List<String> stechenB,
                        Matchwertung.Seite stechenSieger, Matchwertung.Seite sieger,
                        boolean laeuft, boolean vorlaeufig, boolean freilos, boolean entfallen,
                        Matchwertung.Seite nichtAngetreten) {
    }

    /** @param uhrzeit geplanter Beginn „14:30“ (13 B5), sonst null */
    public record Runde(int runde, String name, List<Match> matches, String uhrzeit) {
    }

    /**
     * @param wort        Satz, Passe, Ziel oder Stand
     * @param satzsystem  true: Satzpunkte zählen, sonst die Ringe
     * @param platzierung Endplätze, nur aus amtlichen Matches
     */
    public record Baum(int klasse, String name, Wettbewerb wettbewerb, String wort, boolean satzsystem,
                       List<Runde> runden, List<FinaleService.Endplatz> platzierung, boolean fertig) {
    }

    public record Finalbaum(String turnier, List<Baum> baeume) {
    }

    private final TurnierRepository turniere;
    private final FinaleService finale;
    private final FinalmatchRepository matches;
    private final FinalpfeilRepository pfeile;
    private final TeilnehmerRepository teilnehmer;

    public FinalbaumService(TurnierRepository turniere, FinaleService finale, FinalmatchRepository matches,
                            FinalpfeilRepository pfeile, TeilnehmerRepository teilnehmer) {
        this.teilnehmer = teilnehmer;
        this.turniere = turniere;
        this.finale = finale;
        this.matches = matches;
        this.pfeile = pfeile;
    }

    /**
     * Alle erstellten Finals, in der Reihenfolge von W7.
     *
     * @param durchgang nur Finals mit Klassen dieser Startgruppe (Monitor mit ?durchgang=n), null = alle
     */
    @Transactional(readOnly = true)
    public Finalbaum finalbaum(long turnierId, Integer durchgang) {
        Turnier t = turniere.findById(turnierId).orElseThrow(() -> new NoSuchElementException("Turnier nicht gefunden"));
        Set<Klasse> klassen = durchgang == null ? null : teilnehmer.alleImTurnier(turnierId).stream()
                .filter(x -> x.getDurchgang() == durchgang && !x.isAbmeldungEinzel()).map(Teilnehmer::getKlasse).collect(Collectors.toSet());
        List<Baum> baeume = finale.uebersicht(turnierId).stream().filter(FinaleService.KlassenFinale::erstellt)
                .filter(k -> klassen == null || FinaleService.betrifft(t.klasse(k.nummer()), k.wettbewerb(), klassen))
                .map(k -> baum(t, k)).toList();
        return new Finalbaum(t.getName(), baeume);
    }

    private Baum baum(Turnier t, FinaleService.KlassenFinale k) {
        String wort = k.parcours() ? "Ziel" : k.satzsystem() ? "Satz" : "Passe";
        List<Runde> runden = k.runden().stream()
                .map(r -> new Runde(r.runde(), r.name(), r.matches().stream().map(m -> match(t, m)).toList(), k.uhrzeit(r.runde()))).toList();
        return new Baum(k.nummer(), k.name(), k.wettbewerb(), wort, k.satzsystem(), runden, k.platzierung(), k.fertig());
    }

    private Match match(Turnier t, FinaleService.MatchDaten m) {
        List<String> stA = List.of();
        List<String> stB = List.of();
        Matchwertung.Seite stechenSieger = null;
        if (m.bereit()) {
            Finalmatch fm = matches.findById(m.id()).orElseThrow();
            stechenSieger = fm.getStechenSieger();
            if (stechenSieger != null || m.status() == Matchwertung.Status.STECHEN_NOETIG) {
                Quelle q = fm.isZettelErfasst() ? Quelle.ZETTEL : Quelle.TABLET;
                List<Finalpfeil> st = pfeile.vom(m.id(), q).stream().filter(p -> p.getSatz() == 0).toList();
                stA = st.stream().filter(p -> p.getSeite() == 'A').map(Finalpfeil::getWert).toList();
                stB = st.stream().filter(p -> p.getSeite() == 'B').map(Finalpfeil::getWert).toList();
                // Mit Summen erfasst: die Ringe im Stechen stehen nur beim Team im Match
                if (stA.isEmpty() && stB.isEmpty() && !m.stechenA().isEmpty()) {
                    stA = m.stechenA().stream().map(String::valueOf).toList();
                    stB = m.stechenB().stream().map(String::valueOf).toList();
                }
            }
        }
        boolean entschieden = m.sieger() != null;
        return new Match(m.id(), m.nummer(), m.scheibe(), seite(m.a()), seite(m.b()), m.passenA(), m.passenB(),
                m.punkteA(), m.punkteB(), stA, stB, stechenSieger, m.sieger(),
                !entschieden && m.zettel() == Matchstatus.LAEUFT,
                entschieden && !m.zettel().amtlich(), m.freilos(), m.entfallen(), m.nichtAngetreten());
    }

    private static Seite seite(FinaleService.Seitendaten s) {
        return s == null ? null : new Seite(s.name(), s.verein(), s.setz(), s.mitglieder(), s.nation(), Nationen.flagge(s.nation()), s.vereinszusatz());
    }
}
