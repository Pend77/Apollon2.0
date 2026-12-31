package de.apollon.server.finale;

import de.apollon.domain.finale.Finalbaum;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Matchstatus;
import de.apollon.domain.finale.Matchwertung;
import de.apollon.domain.finale.Matchwertung.Matchpfeile;
import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.domain.protokoll.Begruendungspflicht;
import de.apollon.domain.wertung.Pfeilwertung;
import de.apollon.server.finale.FinaleService.Seitendaten;
import de.apollon.server.finale.Finalmatch.Quelle;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.protokoll.Aenderungskontext;
import de.apollon.server.teilnehmer.Auflagen;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.Teilnehmer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Finals Pfeil für Pfeil (07_Neue_Anforderungen D3): Eingabe auf dem Tablet an der Scheibe und Erfassung des
 * unterschriebenen Finalzettels im Büro. Der Zettel ist führend (D1): Ist er erfasst, rechnet der Fachkern aus seinen
 * Pfeilen, sonst aus denen des Tablets. Das Ergebnis schreibt {@link FinaleService#ergebnisSetzen} in das Match.
 */
@Service
@Transactional
public class FinalpfeilService {

    /**
     * Was Tablet und Zettelmaske zu einem Match brauchen.
     *
     * @param wort          „Satz“, „Passe“, „Ziel“ oder „Stand“
     * @param saetze        höchstens so viele Sätze bzw. Passen
     * @param stechenPfeile Pfeile je Seite im Stechen
     * @param werteA        erlaubte Pfeilwerte der Seite A nach ihrer Auflage
     * @param saetzeA       eingetragene Pfeile der gezeigten Quelle
     * @param summenA       Summen der vollständigen Sätze
     * @param standJeSatz   Satzpunkte oder laufende Summe nach jedem Satz („4 : 2“)
     * @param weitererSatz  es wird noch ein Satz geschossen
     * @param stechenNoetig nach dem letzten Satz Gleichstand, das Stechen steht an
     * @param gesperrt      warum hier nichts eingegeben werden kann, sonst null
     * @param freilos       es kann keinen Gegner geben, a oder b fehlt für immer
     * @param entfallen     auf keine Seite kann jemand kommen
     * @param nichtAngetreten wer nicht angetreten ist, sonst null
     * @param teamA         Mitglieder der Mannschaft A mit Kürzel (13 B1), beim Einzel leer
     * @param mitgliederA   wer die Pfeile aus saetzeA geschossen hat, null ohne Angabe
     */
    public record MatchEingabe(long id, String turnier, String klasse, String runde, Integer scheibe, Seitendaten a,
                               Seitendaten b, String wort, int pfeileJeSatz, int saetze, boolean satzsystem,
                               int stechenPfeile, List<String> werteA, List<String> werteB,
                               List<List<String>> saetzeA, List<List<String>> saetzeB, List<String> stechenA,
                               List<String> stechenB, Seite naeher, List<Integer> summenA, List<Integer> summenB,
                               List<String> standJeSatz, int punkteA, int punkteB, Matchwertung.Status status,
                               Seite sieger, boolean weitererSatz, boolean stechenNoetig, Matchstatus zettel,
                               String zettelText, String gesperrt, int version, boolean freilos, boolean entfallen,
                               Seite nichtAngetreten, List<Mitglied> teamA, List<Mitglied> teamB,
                               List<List<Long>> mitgliederA, List<List<Long>> mitgliederB,
                               List<Long> stechenMitgliederA, List<Long> stechenMitgliederB) {
    }

    /** Ein Schütze im Team-Finale. Das Kürzel steht auch auf dem Finalzettel. */
    public record Mitglied(long id, String kuerzel, String name) {
    }

    /**
     * Zettelmaske im Büro. Die Pfeile des Tablets zeigt sie erst nach dem blinden Abtippen.
     *
     * @param eingabe       Pfeile des Zettels (leer, solange er nicht erfasst ist)
     * @param tabletA       Pfeile des Tablets, nur nach dem Erfassen, sonst leer
     * @param abweichungen  wo Zettel und Tablet nicht übereinstimmen, nur nach dem Erfassen
     */
    public record ZettelDaten(MatchEingabe eingabe, boolean erfasst, List<List<String>> tabletA,
                              List<List<String>> tabletB, List<String> tabletStechenA, List<String> tabletStechenB,
                              List<String> abweichungen, boolean unterschriftA, boolean unterschriftB,
                              boolean unterschriftSchreiber, boolean beanstandet, String hinweis, boolean nurSummen) {
    }

    /** Pfeile einer Seite aus Tablet oder Zettel, wie sie die Oberfläche schickt. */
    public record Eingabe(List<List<String>> saetzeA, List<List<String>> saetzeB, List<String> stechenA,
                          List<String> stechenB, Seite naeher, List<List<Long>> mitgliederA, List<List<Long>> mitgliederB,
                          int version, List<Long> stechenMitgliederA, List<Long> stechenMitgliederB) {
    }

    private final FinaleService finale;
    private final FinalmatchRepository matches;
    private final FinalpfeilRepository pfeile;
    private final AenderungService protokoll;
    private final EntityManager em;

    public FinalpfeilService(FinaleService finale, FinalmatchRepository matches, FinalpfeilRepository pfeile,
                             AenderungService protokoll, EntityManager em) {
        this.finale = finale;
        this.matches = matches;
        this.pfeile = pfeile;
        this.protokoll = protokoll;
        this.em = em;
    }

    // ---- Tablet (aus dem WLAN erreichbar)

    @Transactional(readOnly = true)
    public MatchEingabe tablet(long turnierId, long matchId) {
        Finalmatch m = finale.match(turnierId, matchId);
        return eingabe(m, Quelle.TABLET, tabletGesperrt(m));
    }

    /** Speichert alle Pfeile des Tablets zu diesem Match, mit Version gegen gleichzeitige Eingabe. */
    public MatchEingabe tabletSpeichern(long turnierId, long matchId, Eingabe e) {
        Finalmatch m = finale.match(turnierId, matchId);
        if (m.getVersion() != e.version()) throw new ObjectOptimisticLockingFailureException(Finalmatch.class, matchId);
        String gesperrt = tabletGesperrt(m);
        if (gesperrt != null) throw new IllegalArgumentException(gesperrt);
        finale.pruefeEingabe(m);
        Matchpfeile p = pfeile(e);
        pruefen(m, p);
        String vorher = text(laden(m, Quelle.TABLET));
        speichern(m, Quelle.TABLET, e, p);
        protokoll.protokolliereOhnePruefung(m.getTurnier(), Aenderungsart.FINALE, m.getId(), FinaleService.matchName(m),
                "Pfeile Tablet", vorher, text(p), null);
        rechne(m, null);
        em.lock(m, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        em.flush();
        return eingabe(m, Quelle.TABLET, tabletGesperrt(m));
    }

    /** Warum das Tablet hier nichts eingeben darf, sonst null. */
    private String tabletGesperrt(Finalmatch m) {
        if (m.entfallen()) return "Dieses Match entfällt, es gibt keine Gegner.";
        if (m.freilos()) return "Es gibt keinen Gegner. Hier wird nicht geschossen.";
        if (m.nichtAngetreten() != null) return FinaleService.nichtAngetretenText(m);
        if (!m.hatA() || !m.hatB()) return "Für dieses Match stehen noch nicht beide Gegner fest.";
        if (m.getErfassung() == Finalmatch.Erfassung.SUMMEN) return "Dieses Match wird im Büro mit Summen erfasst.";
        if (m.isZettelJeErfasst()) return "Der Zettel ist im Büro erfasst. Änderungen macht nur noch das Büro.";
        if (m.isSiegerStrittig()) return "Über dieses Match entscheidet gerade das Büro.";
        List<Finalmatch> alle = matches.derKlasse(m.getKlasse().getId(), m.getWettbewerb());
        return FinaleService.freigabe(m, alle);
    }

    // ---- Zettel im Büro (nur am Laptop)

    @Transactional(readOnly = true)
    public ZettelDaten zettel(long turnierId, long matchId) {
        Finalmatch m = finale.match(turnierId, matchId);
        return zettelDaten(m);
    }

    /**
     * Erfasst den Zettel blind. Danach gilt er, auch wenn das Tablet etwas anderes zeigt (07 D1). Ergibt er einen
     * anderen Sieger, zeigt W7 einen Hinweis.
     */
    public ZettelDaten zettelSpeichern(long turnierId, long matchId, Eingabe e) {
        Finalmatch m = finale.match(turnierId, matchId);
        if (m.getVersion() != e.version()) throw new ObjectOptimisticLockingFailureException(Finalmatch.class, matchId);
        if (m.isZettelErfasst()) {
            throw new IllegalArgumentException("Der Zettel ist schon erfasst. Für eine Korrektur erst „Zettel neu erfassen“ wählen.");
        }
        finale.pruefeEingabe(m);
        Matchpfeile p = pfeile(e);
        pruefen(m, p);
        Matchwertung.Pfeilstand s = werte(m, p);
        if (s.stand().status() != Matchwertung.Status.ENTSCHIEDEN) {
            throw new IllegalArgumentException(s.stand().status() == Matchwertung.Status.STECHEN_NOETIG
                    ? "Nach dem Zettel steht es unentschieden. Bitte das Stechen eintragen."
                    : "Auf dem Zettel ist das Match noch nicht entschieden. Fehlen Pfeile?");
        }
        speichern(m, Quelle.ZETTEL, e, p);
        m.setErfassung(Finalmatch.Erfassung.PFEILE);
        m.zettelErfasst(Aenderungskontext.aktuell().geraet());
        m.setZettelHinweis(null);
        protokoll.protokolliereOhnePruefung(m.getTurnier(), Aenderungsart.FINALE, m.getId(), FinaleService.matchName(m),
                "Zettel erfasst", null, text(p), null);
        rechne(m, "Der Zettel ergibt einen anderen Sieger als das Tablet. Es gilt der Zettel.");
        em.lock(m, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        em.flush();
        return zettelDaten(m);
    }

    /** Die drei Unterschriften auf dem Fuß des Finalzettels (D2). Mit allen dreien ist das Match amtlich. */
    public ZettelDaten unterschriften(long turnierId, long matchId, boolean a, boolean b, boolean schreiber) {
        Finalmatch m = finale.match(turnierId, matchId);
        if (!m.isZettelErfasst()) throw new IllegalArgumentException("Erst den Zettel erfassen, dann die Unterschriften abhaken.");
        String vorher = unterschriftText(m);
        m.unterschriften(a, b, schreiber);
        if (a && b && schreiber) m.setBeanstandet(false);
        protokoll.protokolliereOhnePruefung(m.getTurnier(), Aenderungsart.FINALE, m.getId(), FinaleService.matchName(m),
                "Unterschriften", vorher, unterschriftText(m), null);
        em.lock(m, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        em.flush();
        return zettelDaten(m);
    }

    /** „Zettel fehlt oder ist nicht unterschrieben“: festhalten oder zurücknehmen. Die nächste Runde bleibt gesperrt. */
    public ZettelDaten beanstanden(long turnierId, long matchId, boolean ja) {
        Finalmatch m = finale.match(turnierId, matchId);
        if (m.getAusgang() != null) throw new IllegalArgumentException("Für dieses Match gibt es keinen Zettel.");
        if (ja && finale.status(m).amtlich()) throw new IllegalArgumentException("Der Zettel ist erfasst und von allen unterschrieben.");
        m.setBeanstandet(ja);
        protokoll.protokolliereOhnePruefung(m.getTurnier(), Aenderungsart.FINALE, m.getId(), FinaleService.matchName(m),
                "Zettel", ja ? null : "beanstandet", ja ? "beanstandet" : "nicht mehr beanstandet", null);
        em.lock(m, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        em.flush();
        return zettelDaten(m);
    }

    /**
     * „Zettel neu erfassen“: Der Zettel wird noch einmal blind eingegeben, der alte Eintrag bleibt im Protokoll.
     * Bei einem unterschriebenen Zettel immer mit Begründung. Das bisherige Ergebnis bleibt stehen, bis der neue Zettel
     * erfasst ist.
     */
    public ZettelDaten neuErfassen(long turnierId, long matchId) {
        Finalmatch m = finale.match(turnierId, matchId);
        if (!m.isZettelErfasst()) throw new IllegalArgumentException("Der Zettel dieses Matches ist noch nicht erfasst.");
        if (finale.status(m).amtlich()) {
            Begruendungspflicht.verlange("Der Zettel ist von allen unterschrieben.", Aenderungskontext.aktuell().grund());
        }
        String vorher = text(laden(m, Quelle.ZETTEL));
        pfeile.loesche(m.getId(), Quelle.ZETTEL);
        m.zettelZuruecknehmen();
        protokoll.protokolliereOhnePruefung(m.getTurnier(), Aenderungsart.FINALE, m.getId(), FinaleService.matchName(m),
                "Zettel", vorher.isEmpty() ? "erfasst" : vorher, "wird neu erfasst", null);
        em.lock(m, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        em.flush();
        return zettelDaten(m);
    }

    // ---- Rechnen

    /** Rechnet das Match aus der gültigen Quelle (Zettel vor Tablet) und schreibt das Ergebnis in den Baum. */
    private void rechne(Finalmatch m, String wechselHinweis) {
        Quelle q = m.isZettelErfasst() ? Quelle.ZETTEL : Quelle.TABLET;
        Matchpfeile p = laden(m, q);
        Matchwertung.Pfeilstand s = werte(m, p);
        boolean team = m.getWettbewerb() == Wettbewerb.MANNSCHAFT || m.getWettbewerb() == Wettbewerb.MIXED;
        List<Integer> stA = team && s.stechenSieger() != null ? p.stechenA().stream().map(Pfeilwertung::ringe).toList() : null;
        List<Integer> stB = team && s.stechenSieger() != null ? p.stechenB().stream().map(Pfeilwertung::ringe).toList() : null;
        Seite sieger = s.stand().status() == Matchwertung.Status.ENTSCHIEDEN ? s.stand().sieger() : null;
        finale.ergebnisSetzen(m, s.passenA(), s.passenB(), s.stechenSieger(), stA, stB, sieger, false, wechselHinweis);
        m.pfeileGesetzt(!p.leer());
    }

    private Matchwertung.Pfeilstand werte(Finalmatch m, Matchpfeile p) {
        List<Finalmatch> alle = matches.derKlasse(m.getKlasse().getId(), m.getWettbewerb());
        int groesse = FinaleService.groesse(m.getKlasse(), alle);
        Matchformat f = FinaleService.format(m.getKlasse(), m.getWettbewerb());
        return Matchwertung.werte(f, FinaleService.finalrunde(groesse, m.getRunde()),
                m.getTurnier().regeln().stechregel(m.getTurnier().runde(), m.getWettbewerb()), stechenPfeile(m), p);
    }

    private static int stechenPfeile(Finalmatch m) {
        Wettbewerb w = m.getWettbewerb();
        return w == Wettbewerb.MANNSCHAFT || w == Wettbewerb.MIXED ? m.getTurnier().regeln().teamgroesse(m.getTurnier().runde(), w) : 1;
    }

    /** Pfeilwerte gegen die Auflage jeder Seite, dann den Aufbau (Sätze, Ende, Stechen) im Fachkern. */
    private void pruefen(Finalmatch m, Matchpfeile p) {
        Matchformat f = FinaleService.format(m.getKlasse(), m.getWettbewerb());
        List<String> fehler = Matchwertung.pruefe(f, werte(f, m.getTeilnehmerA(), m.getMannschaftA()),
                werte(f, m.getTeilnehmerB(), m.getMannschaftB()), p);
        if (!fehler.isEmpty()) throw new IllegalArgumentException(String.join(" ", fehler));
        werte(m, p);
    }

    /** Erlaubte Werte einer Seite nach der Rundenvorgabe des Schützen, beim Team nach dem ersten Mitglied. */
    private static List<String> werte(Matchformat f, Teilnehmer t, Mannschaft team) {
        Teilnehmer x = t != null ? t : team == null || team.getMitglieder().isEmpty() ? null : team.getMitglieder().getFirst();
        return Matchwertung.erlaubteWerte(f, x == null ? null : Auflagen.rundenvorgabe(x));
    }

    // ---- Laden und Speichern

    private static Matchpfeile pfeile(Eingabe e) {
        return new Matchpfeile(norm2(e.saetzeA()), norm2(e.saetzeB()), norm(e.stechenA()), norm(e.stechenB()), e.naeher());
    }

    private static List<List<String>> norm2(List<List<String>> l) {
        if (l == null) return List.of();
        List<List<String>> out = new ArrayList<>(l.stream().map(FinalpfeilService::norm).toList());
        while (!out.isEmpty() && out.getLast().isEmpty()) out.removeLast();
        return out;
    }

    private static List<String> norm(List<String> l) {
        if (l == null) return List.of();
        return l.stream().filter(Objects::nonNull).map(w -> w.trim().toUpperCase(Locale.ROOT)).filter(w -> !w.isEmpty()).toList();
    }

    private void speichern(Finalmatch m, Quelle q, Eingabe e, Matchpfeile p) {
        pfeile.loesche(m.getId(), q);
        Map<Long, Teilnehmer> mitgliederA = mitglieder(m.getMannschaftA());
        Map<Long, Teilnehmer> mitgliederB = mitglieder(m.getMannschaftB());
        for (int s = 0; s < p.saetzeA().size(); s++) {
            for (int i = 0; i < p.saetzeA().get(s).size(); i++) {
                pfeile.save(new Finalpfeil(m, q, 'A', s + 1, i + 1, p.saetzeA().get(s).get(i), mitglied(e.mitgliederA(), s, i, mitgliederA)));
            }
        }
        for (int s = 0; s < p.saetzeB().size(); s++) {
            for (int i = 0; i < p.saetzeB().get(s).size(); i++) {
                pfeile.save(new Finalpfeil(m, q, 'B', s + 1, i + 1, p.saetzeB().get(s).get(i), mitglied(e.mitgliederB(), s, i, mitgliederB)));
            }
        }
        for (int i = 0; i < p.stechenA().size(); i++) {
            pfeile.save(new Finalpfeil(m, q, 'A', 0, i + 1, p.stechenA().get(i), mitglied(einzeln(e.stechenMitgliederA()), 0, i, mitgliederA)));
        }
        for (int i = 0; i < p.stechenB().size(); i++) {
            pfeile.save(new Finalpfeil(m, q, 'B', 0, i + 1, p.stechenB().get(i), mitglied(einzeln(e.stechenMitgliederB()), 0, i, mitgliederB)));
        }
        m.setNaeher(q, p.naeher());
    }

    private static List<List<Long>> einzeln(List<Long> ids) {
        return ids == null ? null : List.of(ids);
    }

    /** Mitglieder mit den Kürzeln des Finalzettels. */
    private static List<Mitglied> team(Mannschaft m) {
        if (m == null) return List.of();
        List<Teilnehmer> l = m.getMitglieder();
        List<String> k = de.apollon.domain.finale.Teamkuerzel.fuer(l.stream().map(Teilnehmer::anzeigename).toList());
        List<Mitglied> out = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) out.add(new Mitglied(l.get(i).getId(), k.get(i), l.get(i).anzeigename()));
        return out;
    }

    /** Wer die Pfeile einer Seite geschossen hat, gleicher Aufbau wie die Pfeile. Satz 0 der Liste ist das Stechen. */
    private static List<List<Long>> schuetzen(List<Finalpfeil> alle, char seite) {
        List<List<Long>> out = new ArrayList<>(List.of(new ArrayList<>()));
        for (Finalpfeil p : alle) {
            if (p.getSeite() != seite) continue;
            while (out.size() <= p.getSatz()) out.add(new ArrayList<>());
            out.get(p.getSatz()).add(p.getMitglied() == null ? null : p.getMitglied().getId());
        }
        return out;
    }

    private static Map<Long, Teilnehmer> mitglieder(Mannschaft team) {
        Map<Long, Teilnehmer> out = new java.util.HashMap<>();
        if (team != null) team.getMitglieder().forEach(t -> out.put(t.getId(), t));
        return out;
    }

    /** Wer im Team den Pfeil geschossen hat (Kürzelfeld). Nur Mitglieder dieses Teams. */
    private static Teilnehmer mitglied(List<List<Long>> ids, int satz, int pfeil, Map<Long, Teilnehmer> team) {
        if (ids == null || satz >= ids.size() || ids.get(satz) == null || pfeil >= ids.get(satz).size()) return null;
        Long id = ids.get(satz).get(pfeil);
        if (id == null) return null;
        Teilnehmer t = team.get(id);
        if (t == null) throw new IllegalArgumentException("Dieser Schütze gehört nicht zu diesem Team.");
        return t;
    }

    private Matchpfeile laden(Finalmatch m, Quelle q) {
        List<List<String>> a = new ArrayList<>();
        List<List<String>> b = new ArrayList<>();
        List<String> sa = new ArrayList<>();
        List<String> sb = new ArrayList<>();
        for (Finalpfeil p : pfeile.vom(m.getId(), q)) {
            boolean seiteA = p.getSeite() == 'A';
            if (p.getSatz() == 0) {
                (seiteA ? sa : sb).add(p.getWert());
                continue;
            }
            List<List<String>> l = seiteA ? a : b;
            while (l.size() < p.getSatz()) l.add(new ArrayList<>());
            l.get(p.getSatz() - 1).add(p.getWert());
        }
        return new Matchpfeile(a, b, sa, sb, m.getNaeher(q));
    }

    /** „A 10 9 9 / 9 9 9 gegen B 9 9 8 / ..., Stechen 10 gegen 9“ für das Protokoll. Leer, wenn nichts da ist. */
    private static String text(Matchpfeile p) {
        if (p.leer()) return "";
        String s = "A " + saetze(p.saetzeA()) + " gegen B " + saetze(p.saetzeB());
        if (!p.stechenA().isEmpty() || !p.stechenB().isEmpty()) {
            s += ", Stechen " + String.join(" ", p.stechenA()) + " gegen " + String.join(" ", p.stechenB());
            if (p.naeher() != null) s += ", " + p.naeher() + " näher am Zentrum";
        }
        return s;
    }

    private static String saetze(List<List<String>> l) {
        return String.join(" / ", l.stream().map(x -> String.join(" ", x)).toList());
    }

    private static String unterschriftText(Finalmatch m) {
        List<String> l = new ArrayList<>();
        if (m.isUnterschriftA()) l.add("A");
        if (m.isUnterschriftB()) l.add("B");
        if (m.isUnterschriftSchreiber()) l.add("Schreiber");
        return l.isEmpty() ? "keine" : String.join(", ", l);
    }

    // ---- Daten für die Oberfläche

    private MatchEingabe eingabe(Finalmatch m, Quelle q, String gesperrt) {
        List<Finalmatch> alle = matches.derKlasse(m.getKlasse().getId(), m.getWettbewerb());
        int groesse = FinaleService.groesse(m.getKlasse(), alle);
        Matchformat f = FinaleService.format(m.getKlasse(), m.getWettbewerb());
        boolean finalrunde = FinaleService.finalrunde(groesse, m.getRunde());
        Matchpfeile p = laden(m, q);
        Matchwertung.Pfeilstand s;
        try {
            s = werte(m, p);
        } catch (IllegalArgumentException e) {
            s = new Matchwertung.Pfeilstand(List.of(), List.of(), null,
                    new Matchwertung.Matchstand(Matchwertung.Status.LAEUFT, 0, 0, 0, null), List.of(), true);
        }
        // „Nur Summen“: Stand aus den Summen des Matches
        if (m.getErfassung() == Finalmatch.Erfassung.SUMMEN && p.leer() && m.hatA() && m.hatB()) {
            Matchwertung.Matchstand st = Matchwertung.werte(f, finalrunde, m.getPassenA(), m.getPassenB(), m.getStechenSieger());
            s = new Matchwertung.Pfeilstand(m.getPassenA(), m.getPassenB(), m.getStechenSieger(), st, List.of(),
                    st.status() == Matchwertung.Status.LAEUFT);
        }
        String name = de.apollon.server.ergebnis.Teamauswertung.name(m.getKlasse(), m.getWettbewerb());
        Matchstatus st = finale.status(m);
        List<Finalpfeil> gespeichert = pfeile.vom(m.getId(), q);
        List<List<Long>> werA = schuetzen(gespeichert, 'A');
        List<List<Long>> werB = schuetzen(gespeichert, 'B');
        return new MatchEingabe(m.getId(), m.getTurnier().getName(), name, Finalbaum.medaillenname(groesse, m.getRunde()),
                m.getScheibe(), FinaleService.seite(m.getTeilnehmerA(), m.getMannschaftA(), m.getSetzA()),
                FinaleService.seite(m.getTeilnehmerB(), m.getMannschaftB(), m.getSetzB()), Matchwertung.wort(f),
                f.pfeileProPasse(), f.maxPassen(finalrunde), f.satzsystem(), stechenPfeile(m),
                werte(f, m.getTeilnehmerA(), m.getMannschaftA()), werte(f, m.getTeilnehmerB(), m.getMannschaftB()),
                p.saetzeA(), p.saetzeB(), p.stechenA(), p.stechenB(), p.naeher(), s.passenA(), s.passenB(), s.standJeSatz(),
                s.stand().punkteA(), s.stand().punkteB(), s.stand().status(), s.stand().sieger(), s.weitererSatz(),
                s.stand().status() == Matchwertung.Status.STECHEN_NOETIG, st, st.bezeichnung(), gesperrt, m.getVersion(),
                m.freilos(), m.entfallen(), m.nichtAngetreten(), team(m.getMannschaftA()), team(m.getMannschaftB()),
                werA.subList(1, werA.size()), werB.subList(1, werB.size()), werA.getFirst(), werB.getFirst());
    }

    private ZettelDaten zettelDaten(Finalmatch m) {
        boolean erfasst = m.isZettelErfasst();
        Matchpfeile tablet = erfasst ? laden(m, Quelle.TABLET) : new Matchpfeile(List.of(), List.of(), List.of(), List.of(), null);
        List<String> abweichungen = new ArrayList<>();
        if (erfasst && !tablet.leer()) abweichungen = abweichungen(m, laden(m, Quelle.ZETTEL), tablet);
        return new ZettelDaten(eingabe(m, Quelle.ZETTEL, null), erfasst, tablet.saetzeA(), tablet.saetzeB(),
                tablet.stechenA(), tablet.stechenB(), abweichungen, m.isUnterschriftA(), m.isUnterschriftB(),
                m.isUnterschriftSchreiber(), m.isBeanstandet(), m.getZettelHinweis(), m.getErfassung() == Finalmatch.Erfassung.SUMMEN);
    }

    /** „Satz 2, Seite A, Pfeil 3: Zettel 8, Tablet 9“ */
    private static List<String> abweichungen(Finalmatch m, Matchpfeile zettel, Matchpfeile tablet) {
        Matchformat f = FinaleService.format(m.getKlasse(), m.getWettbewerb());
        List<String> out = new ArrayList<>();
        vergleiche(Matchwertung.wort(f), "A", zettel.saetzeA(), tablet.saetzeA(), out);
        vergleiche(Matchwertung.wort(f), "B", zettel.saetzeB(), tablet.saetzeB(), out);
        vergleiche("Stechen", "A", List.of(zettel.stechenA()), List.of(tablet.stechenA()), out);
        vergleiche("Stechen", "B", List.of(zettel.stechenB()), List.of(tablet.stechenB()), out);
        if (zettel.naeher() != tablet.naeher() && (!zettel.stechenA().isEmpty() || !tablet.stechenA().isEmpty())) {
            out.add("Näher am Zentrum: Zettel " + (zettel.naeher() == null ? "keine Angabe" : zettel.naeher())
                    + ", Tablet " + (tablet.naeher() == null ? "keine Angabe" : tablet.naeher()));
        }
        return out;
    }

    private static void vergleiche(String wort, String seite, List<List<String>> z, List<List<String>> t, List<String> out) {
        int saetze = Math.max(z.size(), t.size());
        for (int s = 0; s < saetze; s++) {
            List<String> zs = s < z.size() ? z.get(s) : List.of();
            List<String> ts = s < t.size() ? t.get(s) : List.of();
            for (int i = 0; i < Math.max(zs.size(), ts.size()); i++) {
                String a = i < zs.size() ? zs.get(i) : "leer";
                String b = i < ts.size() ? ts.get(i) : "leer";
                if (!a.equals(b)) {
                    out.add((wort.equals("Stechen") ? wort : wort + " " + (s + 1)) + ", Seite " + seite + ", Pfeil " + (i + 1)
                            + ": Zettel " + a + ", Tablet " + b);
                }
            }
        }
    }
}
