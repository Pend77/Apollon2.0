package de.apollon.server.finale;

import de.apollon.domain.finale.Finalbaum;
import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Matchwertung;
import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.gleichstand.GleichstandService;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Wizard 7 "Finale": Finalbaum je Klasse nach Finaltabelle der SpO, Eingabe Passe für Passe. */
@Service
@Transactional
public class FinaleService {

    public record Seitendaten(Long teilnehmerId, String name, String verein, Integer setz) {
    }

    public record MatchDaten(long id, int runde, int nummer, Integer scheibe, Seitendaten a, Seitendaten b,
                             List<Integer> passenA, List<Integer> passenB, Matchwertung.Status status,
                             int punkteA, int punkteB, Seite sieger, boolean bereit, boolean freilos, int version) {
    }

    public record Runde(int runde, String name, List<MatchDaten> matches) {
    }

    public record Endplatz(int platz, long teilnehmerId, String name, String verein) {
    }

    public record KlassenFinale(int nummer, String name, int groesse, boolean satzsystem, int pfeileProPasse,
                                int maxPassen, boolean erstellt, String nichtBereit, List<Runde> runden,
                                List<Endplatz> platzierung, boolean fertig) {
    }

    private final TurnierRepository turniere;
    private final FinalmatchRepository matches;
    private final Auswertung auswertung;
    private final GleichstandService gleichstaende;

    public FinaleService(TurnierRepository turniere, FinalmatchRepository matches,
                         Auswertung auswertung, GleichstandService gleichstaende) {
        this.turniere = turniere;
        this.matches = matches;
        this.auswertung = auswertung;
        this.gleichstaende = gleichstaende;
    }

    @Transactional(readOnly = true)
    public List<KlassenFinale> uebersicht(long turnierId) {
        Turnier t = turnier(turnierId);
        if (!t.isFinale() || !t.getTyp().finaleMoeglich()) return List.of();
        Map<Integer, GleichstandService.KlassenStand> staende = new HashMap<>();
        gleichstaende.uebersicht(turnierId).klassen().forEach(k -> staende.put(k.nummer(), k));
        List<KlassenFinale> out = new ArrayList<>();
        for (Klasse k : t.getKlassen()) {
            if (k.getFinalEinzel() <= 0) continue;
            out.add(klasse(t, k, staende.get(k.getNummer())));
        }
        return out;
    }

    /** Erstellt den Finalbaum aus der Setzliste. Voraussetzung: alle Ergebnisse da, Gleichstände geklärt. */
    public List<KlassenFinale> erstellen(long turnierId, int klasseNummer) {
        Turnier t = turnier(turnierId);
        Klasse k = t.klasse(klasseNummer);
        GleichstandService.KlassenStand stand = gleichstaende.uebersicht(turnierId).klassen().stream()
                .filter(x -> x.nummer() == klasseNummer).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("In " + k.getName() + " wird kein Finale geschossen."));
        String grund = nichtBereit(stand);
        if (grund != null) throw new IllegalArgumentException(grund);
        List<Finalmatch> alt = matches.derKlasse(k.getId());
        if (alt.stream().anyMatch(Finalmatch::begonnen)) {
            throw new IllegalArgumentException("Das Finale von " + k.getName() + " hat schon begonnen.");
        }
        matches.deleteAll(alt);
        matches.flush();

        Map<Integer, Teilnehmer> setzliste = setzliste(t, k);
        int groesse = effektiveGroesse(k.getFinalEinzel(), setzliste.size());
        int runden = Finalbaum.runden(groesse);
        Map<String, Finalmatch> baum = new HashMap<>();
        for (int r = 1; r <= runden; r++) {
            for (int n = 1; n <= Finalbaum.matches(groesse, r); n++) {
                Finalmatch m = new Finalmatch(t, k, r, n, r == 1 ? null : n);
                baum.put(r + "|" + n, matches.save(m));
            }
        }
        if (runden >= 2) baum.put("0|1", matches.save(new Finalmatch(t, k, 0, 1, 2)));

        for (Finaltabelle.Paarung p : Finaltabelle.ersteRunde(groesse, setzliste.size())) {
            Finalmatch m = baum.get("1|" + p.scheibe());
            m.setA(setzliste.get(p.setzOben()), p.setzOben() == 0 ? null : p.setzOben());
            m.setB(setzliste.get(p.setzUnten()), p.setzUnten() == 0 ? null : p.setzUnten());
            m.scheibeSetzen(p.scheibe());
            // Freilos: der vorhandene Schütze kommt ohne Match weiter
            if (p.freilos() && m.getTeilnehmerA() != null) {
                m.setSieger(Seite.A);
                weitergeben(groesse, m, baum);
            }
        }
        return uebersicht(turnierId);
    }

    /** Speichert die Passen eines Matches. Ist es entschieden, rückt der Sieger in die nächste Runde. */
    public List<KlassenFinale> passen(long turnierId, long matchId, List<Integer> passenA, List<Integer> passenB,
                                      Seite stechenSieger, int version) {
        Finalmatch m = matches.findByIdAndTurnierId(matchId, turnierId)
                .orElseThrow(() -> new IllegalArgumentException("Dieses Match gibt es nicht."));
        if (m.getVersion() != version) throw new ObjectOptimisticLockingFailureException(Finalmatch.class, matchId);
        if (m.getTeilnehmerA() == null || m.getTeilnehmerB() == null) {
            throw new IllegalArgumentException("Für dieses Match stehen noch nicht beide Gegner fest.");
        }
        Klasse k = m.getKlasse();
        List<Finalmatch> alle = matches.derKlasse(k.getId());
        int groesse = groesse(k, alle);
        Map<String, Finalmatch> baum = new HashMap<>();
        alle.forEach(x -> baum.put(x.getRunde() + "|" + x.getNummer(), x));
        Seite alterSieger = m.getSieger();
        if (alterSieger != null && folgematchBegonnen(groesse, m, baum)) {
            throw new IllegalArgumentException("Das nächste Match hat schon begonnen. Dieses Ergebnis lässt sich nicht mehr ändern.");
        }
        Matchwertung.Matchstand s = Matchwertung.werte(format(k), passenA, passenB, stechenSieger);
        m.setPassen(passenA, passenB, s.status() == Matchwertung.Status.ENTSCHIEDEN ? stechenSieger : null);
        m.setSieger(s.sieger());
        if (alterSieger != null && alterSieger != s.sieger()) {
            zuruecknehmen(groesse, m, baum);
        }
        if (s.sieger() != null) weitergeben(groesse, m, baum);
        return uebersicht(turnierId);
    }

    /** Plätze aus dem Finale je Teilnehmer, für die Ergebnisliste. Leer, solange das Finale nicht fertig ist. */
    @Transactional(readOnly = true)
    public Map<Long, Integer> finalPlaetze(Klasse k) {
        List<Finalmatch> alle = matches.derKlasse(k.getId());
        int groesse = groesse(k, alle);
        Map<Long, Integer> out = new HashMap<>();
        boolean fertig = alle.stream().filter(m -> m.getRunde() == Finalbaum.runden(groesse) || m.getRunde() == 0)
                .allMatch(m -> m.getSieger() != null) && !alle.isEmpty();
        if (fertig) platzierung(groesse, alle).forEach(p -> out.put(p.teilnehmerId(), p.platz()));
        return out;
    }

    private void weitergeben(int groesse, Finalmatch m, Map<String, Finalmatch> baum) {
        Finalbaum.Ziel z = Finalbaum.sieger(groesse, m.getRunde(), m.getNummer());
        if (z != null) setze(baum.get(z.runde() + "|" + z.nummer()), z.seite(), m.siegerTeilnehmer(), setz(m, true));
        Finalbaum.Ziel v = Finalbaum.verlierer(groesse, m.getRunde(), m.getNummer());
        if (v != null && baum.containsKey("0|1")) setze(baum.get("0|1"), v.seite(), m.verliererTeilnehmer(), setz(m, false));
    }

    private void zuruecknehmen(int groesse, Finalmatch m, Map<String, Finalmatch> baum) {
        Finalbaum.Ziel z = Finalbaum.sieger(groesse, m.getRunde(), m.getNummer());
        if (z != null) setze(baum.get(z.runde() + "|" + z.nummer()), z.seite(), null, null);
        Finalbaum.Ziel v = Finalbaum.verlierer(groesse, m.getRunde(), m.getNummer());
        if (v != null && baum.containsKey("0|1")) setze(baum.get("0|1"), v.seite(), null, null);
    }

    private boolean folgematchBegonnen(int groesse, Finalmatch m, Map<String, Finalmatch> baum) {
        Finalbaum.Ziel z = Finalbaum.sieger(groesse, m.getRunde(), m.getNummer());
        Finalbaum.Ziel v = Finalbaum.verlierer(groesse, m.getRunde(), m.getNummer());
        return (z != null && baum.get(z.runde() + "|" + z.nummer()).begonnen())
                || (v != null && baum.containsKey("0|1") && baum.get("0|1").begonnen());
    }

    private static void setze(Finalmatch ziel, Seite seite, Teilnehmer t, Integer setz) {
        if (seite == Seite.A) ziel.setA(t, setz);
        else ziel.setB(t, setz);
    }

    private static Integer setz(Finalmatch m, boolean sieger) {
        boolean a = (m.getSieger() == Seite.A) == sieger;
        return a ? m.getSetzA() : m.getSetzB();
    }

    /** Setzposition aus der Qualifikation: Platz in der Rangliste, bei Gleichheit nach Los (SpO 6.4.3.1.1). */
    private Map<Integer, Teilnehmer> setzliste(Turnier t, Klasse k) {
        Map<Integer, Teilnehmer> out = new HashMap<>();
        auswertung.rangliste(t, k, auswertung.staende(t.getId()), true).stream()
                .filter(r -> r.platzierung().setzposition() != null && r.platzierung().setzposition() <= k.getFinalEinzel())
                .forEach(r -> out.put(r.platzierung().setzposition(), r.stand().teilnehmer()));
        return out;
    }

    private KlassenFinale klasse(Turnier t, Klasse k, GleichstandService.KlassenStand stand) {
        Matchformat f = format(k);
        List<Finalmatch> alle = matches.derKlasse(k.getId());
        int groesse = groesse(k, alle);
        List<Runde> runden = new ArrayList<>();
        if (!alle.isEmpty()) {
            for (int r = 1; r <= Finalbaum.runden(groesse); r++) runden.add(runde(groesse, r, alle, f));
            if (alle.stream().anyMatch(m -> m.getRunde() == 0)) runden.add(runde(groesse, 0, alle, f));
        }
        List<Endplatz> platzierung = platzierung(groesse, alle);
        Optional<Finalmatch> finale = alle.stream().filter(m -> m.getRunde() == Finalbaum.runden(groesse)).findFirst();
        Optional<Finalmatch> bronze = alle.stream().filter(m -> m.getRunde() == 0).findFirst();
        boolean fertig = finale.map(m -> m.getSieger() != null).orElse(false) && bronze.map(m -> m.getSieger() != null).orElse(true);
        return new KlassenFinale(k.getNummer(), k.getName(), groesse, f.satzsystem(), f.pfeileProPasse(), f.maxPassen(),
                !alle.isEmpty(), nichtBereit(stand), runden, platzierung, fertig);
    }

    private Runde runde(int groesse, int r, List<Finalmatch> alle, Matchformat f) {
        return new Runde(r, Finalbaum.rundenname(groesse, r), alle.stream().filter(m -> m.getRunde() == r)
                .sorted(Comparator.comparingInt(Finalmatch::getNummer)).map(m -> daten(m, f)).toList());
    }

    private static MatchDaten daten(Finalmatch m, Matchformat f) {
        boolean bereit = m.getTeilnehmerA() != null && m.getTeilnehmerB() != null;
        boolean freilos = m.getRunde() == 1 && m.getSieger() != null && m.getTeilnehmerB() == null;
        Matchwertung.Matchstand s = bereit
                ? Matchwertung.werte(f, m.getPassenA(), m.getPassenB(), m.getStechenSieger())
                : new Matchwertung.Matchstand(freilos ? Matchwertung.Status.ENTSCHIEDEN : Matchwertung.Status.LAEUFT, 0, 0, 0, m.getSieger());
        return new MatchDaten(m.getId(), m.getRunde(), m.getNummer(), m.getScheibe(), seite(m.getTeilnehmerA(), m.getSetzA()),
                seite(m.getTeilnehmerB(), m.getSetzB()), m.getPassenA(), m.getPassenB(), s.status(), s.punkteA(), s.punkteB(),
                m.getSieger(), bereit, freilos, m.getVersion());
    }

    private static Seitendaten seite(Teilnehmer t, Integer setz) {
        return t == null ? null : new Seitendaten(t.getId(), t.anzeigename(), t.getSchuetze().vereinsname(), setz);
    }

    private static List<Endplatz> platzierung(int groesse, List<Finalmatch> alle) {
        List<Endplatz> out = new ArrayList<>();
        int letzte = alle.isEmpty() ? 0 : Finalbaum.runden(groesse);
        for (Finalmatch m : alle) {
            if (m.getSieger() == null) continue;
            Teilnehmer v = m.verliererTeilnehmer();
            if (m.getRunde() == letzte) out.add(endplatz(1, m.siegerTeilnehmer()));
            if (m.getRunde() == 0) out.add(endplatz(3, m.siegerTeilnehmer()));
            boolean halbfinale = m.getRunde() == letzte - 1 && alle.stream().anyMatch(x -> x.getRunde() == 0);
            if (v != null && !halbfinale) out.add(endplatz(Finalbaum.platzVerlierer(groesse, m.getRunde()), v));
        }
        out.sort(Comparator.comparingInt(Endplatz::platz));
        return out;
    }

    private static Endplatz endplatz(int platz, Teilnehmer t) {
        return new Endplatz(platz, t.getId(), t.anzeigename(), t.getSchuetze().vereinsname());
    }

    /**
     * Annahme: Sind weniger Schützen da als Finalplätze, wird das Feld auf die kleinste Größe verkleinert,
     * die alle aufnimmt (z. B. 3 Schützen: Viererfeld mit einem Freilos). So gibt es kein Match ohne Schützen.
     */
    static int effektiveGroesse(int geplant, int schuetzen) {
        if (schuetzen < 2) throw new IllegalArgumentException("Für ein Finale braucht es mindestens zwei Schützen mit Ergebnis.");
        return Finaltabelle.GROESSEN.stream().filter(g -> g >= schuetzen).findFirst().map(g -> Math.min(g, geplant)).orElse(geplant);
    }

    /** Größe eines erstellten Baums: doppelt so viele Plätze wie Matches in Runde 1. */
    private static int groesse(Klasse k, List<Finalmatch> alle) {
        long erste = alle.stream().filter(m -> m.getRunde() == 1).count();
        return erste == 0 ? k.getFinalEinzel() : (int) (2 * erste);
    }

    private static String nichtBereit(GleichstandService.KlassenStand stand) {
        if (stand == null) return "Für diese Klasse ist kein Finale vorgesehen.";
        if (!stand.vollstaendig()) return "Es fehlen noch " + stand.fehlend() + " Ergebnisse aus der Qualifikation.";
        if (stand.faelle().stream().anyMatch(f -> !f.erledigt())) return "Erst die Gleichstände klären (Station 6).";
        return null;
    }

    private static Matchformat format(Klasse k) {
        return Finalbaum.einzelformat(k.getBogenart());
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
