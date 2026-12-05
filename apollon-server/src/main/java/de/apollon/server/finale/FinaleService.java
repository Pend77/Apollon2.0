package de.apollon.server.finale;

import de.apollon.domain.finale.Finalbaum;
import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Matchwertung;
import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.finale.Teamfinale;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.ergebnis.Teamauswertung;
import de.apollon.server.gleichstand.GleichstandService;
import de.apollon.server.teilnehmer.Mannschaft;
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

/**
 * Wizard 7 "Finale": Finalbaum je Klasse nach Finaltabelle der SpO, Eingabe Passe für Passe.
 * Neben dem Einzel auch Mannschafts- und Mixed-Finale im Freien (SpO 6.5.3.3, docs/02_Wizards.md W7).
 */
@Service
@Transactional
public class FinaleService {

    /**
     * Eine Seite eines Matches.
     *
     * @param id         Teilnehmer-ID beim Einzel, Mannschafts-ID bei Mannschaft und Mixed
     * @param mitglieder bei Mannschaft und Mixed die Namen der Mitglieder, sonst leer
     * @param nation     Land nach IOC beim Einzel eines internationalen Turniers (07 C5), sonst null
     */
    public record Seitendaten(Long id, String name, String verein, Integer setz, List<String> mitglieder, String nation) {
    }

    /** @param stechenA Pfeile im Stechen je Teammitglied (SpO 6.5.3.3.8), beim Einzel leer */
    public record MatchDaten(long id, int runde, int nummer, Integer scheibe, Seitendaten a, Seitendaten b,
                             List<Integer> passenA, List<Integer> passenB, Matchwertung.Status status,
                             int punkteA, int punkteB, Seite sieger, boolean bereit, boolean freilos, int version,
                             List<Integer> stechenA, List<Integer> stechenB, int maxPassen, int maxProPasse) {
    }

    public record Runde(int runde, String name, List<MatchDaten> matches) {
    }

    /** @param id Teilnehmer-ID beim Einzel, Mannschafts-ID bei Mannschaft und Mixed */
    public record Endplatz(int platz, long id, String name, String verein) {
    }

    /**
     * @param stechenPfeile Pfeile je Team im Stechen (Mannschaft 3, Mixed 2), beim Einzel 0
     * @param maxPassen     Passen bzw. Ziele in der ersten Runde, Finalrunden siehe MatchDaten
     * @param parcours      true im Feld und 3D (World Archery): eine Passe ist ein Ziel
     */
    public record KlassenFinale(int nummer, String name, Wettbewerb wettbewerb, int groesse, boolean satzsystem,
                                int pfeileProPasse, int maxPassen, int stechenPfeile, boolean erstellt, String nichtBereit,
                                List<Runde> runden, List<Endplatz> platzierung, boolean fertig, String hinweis,
                                boolean parcours) {
    }

    /** Wer in der Setzliste steht: ein Teilnehmer oder eine Mannschaft. */
    private record Gegner(Teilnehmer teilnehmer, Mannschaft mannschaft) {
    }

    private final TurnierRepository turniere;
    private final FinalmatchRepository matches;
    private final Auswertung auswertung;
    private final Teamauswertung teams;
    private final GleichstandService gleichstaende;
    private final de.apollon.server.protokoll.AenderungService protokoll;

    /**
     * Eine Runde für die Laufleiste des Monitors (07 C4).
     *
     * @param name     „Recurve Herren“ oder „Recurve Herren, Mixed“
     * @param runde    Rundenname nach {@link Finalbaum#medaillenname}
     * @param scheiben Scheiben der offenen Matches
     * @param beginn   bei einer laufenden Runde die erste Passe, sonst ab wann die Runde geschossen werden kann
     * @param laeuft   true, wenn schon eine Passe der Runde eingetragen ist
     */
    public record LaufendeRunde(String name, Wettbewerb wettbewerb, String runde, List<Integer> scheiben,
                                java.time.LocalDateTime beginn, boolean laeuft) {
    }

    /**
     * Runden, die gerade geschossen werden oder als Nächstes dran sind, je Klasse und Wettbewerb (07 C4). Dran ist die
     * früheste Runde mit einem offenen Match, in dem beide Seiten feststehen. Gold und Bronze zählen zusammen.
     * Ein Finale, in dem noch keine Passe eingetragen ist, fehlt.
     */
    public List<LaufendeRunde> laufendeRunden(long turnierId) {
        Map<String, List<Finalmatch>> jeFinale = new java.util.LinkedHashMap<>();
        matches.imTurnier(turnierId).stream()
                .sorted(java.util.Comparator.comparing((Finalmatch m) -> m.getKlasse().getNummer()).thenComparing(Finalmatch::getWettbewerb))
                .forEach(m -> jeFinale.computeIfAbsent(m.getKlasse().getId() + "|" + m.getWettbewerb(), k -> new ArrayList<>()).add(m));
        List<LaufendeRunde> out = new ArrayList<>();
        for (List<Finalmatch> ms : jeFinale.values()) {
            if (ms.stream().allMatch(m -> m.getBegonnenAm() == null && m.getPassenA().isEmpty() && m.getPassenB().isEmpty())) continue;
            int groesse = 2 * (int) ms.stream().filter(m -> m.getRunde() == 1).count();
            int letzte = Finalbaum.runden(groesse);
            java.util.function.ToIntFunction<Finalmatch> stufe = m -> m.getRunde() == 0 ? letzte : m.getRunde();
            List<Finalmatch> offen = ms.stream().filter(m -> m.getSieger() == null && m.hatA() && m.hatB()).toList();
            if (offen.isEmpty()) continue;
            int jetzt = offen.stream().mapToInt(stufe).min().orElseThrow();
            Finalmatch erstes = ms.getFirst();
            String name = erstes.getKlasse().getName()
                    + (erstes.getWettbewerb() == Wettbewerb.EINZEL ? "" : ", " + erstes.getWettbewerb().bezeichnung());
            java.time.LocalDateTime ab = ms.stream().filter(m -> stufe.applyAsInt(m) == jetzt - 1)
                    .map(Finalmatch::getEntschiedenAm).filter(java.util.Objects::nonNull).max(java.util.Comparator.naturalOrder()).orElse(null);
            // Bronze (Runde 0) vor Gold
            offen.stream().filter(m -> stufe.applyAsInt(m) == jetzt).map(Finalmatch::getRunde).distinct().sorted().forEach(r -> {
                List<Finalmatch> inRunde = offen.stream().filter(m -> m.getRunde() == r).toList();
                List<Finalmatch> ganzeRunde = ms.stream().filter(m -> m.getRunde() == r).toList();
                java.time.LocalDateTime begonnen = ganzeRunde.stream().map(Finalmatch::getBegonnenAm).filter(java.util.Objects::nonNull)
                        .min(java.util.Comparator.naturalOrder()).orElse(null);
                boolean laeuft = begonnen != null || ganzeRunde.stream().anyMatch(m -> !m.getPassenA().isEmpty() || !m.getPassenB().isEmpty());
                out.add(new LaufendeRunde(name, erstes.getWettbewerb(), Finalbaum.medaillenname(groesse, r),
                        inRunde.stream().map(Finalmatch::getScheibe).filter(java.util.Objects::nonNull).sorted().toList(),
                        laeuft ? begonnen : ab, laeuft));
            });
        }
        return out;
    }

    /** "Recurve Herren, Mixed, Runde 2 Match 3" */
    private static String matchName(Finalmatch m) {
        return m.getKlasse().getName() + (m.getWettbewerb() == Wettbewerb.EINZEL ? "" : ", " + m.getWettbewerb().bezeichnung())
                + (m.getRunde() == 0 ? ", Bronze" : ", Runde " + m.getRunde() + " Match " + m.getNummer());
    }

    private static String gegner(Teilnehmer x, de.apollon.server.teilnehmer.Mannschaft mannschaft) {
        if (mannschaft != null) return mannschaft.getName();
        return x == null ? "frei" : x.anzeigename();
    }

    /** "Müller 28 27 gegen Becker 26 29, Stechen A". null, solange nichts eingetragen ist. */
    private static String matchstand(Finalmatch m) {
        if (m.getPassenA().isEmpty() && m.getPassenB().isEmpty()) return null;
        String s = gegner(m.getTeilnehmerA(), m.getMannschaftA()) + " " + passen(m.getPassenA()) + " gegen "
                + gegner(m.getTeilnehmerB(), m.getMannschaftB()) + " " + passen(m.getPassenB());
        if (m.getStechenSieger() != null) s += ", Stechen gewinnt " + (m.getStechenSieger() == Seite.A
                ? gegner(m.getTeilnehmerA(), m.getMannschaftA()) : gegner(m.getTeilnehmerB(), m.getMannschaftB()));
        return s;
    }

    private static String passen(List<Integer> p) {
        return p.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(" "));
    }

    public FinaleService(TurnierRepository turniere, FinalmatchRepository matches, Auswertung auswertung,
                         Teamauswertung teams, GleichstandService gleichstaende,
                         de.apollon.server.protokoll.AenderungService protokoll) {
        this.protokoll = protokoll;
        this.turniere = turniere;
        this.matches = matches;
        this.auswertung = auswertung;
        this.teams = teams;
        this.gleichstaende = gleichstaende;
    }

    private static String schluessel(int klasse, Wettbewerb w) {
        return klasse + "|" + w;
    }

    @Transactional(readOnly = true)
    public List<KlassenFinale> uebersicht(long turnierId) {
        Turnier t = turnier(turnierId);
        if (!t.isFinale() || !t.runde().finaleMoeglich()) return List.of();
        Map<String, GleichstandService.KlassenStand> staende = new HashMap<>();
        List<GleichstandService.KlassenStand> alle = gleichstaende.uebersicht(turnierId).klassen();
        alle.forEach(k -> staende.put(schluessel(k.nummer(), k.wettbewerb()), k));
        List<KlassenFinale> out = new ArrayList<>();
        for (Klasse k : t.getKlassen()) {
            // DBSV Parcours: nur das Finale aller Bogenklassen (kommt unten als eigener Wettbewerb)
            if (k.getFinalEinzel() <= 0 || t.gesamtfinale()) continue;
            GleichstandService.KlassenStand stand = staende.get(schluessel(k.getNummer(), Wettbewerb.EINZEL));
            // Das Büro hat in Wizard 6 "kein Finale" gewählt, oder es sind zu wenige Schützen da
            if (stand != null && stand.vollstaendig() && !stand.groesseFrage() && stand.finalgroesse() == 0) continue;
            out.add(klasse(t, k, Wettbewerb.EINZEL, stand));
        }
        for (GleichstandService.KlassenStand stand : alle) {
            if (stand.wettbewerb() == Wettbewerb.EINZEL) continue;
            // Unter 4 gewerteten Mannschaften gibt es kein Finale
            if (stand.vollstaendig() && stand.finalgroesse() == 0) continue;
            out.add(klasse(t, t.klasse(stand.nummer()), stand.wettbewerb(), stand));
        }
        return out;
    }

    /** Einzelfinale erstellen. */
    public List<KlassenFinale> erstellen(long turnierId, int klasseNummer) {
        return erstellen(turnierId, klasseNummer, Wettbewerb.EINZEL);
    }

    /** Erstellt den Finalbaum aus der Setzliste. Voraussetzung: alle Ergebnisse da, Gleichstände geklärt. */
    public List<KlassenFinale> erstellen(long turnierId, int klasseNummer, Wettbewerb w) {
        Wettbewerb wb = w == null ? Wettbewerb.EINZEL : w;
        Turnier t = turnier(turnierId);
        Klasse k = t.klasse(klasseNummer);
        gleichstaende.ueberholteZuruecksetzen(turnierId, klasseNummer, wb);
        GleichstandService.KlassenStand stand = gleichstaende.uebersicht(turnierId).klassen().stream()
                .filter(x -> x.nummer() == klasseNummer && x.wettbewerb() == wb).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("In " + k.getName() + " wird kein "
                        + (wb == Wettbewerb.EINZEL ? "Finale" : wb.bezeichnung() + "-Finale") + " geschossen."));
        String grund = nichtBereit(stand);
        if (grund != null) throw new IllegalArgumentException(grund);
        List<Finalmatch> alt = matches.derKlasse(k.getId(), wb);
        if (alt.stream().anyMatch(Finalmatch::begonnen)) {
            throw new IllegalArgumentException("Das Finale von " + stand.name() + " hat schon begonnen.");
        }
        protokoll.protokolliere(t, de.apollon.domain.protokoll.Aenderungsart.FINALE, k.getId(), stand.name(), null,
                "Finalbaum", alt.isEmpty() ? null : "bisheriger Finalbaum", "neu erstellt");
        matches.deleteAll(alt);
        matches.flush();

        int groesse = stand.finalgroesse();
        if (groesse <= 0) {
            throw new IllegalArgumentException(wb == Wettbewerb.EINZEL
                    ? "In " + k.getName() + " wird kein Finale geschossen."
                    : wb == Wettbewerb.GESAMT ? "Für ein Finale braucht es mindestens 4 Schützen ab U18."
                    : "Für ein Finale in " + stand.name() + " braucht es mindestens 4 gewertete Mannschaften.");
        }
        Map<Integer, Gegner> setzliste = setzliste(t, k, wb, groesse);
        int runden = Finalbaum.runden(groesse);
        Map<String, Finalmatch> baum = new HashMap<>();
        for (int r = 1; r <= runden; r++) {
            for (int n = 1; n <= Finalbaum.matches(groesse, r); n++) {
                Finalmatch m = new Finalmatch(t, k, wb, r, n, r == 1 ? null : n);
                baum.put(r + "|" + n, matches.save(m));
            }
        }
        if (runden >= 2) baum.put("0|1", matches.save(new Finalmatch(t, k, wb, 0, 1, 2)));

        for (Finaltabelle.Paarung p : Finaltabelle.ersteRunde(groesse, setzliste.size())) {
            Finalmatch m = baum.get("1|" + p.scheibe());
            setzen(m, Seite.A, setzliste.get(p.setzOben()), p.setzOben());
            setzen(m, Seite.B, setzliste.get(p.setzUnten()), p.setzUnten());
            m.scheibeSetzen(p.scheibe());
            // Freilos: der vorhandene Gegner kommt ohne Match weiter
            if (p.freilos() && m.hatA()) {
                m.setSieger(Seite.A);
                weitergeben(groesse, m, baum);
            }
        }
        return uebersicht(turnierId);
    }

    private static void setzen(Finalmatch m, Seite s, Gegner g, int setz) {
        Integer position = setz == 0 ? null : setz;
        if (g != null && g.mannschaft() != null) {
            if (s == Seite.A) m.setA(g.mannschaft(), position);
            else m.setB(g.mannschaft(), position);
        } else {
            Teilnehmer x = g == null ? null : g.teilnehmer();
            if (s == Seite.A) m.setA(x, position);
            else m.setB(x, position);
        }
    }

    /** Einzel: Speichert die Passen, im Stechen entscheidet "Wessen Pfeil liegt näher am Zentrum?". */
    public List<KlassenFinale> passen(long turnierId, long matchId, List<Integer> passenA, List<Integer> passenB,
                                      Seite stechenSieger, int version) {
        return passen(turnierId, matchId, passenA, passenB, stechenSieger, null, null, version);
    }

    /**
     * Speichert die Passen eines Matches. Ist es entschieden, rückt der Sieger in die nächste Runde.
     *
     * @param stechenSieger beim Einzel der Sieger des Stechens, bei Teams wessen Pfeil näher am Zentrum liegt
     *                      (nur bei gleicher Summe nötig)
     * @param stechenA      bei Teams die Pfeile im Stechen je Mitglied (SpO 6.5.3.3.8)
     */
    public List<KlassenFinale> passen(long turnierId, long matchId, List<Integer> passenA, List<Integer> passenB,
                                      Seite stechenSieger, List<Integer> stechenA, List<Integer> stechenB, int version) {
        Finalmatch m = matches.findByIdAndTurnierId(matchId, turnierId)
                .orElseThrow(() -> new IllegalArgumentException("Dieses Match gibt es nicht."));
        if (m.getVersion() != version) throw new ObjectOptimisticLockingFailureException(Finalmatch.class, matchId);
        if (!m.hatA() || !m.hatB()) {
            throw new IllegalArgumentException("Für dieses Match stehen noch nicht beide Gegner fest.");
        }
        Klasse k = m.getKlasse();
        Wettbewerb w = m.getWettbewerb();
        List<Finalmatch> alle = matches.derKlasse(k.getId(), w);
        if (alle.stream().noneMatch(Finalmatch::begonnen)) {
            // Erstes Match: Die Setzliste muss noch stimmen (wurde ein Ergebnis nach Stechen oder Los geändert?)
            String grund = gleichstaende.uebersicht(turnierId).klassen().stream()
                    .filter(x -> x.nummer() == k.getNummer() && x.wettbewerb() == w)
                    .findFirst().map(FinaleService::nichtBereit).orElse(null);
            if (grund != null) throw new IllegalArgumentException(grund);
        }
        int groesse = groesse(k, alle);
        Map<String, Finalmatch> baum = new HashMap<>();
        alle.forEach(x -> baum.put(x.getRunde() + "|" + x.getNummer(), x));
        Seite alterSieger = m.getSieger();
        if (alterSieger != null && folgematchBegonnen(groesse, m, baum)) {
            throw new IllegalArgumentException("Das nächste Match hat schon begonnen. Dieses Ergebnis lässt sich nicht mehr ändern.");
        }
        Matchformat f = format(k, w);
        boolean finalrunde = finalrunde(groesse, m.getRunde());
        boolean gleichNachPassen = Matchwertung.werte(f, finalrunde, passenA, passenB, null).status() == Matchwertung.Status.STECHEN_NOETIG;
        Seite stechen = stechenSieger;
        boolean mitPfeilen = w != Wettbewerb.EINZEL && gleichNachPassen && stechenA != null && !stechenA.isEmpty();
        if (mitPfeilen) {
            stechen = Teamfinale.stechen(w, stechenA, stechenB == null ? List.of() : stechenB, stechenSieger);
            if (stechen == null) {
                throw new IllegalArgumentException("Beide Teams haben im Stechen gleich viele Ringe. Wessen Pfeil liegt näher am Zentrum?");
            }
        }
        Matchwertung.Matchstand s = Matchwertung.werte(f, finalrunde, passenA, passenB, stechen);
        boolean entschieden = s.status() == Matchwertung.Status.ENTSCHIEDEN;
        String vorher = matchstand(m);
        m.setPassen(passenA, passenB, entschieden ? stechen : null);
        protokoll.protokolliere(turnier(turnierId), de.apollon.domain.protokoll.Aenderungsart.FINALE, m.getId(),
                matchName(m), null, "Passen", vorher, matchstand(m));
        m.setStechenPfeile(entschieden && mitPfeilen ? stechenA : null, entschieden && mitPfeilen ? stechenB : null);
        m.setSieger(s.sieger());
        if (alterSieger != null && alterSieger != s.sieger()) {
            zuruecknehmen(groesse, m, baum);
        }
        if (s.sieger() != null) weitergeben(groesse, m, baum);
        return uebersicht(turnierId);
    }

    /** Plätze aus dem Einzelfinale je Teilnehmer, für die Ergebnisliste. Leer, solange das Finale nicht fertig ist. */
    @Transactional(readOnly = true)
    public Map<Long, Integer> finalPlaetze(Klasse k) {
        return finalPlaetze(k, Wettbewerb.EINZEL);
    }

    /** Plätze aus dem Finale je Teilnehmer oder Mannschaft. Leer, solange das Finale nicht fertig ist. */
    @Transactional(readOnly = true)
    public Map<Long, Integer> finalPlaetze(Klasse k, Wettbewerb w) {
        List<Finalmatch> alle = matches.derKlasse(k.getId(), w);
        int groesse = groesse(k, alle);
        Map<Long, Integer> out = new HashMap<>();
        boolean fertig = alle.stream().filter(m -> m.getRunde() == Finalbaum.runden(groesse) || m.getRunde() == 0)
                .allMatch(m -> m.getSieger() != null) && !alle.isEmpty();
        if (fertig) platzierung(groesse, alle).forEach(p -> out.put(p.id(), p.platz()));
        return out;
    }

    private void weitergeben(int groesse, Finalmatch m, Map<String, Finalmatch> baum) {
        Finalbaum.Ziel z = Finalbaum.sieger(groesse, m.getRunde(), m.getNummer());
        if (z != null) baum.get(z.runde() + "|" + z.nummer()).uebernehmen(z.seite(), m, true);
        Finalbaum.Ziel v = Finalbaum.verlierer(groesse, m.getRunde(), m.getNummer());
        if (v != null && baum.containsKey("0|1")) baum.get("0|1").uebernehmen(v.seite(), m, false);
    }

    private void zuruecknehmen(int groesse, Finalmatch m, Map<String, Finalmatch> baum) {
        Finalbaum.Ziel z = Finalbaum.sieger(groesse, m.getRunde(), m.getNummer());
        if (z != null) baum.get(z.runde() + "|" + z.nummer()).uebernehmen(z.seite(), null, true);
        Finalbaum.Ziel v = Finalbaum.verlierer(groesse, m.getRunde(), m.getNummer());
        if (v != null && baum.containsKey("0|1")) baum.get("0|1").uebernehmen(v.seite(), null, false);
    }

    private boolean folgematchBegonnen(int groesse, Finalmatch m, Map<String, Finalmatch> baum) {
        Finalbaum.Ziel z = Finalbaum.sieger(groesse, m.getRunde(), m.getNummer());
        Finalbaum.Ziel v = Finalbaum.verlierer(groesse, m.getRunde(), m.getNummer());
        return (z != null && baum.get(z.runde() + "|" + z.nummer()).begonnen())
                || (v != null && baum.containsKey("0|1") && baum.get("0|1").begonnen());
    }

    /** Setzposition aus der Qualifikation: Platz in der Rangliste, bei Gleichheit nach Los (SpO 6.4.3.1.1). */
    private Map<Integer, Gegner> setzliste(Turnier t, Klasse k, Wettbewerb w, int groesse) {
        Map<Integer, Gegner> out = new HashMap<>();
        Map<Long, Auswertung.Stand> staende = auswertung.staende(t.getId());
        if (w == Wettbewerb.GESAMT) {
            // Über alle Bogenklassen nach Bogenfaktor (DBSV WKO 7.5)
            List<Auswertung.Stand> setz = de.apollon.server.ergebnis.Gesamtfinale.stand(t, staende).setzliste();
            for (int i = 0; i < Math.min(groesse, setz.size()); i++) out.put(i + 1, new Gegner(setz.get(i).teilnehmer(), null));
            return out;
        }
        if (w == Wettbewerb.EINZEL) {
            auswertung.rangliste(t, k, staende, true).stream()
                    .filter(r -> r.platzierung().setzposition() != null && r.platzierung().setzposition() <= groesse)
                    .forEach(r -> out.put(r.platzierung().setzposition(), new Gegner(r.stand().teilnehmer(), null)));
            return out;
        }
        Teamauswertung.Wettkampf wk = teams.wettkampf(t, k, w, staende).orElseThrow();
        Map<String, Mannschaft> nachId = new HashMap<>();
        wk.teams().forEach(x -> nachId.put(x.id(), x.mannschaft()));
        Teamauswertung.rangliste(t, wk, Teamauswertung.ueberholt(wk)).stream()
                .filter(p -> p.setzposition() != null && p.setzposition() <= groesse)
                .forEach(p -> out.put(p.setzposition(), new Gegner(null, nachId.get(p.eintrag().id()))));
        return out;
    }

    /** Matchformat der Bogenklasse nach dem Regelwerk des Turniers. */
    private static Matchformat format(Klasse k, Wettbewerb w) {
        Turnier t = k.getTurnier();
        return t.regeln().matchformat(t.runde(), k.kennung().bogenklasse(), w);
    }

    private KlassenFinale klasse(Turnier t, Klasse k, Wettbewerb w, GleichstandService.KlassenStand stand) {
        Matchformat f = format(k, w);
        List<Finalmatch> alle = matches.derKlasse(k.getId(), w);
        int groesse = alle.isEmpty() && stand != null && w != Wettbewerb.EINZEL ? stand.finalgroesse() : groesse(k, alle);
        List<Runde> runden = new ArrayList<>();
        if (!alle.isEmpty()) {
            for (int r = 1; r <= Finalbaum.runden(groesse); r++) runden.add(runde(groesse, r, alle, f));
            if (alle.stream().anyMatch(m -> m.getRunde() == 0)) runden.add(runde(groesse, 0, alle, f));
        }
        List<Endplatz> platzierung = platzierung(groesse, alle);
        Optional<Finalmatch> finale = alle.stream().filter(m -> m.getRunde() == Finalbaum.runden(groesse)).findFirst();
        Optional<Finalmatch> bronze = alle.stream().filter(m -> m.getRunde() == 0).findFirst();
        boolean fertig = finale.map(m -> m.getSieger() != null).orElse(false) && bronze.map(m -> m.getSieger() != null).orElse(true);
        String name = stand != null ? stand.name() : k.getName();
        return new KlassenFinale(k.getNummer(), name, w, groesse, f.satzsystem(), f.pfeileProPasse(), f.maxPassen(),
                w == Wettbewerb.EINZEL || w == Wettbewerb.GESAMT ? 0 : Teamfinale.mitglieder(w), !alle.isEmpty(), nichtBereit(stand), runden,
                platzierung, fertig, stand == null ? null : stand.hinweis(), f.parcours());
    }

    private Runde runde(int groesse, int r, List<Finalmatch> alle, Matchformat f) {
        return new Runde(r, Finalbaum.rundenname(groesse, r), alle.stream().filter(m -> m.getRunde() == r)
                .sorted(Comparator.comparingInt(Finalmatch::getNummer)).map(m -> daten(m, f, finalrunde(groesse, r))).toList());
    }

    /** Halbfinale, Finale und Platz 3. Dort schießen Feld und 3D (World Archery) 4 statt 6 Ziele. */
    static boolean finalrunde(int groesse, int runde) {
        return runde == 0 || runde >= Finalbaum.runden(groesse) - 1;
    }

    private static MatchDaten daten(Finalmatch m, Matchformat f, boolean finalrunde) {
        boolean bereit = m.hatA() && m.hatB();
        boolean freilos = m.getRunde() == 1 && m.getSieger() != null && !m.hatB();
        Matchwertung.Matchstand s = bereit
                ? Matchwertung.werte(f, finalrunde, m.getPassenA(), m.getPassenB(), m.getStechenSieger())
                : new Matchwertung.Matchstand(freilos ? Matchwertung.Status.ENTSCHIEDEN : Matchwertung.Status.LAEUFT, 0, 0, 0, m.getSieger());
        return new MatchDaten(m.getId(), m.getRunde(), m.getNummer(), m.getScheibe(),
                seite(m.getTeilnehmerA(), m.getMannschaftA(), m.getSetzA()),
                seite(m.getTeilnehmerB(), m.getMannschaftB(), m.getSetzB()), m.getPassenA(), m.getPassenB(), s.status(),
                s.punkteA(), s.punkteB(), m.getSieger(), bereit, freilos, m.getVersion(), m.getStechenA(), m.getStechenB(),
                f.maxPassen(finalrunde), f.pfeileProPasse() * f.maxProPfeil());
    }

    private static Seitendaten seite(Teilnehmer t, Mannschaft m, Integer setz) {
        if (m != null) {
            return new Seitendaten(m.getId(), m.getName(), m.getVerein() == null ? null : m.getVerein().getName(), setz,
                    m.getMitglieder().stream().map(Teilnehmer::anzeigename).toList(), null);
        }
        return t == null ? null : new Seitendaten(t.getId(), t.anzeigename(), t.getSchuetze().vereinsname(), setz, List.of(),
                t.getTurnier().nation(t.getSchuetze()));
    }

    private static List<Endplatz> platzierung(int groesse, List<Finalmatch> alle) {
        List<Endplatz> out = new ArrayList<>();
        int letzte = alle.isEmpty() ? 0 : Finalbaum.runden(groesse);
        for (Finalmatch m : alle) {
            if (m.getSieger() == null) continue;
            if (m.getRunde() == letzte) out.add(endplatz(1, m, true));
            if (m.getRunde() == 0) out.add(endplatz(3, m, true));
            boolean halbfinale = m.getRunde() == letzte - 1 && alle.stream().anyMatch(x -> x.getRunde() == 0);
            boolean hatVerlierer = m.verliererTeilnehmer() != null || m.verliererMannschaft() != null;
            if (hatVerlierer && !halbfinale) out.add(endplatz(Finalbaum.platzVerlierer(groesse, m.getRunde()), m, false));
        }
        out.sort(Comparator.comparingInt(Endplatz::platz));
        return out;
    }

    private static Endplatz endplatz(int platz, Finalmatch m, boolean sieger) {
        Mannschaft team = sieger ? m.siegerMannschaft() : m.verliererMannschaft();
        if (team != null) {
            return new Endplatz(platz, team.getId(), team.getName(), team.getVerein() == null ? null : team.getVerein().getName());
        }
        Teilnehmer t = sieger ? m.siegerTeilnehmer() : m.verliererTeilnehmer();
        return new Endplatz(platz, t.getId(), t.anzeigename(), t.getSchuetze().vereinsname());
    }

    /** Größe eines erstellten Baums: doppelt so viele Plätze wie Matches in Runde 1. */
    private static int groesse(Klasse k, List<Finalmatch> alle) {
        long erste = alle.stream().filter(m -> m.getRunde() == 1).count();
        return erste == 0 ? k.getFinalEinzel() : (int) (2 * erste);
    }

    private static String nichtBereit(GleichstandService.KlassenStand stand) {
        if (stand == null) return "Für diese Klasse ist kein Finale vorgesehen.";
        if (!stand.vollstaendig()) return "Es fehlen noch " + stand.fehlend() + " Ergebnisse aus der Qualifikation.";
        if (stand.gesperrt() != null && !stand.finaleBegonnen()) return stand.gesperrt();
        if (stand.hinweis() != null && !stand.finaleBegonnen()) return stand.hinweis() + " Danach das Finale neu erstellen.";
        if (stand.groesseFrage()) return "Erst in Station 6 entscheiden, ob mit nur " + stand.schuetzen() + " Schützen ein Finale geschossen wird.";
        if (stand.faelle().stream().anyMatch(f -> !f.erledigt())) return "Erst die Gleichstände klären (Station 6).";
        return null;
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
