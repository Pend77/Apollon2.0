package de.apollon.server.finale;

import de.apollon.domain.finale.Finalbaum;
import de.apollon.domain.finale.Finalfreigabe;
import de.apollon.domain.finale.Matchstatus;
import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.finale.Freilose;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Matchwertung;
import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.ergebnis.Teamauswertung;
import de.apollon.server.gleichstand.GleichstandService;
import de.apollon.server.protokoll.Aenderungskontext;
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
     * @param vereinszusatz Vereine eines Mixed-Teams, wenn sein Name sie nicht nennt (04 Nr. 90), sonst null
     */
    public record Seitendaten(Long id, String name, String verein, Integer setz, List<String> mitglieder, String nation,
                              String vereinszusatz) {
    }

    /**
     * @param stechenA    Pfeile im Stechen je Teammitglied (SpO 6.5.3.3.8), beim Einzel leer
     * @param zettel      Status nach Zettel und Unterschriften (07 D3)
     * @param zettelText  der Status als Wort für die Oberfläche
     * @param erfassung   PFEILE oder SUMMEN
     * @param freigabe    warum das Match noch nicht beginnen darf, sonst null
     * @param aFest       Seite A kommt aus einem amtlichen Match (oder aus der Setzliste). Nur dann steht ihr Name auf
     *                    dem Finalzettel der nächsten Runde
     * @param zettelHinweis Hinweis für das Büro, z. B. wenn der Zettel einen anderen Sieger ergibt als das Tablet
     * @param siegerStrittig der Zettel ändert den Sieger, das nächste Match hat aber schon begonnen
     * @param freilos     es kann keinen Gegner geben, der Vorhandene kommt ohne Match weiter
     * @param entfallen   auf keine Seite kann jemand kommen
     * @param nichtAngetreten wer nicht angetreten ist, sonst null. Der andere hat ohne Zettel gewonnen
     */
    public record MatchDaten(long id, int runde, int nummer, Integer scheibe, Seitendaten a, Seitendaten b,
                             List<Integer> passenA, List<Integer> passenB, Matchwertung.Status status,
                             int punkteA, int punkteB, Seite sieger, boolean bereit, boolean freilos, int version,
                             List<Integer> stechenA, List<Integer> stechenB, int maxPassen, int maxProPasse,
                             Matchstatus zettel, String zettelText, Finalmatch.Erfassung erfassung, String freigabe,
                             boolean aFest, boolean bFest, boolean unterschriftA, boolean unterschriftB,
                             boolean unterschriftSchreiber, String zettelHinweis, boolean siegerStrittig,
                             boolean entfallen, Seite nichtAngetreten) {

        /** Ein Match ohne Zettel: elektronisch entschieden, aber im Büro noch nicht erfasst. */
        public boolean ohneZettel() {
            return zettel == Matchstatus.VORLAEUFIG;
        }

        /** Hier wird geschossen, also gibt es auch einen Finalzettel. */
        public boolean mitZettel() {
            return !freilos && !entfallen && nichtAngetreten == null;
        }
    }

    /**
     * @param zettelBereit alle Matches, aus denen diese Runde kommt, sind amtlich. Erst dann bietet W7 ihre Finalzettel
     *                     mit Namen an (07 D2 Punkt 7, D3)
     */
    public record Runde(int runde, String name, List<MatchDaten> matches, boolean zettelBereit) {
    }

    /** Geplante Uhrzeit einer Runde, „14:30“ oder null (13 B5). Gibt es schon, bevor der Finalbaum erstellt ist. */
    public record Rundenzeit(int runde, String name, String uhrzeit) {
    }

    /**
     * @param id Teilnehmer-ID beim Einzel, Mannschafts-ID bei Mannschaft und Mixed
     * @param vereinszusatz wie bei {@link Seitendaten}
     */
    public record Endplatz(int platz, long id, String name, String verein, String vereinszusatz) {
    }

    /**
     * @param stechenPfeile Pfeile je Team im Stechen (Mannschaft 3, Mixed 2), beim Einzel 0
     * @param maxPassen     Passen bzw. Ziele in der ersten Runde, Finalrunden siehe MatchDaten
     * @param parcours      true im Feld und 3D (World Archery): eine Passe ist ein Ziel
     * @param schuetzen     Schützen oder Teams für die Setzliste, null solange Ergebnisse fehlen. Nur für die leeren Finalzettel
     */
    public record KlassenFinale(int nummer, String name, Wettbewerb wettbewerb, int groesse, boolean satzsystem,
                                int pfeileProPasse, int maxPassen, int stechenPfeile, boolean erstellt, String nichtBereit,
                                List<Runde> runden, List<Endplatz> platzierung, boolean fertig, String hinweis,
                                boolean parcours,
                                @com.fasterxml.jackson.annotation.JsonIgnore Integer schuetzen,
                                @com.fasterxml.jackson.annotation.JsonIgnore List<Rundenzeit> zeiten) {
        /** Geplante Uhrzeit dieser Runde oder null. */
        String uhrzeit(int runde) {
            return zeiten.stream().filter(z -> z.runde() == runde).map(Rundenzeit::uhrzeit)
                    .filter(java.util.Objects::nonNull).findFirst().orElse(null);
        }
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
    private final FinalpfeilRepository pfeile;
    private final Finalzeiten zeiten;

    /**
     * Eine Runde für die Laufleiste des Monitors (07 C4).
     *
     * @param name     „Recurve Herren“ oder „Recurve Mixed“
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
     * Ein Finale, in dem noch keine Passe eingetragen ist, fehlt. Ohne Gegner gibt es nichts zu schießen, ein Freilos fehlt.
     */
    public List<LaufendeRunde> laufendeRunden(long turnierId) {
        return laufendeRunden(turnierId, null);
    }

    /**
     * Gehört dieses Finale zu einer der Klassen? Ein Mixed-Finale hängt an der Klasse der Männer und gehört auch zu der der
     * Frauen, ein Mannschaftsfinale zu allen Klassen seiner Mannschaftsgruppe, das Gesamtfinale zu jeder.
     */
    public static boolean betrifft(Klasse anker, Wettbewerb w, java.util.Collection<Klasse> klassen) {
        Turnier t = anker.getTurnier();
        return klassen.stream().anyMatch(k -> switch (w) {
            case EINZEL -> k.getNummer() == anker.getNummer();
            case MIXED -> k.gleicheGruppe(anker);
            case MANNSCHAFT -> t.mannschaftsgruppe(k).equals(t.mannschaftsgruppe(anker));
            case GESAMT -> true;
        });
    }

    /** @param klassen nur Finals dieser Klassen, null = alle */
    public List<LaufendeRunde> laufendeRunden(long turnierId, java.util.Collection<Klasse> klassen) {
        Map<String, List<Finalmatch>> jeFinale = new java.util.LinkedHashMap<>();
        matches.imTurnier(turnierId).stream().filter(m -> klassen == null || betrifft(m.getKlasse(), m.getWettbewerb(), klassen))
                .sorted(java.util.Comparator.comparing((Finalmatch m) -> m.getKlasse().getNummer()).thenComparing(Finalmatch::getWettbewerb))
                .forEach(m -> jeFinale.computeIfAbsent(m.getKlasse().getId() + "|" + m.getWettbewerb(), k -> new ArrayList<>()).add(m));
        List<LaufendeRunde> out = new ArrayList<>();
        for (List<Finalmatch> ms : jeFinale.values()) {
            if (ms.stream().noneMatch(Finalmatch::begonnen)) continue;
            int groesse = 2 * (int) ms.stream().filter(m -> m.getRunde() == 1).count();
            int letzte = Finalbaum.runden(groesse);
            java.util.function.ToIntFunction<Finalmatch> stufe = m -> m.getRunde() == 0 ? letzte : m.getRunde();
            List<Finalmatch> offen = ms.stream().filter(m -> m.getSieger() == null && m.hatA() && m.hatB()).toList();
            if (offen.isEmpty()) continue;
            int jetzt = offen.stream().mapToInt(stufe).min().orElseThrow();
            Finalmatch erstes = ms.getFirst();
            String name = Teamauswertung.name(erstes.getKlasse(), erstes.getWettbewerb());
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

    /** „Recurve Mixed, Runde 2 Match 3“ */
    static String matchName(Finalmatch m) {
        return Teamauswertung.name(m.getKlasse(), m.getWettbewerb())
                + (m.getRunde() == 0 ? ", Bronze" : ", Runde " + m.getRunde() + " Match " + m.getNummer());
    }

    static String gegner(Teilnehmer x, de.apollon.server.teilnehmer.Mannschaft mannschaft) {
        if (mannschaft != null) return mannschaft.getName();
        return x == null ? "frei" : x.anzeigename();
    }

    /** "Müller 28 27 gegen Becker 26 29, Stechen A". null, solange nichts eingetragen ist. */
    static String matchstand(Finalmatch m) {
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
                         de.apollon.server.protokoll.AenderungService protokoll, FinalpfeilRepository pfeile, Finalzeiten zeiten) {
        this.zeiten = zeiten;
        this.pfeile = pfeile;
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

    /** Ein Finale, das vorgesehen, aber nicht zu Ende geschossen ist. */
    public record OffenesFinale(int klasse, Wettbewerb wettbewerb, String name) {
    }

    /**
     * Finals, die beim Abschluss fehlen (14 M22 Fund P1): Dort gelten die Plätze der Qualifikation. Klassen ohne
     * Schützen und Klassen, in denen das Büro kein Finale will, fehlen hier.
     */
    @Transactional(readOnly = true)
    public List<OffenesFinale> offeneFinals(long turnierId) {
        return offene(uebersicht(turnierId), gleichstaende.uebersicht(turnierId).klassen()).stream()
                .map(f -> new OffenesFinale(f.nummer(), f.wettbewerb(), f.name())).toList();
    }

    /** Finals, die noch nicht zu Ende geschossen sind. Wo niemand schießt, gibt es auch nichts zu Ende zu bringen. */
    public static List<KlassenFinale> offene(List<KlassenFinale> finals, List<GleichstandService.KlassenStand> staende) {
        Map<String, Integer> schuetzen = new HashMap<>();
        staende.forEach(k -> schuetzen.put(schluessel(k.nummer(), k.wettbewerb()), k.schuetzen()));
        return finals.stream().filter(f -> !f.fertig()
                && (f.erstellt() || schuetzen.getOrDefault(schluessel(f.nummer(), f.wettbewerb()), 0) > 0)).toList();
    }

    public record Finalzeit(int nummer, Wettbewerb wettbewerb, List<Rundenzeit> zeiten) {
    }

    /** Geplante Uhrzeiten aller Finals des Turniers (13 B5). */
    @Transactional(readOnly = true)
    public List<Finalzeit> uhrzeiten(long turnierId) {
        return uebersicht(turnierId).stream().map(k -> new Finalzeit(k.nummer(), k.wettbewerb(), k.zeiten())).toList();
    }

    /** „Wann beginnt diese Runde?“ (13 B5). Null = keine Angabe. */
    public List<Finalzeit> uhrzeit(long turnierId, int klasse, Wettbewerb w, int runde, java.time.LocalTime uhrzeit) {
        List<KlassenFinale> alle = uebersicht(turnierId);
        KlassenFinale k = alle.stream().filter(x -> x.nummer() == klasse && x.wettbewerb() == w).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Für diese Klasse gibt es kein Finale."));
        if (k.zeiten().stream().noneMatch(z -> z.runde() == runde)) {
            throw new IllegalArgumentException("Diese Runde gibt es in diesem Finale nicht.");
        }
        zeiten.setze(turnier(turnierId).klasse(klasse).getId(), w, Finalbaum.feld(k.groesse(), runde), uhrzeit);
        return uhrzeiten(turnierId);
    }

    private List<Rundenzeit> zeiten(Klasse k, Wettbewerb w, int groesse) {
        if (groesse < 2) return List.of();
        Map<Integer, java.time.LocalTime> gespeichert = zeiten.lese(k.getId(), w);
        List<Integer> runden = new ArrayList<>();
        for (int r = 1; r <= Finalbaum.runden(groesse); r++) runden.add(r);
        // Um Platz 3 meist vor dem Finale
        if (groesse >= 4) runden.add(runden.size() - 1, 0);
        return runden.stream().map(r -> {
            java.time.LocalTime u = gespeichert.get(Finalbaum.feld(groesse, r));
            return new Rundenzeit(r, Finalbaum.rundenname(groesse, r), u == null ? null : u.toString());
        }).toList();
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
        }
        freiloseNachziehen(groesse, baum);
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
        Finalmatch m = match(turnierId, matchId);
        if (m.getVersion() != version) throw new ObjectOptimisticLockingFailureException(Finalmatch.class, matchId);
        pruefeEingabe(m);
        if (m.getErfassung() == Finalmatch.Erfassung.PFEILE && (!pfeile.vom(matchId, Finalmatch.Quelle.TABLET).isEmpty()
                || !pfeile.vom(matchId, Finalmatch.Quelle.ZETTEL).isEmpty())) {
            throw new IllegalArgumentException("Für dieses Match sind schon Pfeile erfasst. Bitte den Zettel Pfeil für Pfeil erfassen.");
        }
        Klasse k = m.getKlasse();
        Wettbewerb w = m.getWettbewerb();
        List<Finalmatch> alle = matches.derKlasse(k.getId(), w);
        int groesse = groesse(k, alle);
        Matchformat f = format(k, w);
        boolean finalrunde = finalrunde(groesse, m.getRunde());
        boolean gleichNachPassen = Matchwertung.werte(f, finalrunde, passenA, passenB, null).status() == Matchwertung.Status.STECHEN_NOETIG;
        Seite stechen = stechenSieger;
        boolean mitPfeilen = w != Wettbewerb.EINZEL && gleichNachPassen && stechenA != null && !stechenA.isEmpty();
        if (mitPfeilen) {
            List<Integer> sb = stechenB == null ? List.of() : stechenB;
            int n = m.getTurnier().regeln().teamgroesse(m.getTurnier().runde(), w);
            if (stechenA.size() != n || sb.size() != n) {
                throw new IllegalArgumentException("Im Stechen schießt jedes Teammitglied einen Pfeil, also " + n + " je Team.");
            }
            stechen = m.getTurnier().regeln().stechregel(m.getTurnier().runde(), w).sieger(stechenA.stream().map(String::valueOf).toList(),
                    sb.stream().map(String::valueOf).toList(), stechenSieger);
            if (stechen == null) {
                throw new IllegalArgumentException("Beide Teams haben im Stechen gleich viele Ringe. Wessen Pfeil liegt näher am Zentrum?");
            }
        }
        Matchwertung.Matchstand s = Matchwertung.werte(f, finalrunde, passenA, passenB, stechen);
        boolean entschieden = s.status() == Matchwertung.Status.ENTSCHIEDEN;
        // „Nur Summen“: Das Büro überträgt die Summen vom Zettel, der Zettel gilt damit als erfasst (07 D3, wie D1)
        m.setErfassung(Finalmatch.Erfassung.SUMMEN);
        if (!m.isZettelErfasst()) m.zettelErfasst(Aenderungskontext.aktuell().geraet());
        ergebnisSetzen(m, passenA, passenB, entschieden ? stechen : null,
                entschieden && mitPfeilen ? stechenA : null, entschieden && mitPfeilen ? stechenB : null,
                s.sieger(), true, null);
        return uebersicht(turnierId);
    }

    Finalmatch match(long turnierId, long matchId) {
        return matches.findByIdAndTurnierId(matchId, turnierId)
                .orElseThrow(() -> new IllegalArgumentException("Dieses Match gibt es nicht."));
    }

    /**
     * Darf in dieses Match eingetragen werden? Beide Gegner stehen fest, die Matches davor sind amtlich (07 D3,
     * 04_Offene_Fragen Nr. 38), das erste Match braucht eine gültige Setzliste, und ein amtliches Match ändert sich nur
     * über „Zettel neu erfassen“.
     */
    void pruefeEingabe(Finalmatch m) {
        if (m.freilos() || m.entfallen()) throw new IllegalArgumentException("In diesem Match gibt es keinen Gegner. Es wird nicht geschossen.");
        if (m.nichtAngetreten() != null) {
            throw new IllegalArgumentException(nichtAngetretenText(m) + " Bitte das erst zurücknehmen.");
        }
        if (!m.hatA() || !m.hatB()) {
            throw new IllegalArgumentException("Für dieses Match stehen noch nicht beide Gegner fest.");
        }
        if (status(m).amtlich()) {
            throw new IllegalArgumentException("Der Zettel dieses Matches ist unterschrieben. Die Ergebnisse lassen sich so "
                    + "nicht mehr ändern. Erst „Zettel neu erfassen“ wählen.");
        }
        Klasse k = m.getKlasse();
        Wettbewerb w = m.getWettbewerb();
        List<Finalmatch> alle = matches.derKlasse(k.getId(), w);
        String frei = freigabe(m, alle);
        if (frei != null) throw new IllegalArgumentException(frei);
        if (alle.stream().noneMatch(Finalmatch::begonnen)) {
            // Erstes Match: Die Setzliste muss noch stimmen (wurde ein Ergebnis nach Stechen oder Los geändert?)
            String grund = gleichstaende.uebersicht(m.getTurnier().getId()).klassen().stream()
                    .filter(x -> x.nummer() == k.getNummer() && x.wettbewerb() == w)
                    .findFirst().map(FinaleService::nichtBereit).orElse(null);
            if (grund != null) throw new IllegalArgumentException(grund);
        }
    }

    /** Grund, warum das Match noch nicht beginnen darf, sonst null (07 D3, {@link Finalfreigabe}). */
    static String freigabe(Finalmatch m, List<Finalmatch> alle) {
        int groesse = groesse(m.getKlasse(), alle);
        Map<String, Finalmatch> baum = baum(alle);
        List<Finalfreigabe.Vorgaenger> v = new ArrayList<>();
        for (Finalmatch x : geschosseneVorgaenger(groesse, m, baum)) {
            v.add(new Finalfreigabe.Vorgaenger(Finalbaum.rundenname(groesse, x.getRunde()) + ", Match " + x.getNummer(),
                    status(groesse, x, baum)));
        }
        return Finalfreigabe.grund(v);
    }

    /** Die Matches davor. Statt eines Freiloses das Match, aus dem der Vorhandene kommt, denn nur dafür gibt es einen Zettel. */
    private static List<Finalmatch> geschosseneVorgaenger(int groesse, Finalmatch m, Map<String, Finalmatch> baum) {
        List<Finalmatch> out = new ArrayList<>();
        for (Finalbaum.Ziel z : Finalbaum.vorgaenger(groesse, m.getRunde(), m.getNummer())) {
            Finalmatch x = baum.get(z.runde() + "|" + z.nummer());
            if (x == null || x.entfallen()) continue;
            if (x.freilos()) out.addAll(geschosseneVorgaenger(groesse, x, baum));
            else out.add(x);
        }
        return out;
    }

    /**
     * Die Matches danach, in die Sieger und Verlierer kommen. Ein Freilos wird übersprungen, dort ist nichts geschossen,
     * es zählt das Match dahinter.
     */
    private static List<Finalmatch> folgematches(int groesse, Finalmatch m, Map<String, Finalmatch> baum) {
        List<Finalmatch> out = new ArrayList<>();
        for (Finalbaum.Ziel z : java.util.Arrays.asList(Finalbaum.sieger(groesse, m.getRunde(), m.getNummer()),
                Finalbaum.verlierer(groesse, m.getRunde(), m.getNummer()))) {
            Finalmatch x = z == null ? null : baum.get(z.runde() + "|" + z.nummer());
            if (x == null || x.entfallen()) continue;
            if (x.freilos()) out.addAll(folgematches(groesse, x, baum));
            else out.add(x);
        }
        return out;
    }

    /** Status eines Matches. Ein Freilos ist so amtlich wie das Match, aus dem der Vorhandene kommt. */
    static Matchstatus status(int groesse, Finalmatch m, Map<String, Finalmatch> baum) {
        if (!m.freilos() || m.getSieger() == null) return m.status(null);
        Finalmatch herkunft = Finalbaum.vorgaenger(groesse, m.getRunde(), m.getNummer()).stream()
                .filter(z -> z.seite() == m.getSieger()).map(z -> baum.get(z.runde() + "|" + z.nummer()))
                .filter(java.util.Objects::nonNull).findFirst().orElse(null);
        return m.status(herkunft == null ? null : status(groesse, herkunft, baum));
    }

    /** Wie {@link #status(int, Finalmatch, Map)}, lädt den Baum selbst. */
    Matchstatus status(Finalmatch m) {
        List<Finalmatch> alle = matches.derKlasse(m.getKlasse().getId(), m.getWettbewerb());
        return status(groesse(m.getKlasse(), alle), m, baum(alle));
    }

    /**
     * Trägt alle Freilose und entfallenen Matches ein ({@link Freilose}) und gibt weiter, wer ohne Gegner ist. Läuft nach
     * jeder Änderung im Baum, so wechselt z. B. der Dritte ohne Gegner von selbst mit.
     *
     * @return Matches, die sich dadurch geändert haben
     */
    private List<Finalmatch> freiloseNachziehen(int groesse, Map<String, Finalmatch> baum) {
        List<Freilose.Erste> erste = new ArrayList<>();
        for (int n = 1; n <= Finalbaum.matches(groesse, 1); n++) {
            Finalmatch m = baum.get("1|" + n);
            // Wo Passen stehen, war jemand da, auch wenn er inzwischen fehlt
            erste.add(new Freilose.Erste(m.hatA() || !m.getPassenA().isEmpty(), m.hatB() || !m.getPassenB().isEmpty()));
        }
        Map<Freilose.Matchplatz, Freilose.Besetzung> besetzung = Freilose.berechne(groesse, erste);
        List<Finalmatch> geaendert = new ArrayList<>();
        // Von vorn nach hinten, das Match um Platz 3 zuletzt
        baum.values().stream().sorted(Comparator.comparingInt((Finalmatch m) -> m.getRunde() == 0 ? Integer.MAX_VALUE : m.getRunde())
                .thenComparingInt(Finalmatch::getNummer)).forEach(m -> {
            Freilose.Besetzung b = besetzung.get(new Freilose.Matchplatz(m.getRunde(), m.getNummer()));
            var ausgang = m.getAusgang();
            Seite sieger = m.getSieger();
            m.setBesetzung(b);
            if (ausgang != m.getAusgang() || sieger != m.getSieger()) geaendert.add(m);
            if (b == Freilose.Besetzung.SPIEL) return;
            if (m.getSieger() == null) zuruecknehmen(groesse, m, baum);
            else weitergeben(groesse, m, baum);
        });
        return geaendert;
    }

    /** Turniere, die {@link #freiloseErgaenzen} beim Start prüft. */
    @Transactional(readOnly = true)
    public List<Long> offeneTurniereMitFinale() {
        return matches.offeneTurniere();
    }

    /**
     * Ergänzt Freilose in Finalbäumen aus älteren Versionen. Dort blieb z. B. das Match um Platz 3 mit nur einem Schützen
     * offen. Ergebnisse, Zettel und Unterschriften bleiben. Ein abgeschlossenes Turnier ändert sich nicht, erst wenn das
     * Büro es wieder öffnet.
     */
    public void freiloseErgaenzen(long turnierId) {
        Turnier t = turnier(turnierId);
        if (t.isAbgeschlossen()) return;
        for (List<Finalmatch> alle : jeFinale(matches.imTurnier(turnierId))) {
            Finalmatch eins = alle.getFirst();
            List<String> neu = freiloseNachziehen(groesse(eins.getKlasse(), alle), baum(alle)).stream().filter(m -> m.getRunde() != 1)
                    .map(m -> matchName(m) + (m.entfallen() ? " entfällt" : " ohne Gegner" + (m.getSieger() == null ? ""
                            : ": " + gegner(m.siegerTeilnehmer(), m.siegerMannschaft())))).toList();
            if (neu.isEmpty()) continue;
            protokoll.protokolliereOhnePruefung(t, de.apollon.domain.protokoll.Aenderungsart.FINALE, eins.getKlasse().getId(),
                    eins.getKlasse().getName(), "Freilose", null, String.join(", ", neu), "Von Apollon ergänzt, niemand muss neu schießen");
        }
    }

    /** Die Matches eines Turniers, getrennt nach Finalbaum. */
    private static java.util.Collection<List<Finalmatch>> jeFinale(List<Finalmatch> imTurnier) {
        return imTurnier.stream().collect(java.util.stream.Collectors.groupingBy(
                m -> m.getKlasse().getId() + "|" + m.getWettbewerb(), java.util.LinkedHashMap::new, java.util.stream.Collectors.toList())).values();
    }

    static String nichtAngetretenText(Finalmatch m) {
        return gegner(m.verliererTeilnehmer(), m.verliererMannschaft()) + " ist nicht angetreten. "
                + gegner(m.siegerTeilnehmer(), m.siegerMannschaft()) + " gewinnt ohne Zettel.";
    }

    /**
     * „Gegner nicht angetreten“: Der Anwesende gewinnt ohne Zettel (World Archery Book 3, 11.4.2, für den DSB als Annahme
     * 04_Offene_Fragen Nr. 88). Nur solange noch kein Pfeil eingetragen ist. Der Abwesende gilt als Verlierer.
     *
     * @param abwesend wer nicht angetreten ist
     */
    public List<KlassenFinale> nichtAngetreten(long turnierId, long matchId, Seite abwesend, int version) {
        Finalmatch m = match(turnierId, matchId);
        if (m.getVersion() != version) throw new ObjectOptimisticLockingFailureException(Finalmatch.class, matchId);
        if (abwesend == null) throw new IllegalArgumentException("Wer ist nicht angetreten?");
        pruefeEingabe(m);
        if (m.begonnen() || !pfeile.vom(matchId, Finalmatch.Quelle.TABLET).isEmpty() || !pfeile.vom(matchId, Finalmatch.Quelle.ZETTEL).isEmpty()) {
            throw new IllegalArgumentException("In diesem Match ist schon geschossen worden. Es zählt der Zettel.");
        }
        m.setNichtAngetreten(abwesend);
        protokoll.protokolliere(m.getTurnier(), de.apollon.domain.protokoll.Aenderungsart.FINALE, m.getId(), matchName(m), null,
                "Nicht angetreten", null, nichtAngetretenText(m));
        List<Finalmatch> alle = matches.derKlasse(m.getKlasse().getId(), m.getWettbewerb());
        int groesse = groesse(m.getKlasse(), alle);
        Map<String, Finalmatch> baum = baum(alle);
        weitergeben(groesse, m, baum);
        freiloseNachziehen(groesse, baum);
        return uebersicht(turnierId);
    }

    /** Nimmt „Gegner nicht angetreten“ zurück, solange das nächste Match nicht begonnen hat. */
    public List<KlassenFinale> nichtAngetretenZuruecknehmen(long turnierId, long matchId, int version) {
        Finalmatch m = match(turnierId, matchId);
        if (m.getVersion() != version) throw new ObjectOptimisticLockingFailureException(Finalmatch.class, matchId);
        if (m.nichtAngetreten() == null) throw new IllegalArgumentException("In diesem Match sind beide angetreten.");
        List<Finalmatch> alle = matches.derKlasse(m.getKlasse().getId(), m.getWettbewerb());
        int groesse = groesse(m.getKlasse(), alle);
        Map<String, Finalmatch> baum = baum(alle);
        if (folgematchBegonnen(groesse, m, baum)) {
            throw new IllegalArgumentException("Das nächste Match hat schon begonnen. Das lässt sich nicht mehr zurücknehmen.");
        }
        protokoll.protokolliere(m.getTurnier(), de.apollon.domain.protokoll.Aenderungsart.FINALE, m.getId(), matchName(m), null,
                "Nicht angetreten", nichtAngetretenText(m), "zurückgenommen, das Match wird geschossen");
        m.setNichtAngetreten(null);
        zuruecknehmen(groesse, m, baum);
        freiloseNachziehen(groesse, baum);
        return uebersicht(turnierId);
    }

    static Map<String, Finalmatch> baum(List<Finalmatch> alle) {
        Map<String, Finalmatch> baum = new HashMap<>();
        alle.forEach(x -> baum.put(x.getRunde() + "|" + x.getNummer(), x));
        return baum;
    }

    /**
     * Der eine Weg, auf dem ein Ergebnis in ein Match kommt (Summen aus W7, Pfeile vom Tablet oder vom Zettel). Setzt die
     * Kopie der Summen, protokolliert und zieht den Sieger im Baum nach. Ändert sich der Sieger, obwohl das nächste
     * Match schon begonnen hat, bleibt der bisherige Sieger stehen und das Match ist strittig: Das Büro entscheidet
     * mit Begründung (04_Offene_Fragen Nr. 38).
     *
     * @param pruefen         Begründungspflicht prüfen (Korrektur durch das Büro). Tablet und Zettel protokollieren ohne
     * @param wechselHinweis  Hinweis für W7, wenn sich der Sieger ändert, z. B. „Der Zettel ergibt einen anderen Sieger“
     */
    void ergebnisSetzen(Finalmatch m, List<Integer> passenA, List<Integer> passenB, Seite stechen,
                        List<Integer> stechenA, List<Integer> stechenB, Seite neuerSieger, boolean pruefen,
                        String wechselHinweis) {
        List<Finalmatch> alle = matches.derKlasse(m.getKlasse().getId(), m.getWettbewerb());
        int groesse = groesse(m.getKlasse(), alle);
        Map<String, Finalmatch> baum = baum(alle);
        String vorher = matchstand(m);
        m.setPassen(passenA, passenB, stechen);
        m.stechenKopieren(stechenA, stechenB);
        String nachher = matchstand(m);
        if (pruefen) {
            protokoll.protokolliere(m.getTurnier(), de.apollon.domain.protokoll.Aenderungsart.FINALE, m.getId(),
                    matchName(m), null, "Passen", vorher, nachher);
        } else {
            protokoll.protokolliereOhnePruefung(m.getTurnier(), de.apollon.domain.protokoll.Aenderungsart.FINALE, m.getId(),
                    matchName(m), "Passen", vorher, nachher, null);
        }
        Seite alterSieger = m.getSieger();
        if (alterSieger == neuerSieger) {
            m.setSiegerStrittig(false);
            return;
        }
        if (alterSieger != null && folgematchBegonnen(groesse, m, baum)) {
            m.setSiegerStrittig(true);
            m.setZettelHinweis("Nach diesem Ergebnis gewinnt " + (neuerSieger == null ? "noch niemand"
                    : gegner(neuerSieger == Seite.A ? m.getTeilnehmerA() : m.getTeilnehmerB(),
                    neuerSieger == Seite.A ? m.getMannschaftA() : m.getMannschaftB()))
                    + ". Das nächste Match hat aber schon begonnen. Bitte entscheiden, wer weiterkommt.");
            return;
        }
        m.setSiegerStrittig(false);
        if (alterSieger != null && neuerSieger != null && wechselHinweis != null) m.setZettelHinweis(wechselHinweis);
        m.setSieger(neuerSieger);
        if (alterSieger != null) zuruecknehmen(groesse, m, baum);
        if (neuerSieger != null) weitergeben(groesse, m, baum);
        freiloseNachziehen(groesse, baum);
    }

    /**
     * Das Büro entscheidet ein strittiges Match (04_Offene_Fragen Nr. 38), immer mit Begründung. Bleibt der bisherige
     * Sieger, ändert sich im Baum nichts. Sonst wird das nächste Match geleert und mit dem neuen Sieger neu geschossen.
     */
    public List<KlassenFinale> siegerEntscheiden(long turnierId, long matchId, Seite sieger) {
        Finalmatch m = match(turnierId, matchId);
        if (!m.isSiegerStrittig()) throw new IllegalArgumentException("Über dieses Match muss nicht entschieden werden.");
        if (sieger == null) throw new IllegalArgumentException("Wer kommt weiter?");
        de.apollon.domain.protokoll.Begruendungspflicht.verlange("Der Zettel ergibt einen anderen Sieger als bisher.",
                Aenderungskontext.aktuell().grund());
        List<Finalmatch> alle = matches.derKlasse(m.getKlasse().getId(), m.getWettbewerb());
        int groesse = groesse(m.getKlasse(), alle);
        Map<String, Finalmatch> baum = baum(alle);
        Seite alt = m.getSieger();
        if (sieger != alt) {
            for (Finalmatch folge : folgematches(groesse, m, baum)) {
                if (!folge.begonnen()) continue;
                if (folge.getSieger() != null && folgematchBegonnen(groesse, folge, baum)) {
                    throw new IllegalArgumentException("Auch das Match danach hat schon begonnen. Das lässt sich hier nicht mehr umstellen.");
                }
                if (folge.getSieger() != null) zuruecknehmen(groesse, folge, baum);
                protokoll.protokolliereOhnePruefung(m.getTurnier(), de.apollon.domain.protokoll.Aenderungsart.FINALE,
                        folge.getId(), matchName(folge), "Match", matchstand(folge), "neu zu schießen", null);
                pfeile.loescheAlle(folge.getId());
                folge.zuruecksetzen();
            }
            zuruecknehmen(groesse, m, baum);
            m.setSieger(sieger);
            weitergeben(groesse, m, baum);
            freiloseNachziehen(groesse, baum);
        }
        protokoll.protokolliereOhnePruefung(m.getTurnier(), de.apollon.domain.protokoll.Aenderungsart.FINALE, m.getId(),
                matchName(m), "Sieger", alt == null ? null : alt.name(), sieger.name(), null);
        m.setSiegerStrittig(false);
        m.setZettelHinweis(sieger == alt ? "Das Büro hat entschieden: Der bisherige Sieger kommt weiter."
                : "Das Büro hat entschieden: Der Sieger nach Zettel kommt weiter, das nächste Match wird neu geschossen.");
        return uebersicht(turnierId);
    }

    /** Plätze aus dem Einzelfinale je Teilnehmer, für die Ergebnisliste. Leer, solange das Finale nicht fertig ist. */
    @Transactional(readOnly = true)
    public Map<Long, Integer> finalPlaetze(Klasse k) {
        return finalPlaetze(k, Wettbewerb.EINZEL);
    }

    /**
     * Plätze aus dem Finale je Teilnehmer oder Mannschaft. Leer, solange das Finale nicht fertig ist. Fertig heißt seit
     * 07 D3: Finale und Bronze sind amtlich, Endplätze kommen nur aus amtlichen Matches.
     */
    @Transactional(readOnly = true)
    public Map<Long, Integer> finalPlaetze(Klasse k, Wettbewerb w) {
        List<Finalmatch> alle = matches.derKlasse(k.getId(), w);
        int groesse = groesse(k, alle);
        Map<Long, Integer> out = new HashMap<>();
        if (fertig(groesse, alle)) platzierung(groesse, alle).forEach(p -> out.put(p.id(), p.platz()));
        return out;
    }

    /** Finale und Bronze sind entschieden und amtlich. Ein entfallenes Match um Platz 3 ist erledigt. */
    private static boolean fertig(int groesse, List<Finalmatch> alle) {
        Map<String, Finalmatch> baum = baum(alle);
        return !alle.isEmpty() && alle.stream().filter(m -> m.getRunde() == Finalbaum.runden(groesse) || m.getRunde() == 0)
                .allMatch(m -> m.entfallen() || (m.getSieger() != null && status(groesse, m, baum).amtlich()));
    }

    /**
     * Alle entschiedenen Finalmatches des Turniers sind amtlich. Sonst heißt die Ergebnisliste „Vorläufige
     * Ergebnisliste“ (07 D1 Punkt 6, D3).
     */
    @Transactional(readOnly = true)
    public boolean finalsAmtlich(long turnierId) {
        return jeFinale(matches.imTurnier(turnierId)).stream().allMatch(alle -> {
            int groesse = groesse(alle.getFirst().getKlasse(), alle);
            Map<String, Finalmatch> baum = baum(alle);
            return alle.stream().filter(m -> m.getSieger() != null).allMatch(m -> status(groesse, m, baum).amtlich());
        });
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

    static boolean folgematchBegonnen(int groesse, Finalmatch m, Map<String, Finalmatch> baum) {
        return folgematches(groesse, m, baum).stream().anyMatch(Finalmatch::begonnen);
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
    static Matchformat format(Klasse k, Wettbewerb w) {
        Turnier t = k.getTurnier();
        return t.regeln().matchformat(t.runde(), k.kennung().bogenklasse(), w);
    }

    private KlassenFinale klasse(Turnier t, Klasse k, Wettbewerb w, GleichstandService.KlassenStand stand) {
        Matchformat f = format(k, w);
        List<Finalmatch> alle = matches.derKlasse(k.getId(), w);
        // Beim Einzel steht die Größe erst fest, wenn alle Ergebnisse da sind, vorher gilt die Obergrenze aus Wizard 1
        boolean feststeht = stand != null && (w != Wettbewerb.EINZEL || (stand.vollstaendig() && stand.finalgroesse() > 0));
        int groesse = alle.isEmpty() && feststeht ? stand.finalgroesse() : groesse(k, alle);
        List<Runde> runden = new ArrayList<>();
        if (!alle.isEmpty()) {
            for (int r = 1; r <= Finalbaum.runden(groesse); r++) runden.add(runde(groesse, r, alle, f));
            if (alle.stream().anyMatch(m -> m.getRunde() == 0 && !m.entfallen())) runden.add(runde(groesse, 0, alle, f));
        }
        List<Endplatz> platzierung = platzierung(groesse, alle);
        boolean fertig = fertig(groesse, alle);
        String name = stand != null ? stand.name() : k.getName();
        return new KlassenFinale(k.getNummer(), name, w, groesse, f.satzsystem(), f.pfeileProPasse(), f.maxPassen(),
                w == Wettbewerb.EINZEL || w == Wettbewerb.GESAMT ? 0 : t.regeln().teamgroesse(t.runde(), w), !alle.isEmpty(), nichtBereit(stand), runden,
                platzierung, fertig, stand == null ? null : stand.hinweis(), f.parcours(),
                stand != null && stand.vollstaendig() ? stand.schuetzen() : null, zeiten(k, w, groesse));
    }

    private Runde runde(int groesse, int r, List<Finalmatch> alle, Matchformat f) {
        List<Finalmatch> inRunde = alle.stream().filter(m -> m.getRunde() == r)
                .sorted(Comparator.comparingInt(Finalmatch::getNummer)).toList();
        return new Runde(r, Finalbaum.rundenname(groesse, r),
                inRunde.stream().map(m -> daten(m, f, finalrunde(groesse, r), alle)).toList(),
                inRunde.stream().allMatch(m -> freigabe(m, alle) == null));
    }

    /** Halbfinale, Finale und Platz 3. Dort schießen Feld und 3D (World Archery) 4 statt 6 Ziele. */
    static boolean finalrunde(int groesse, int runde) {
        return runde == 0 || runde >= Finalbaum.runden(groesse) - 1;
    }

    private static MatchDaten daten(Finalmatch m, Matchformat f, boolean finalrunde, List<Finalmatch> alle) {
        boolean bereit = m.hatA() && m.hatB();
        boolean freilos = m.freilos();
        Matchwertung.Matchstand s = bereit && m.nichtAngetreten() == null
                ? Matchwertung.werte(f, finalrunde, m.getPassenA(), m.getPassenB(), m.getStechenSieger())
                : new Matchwertung.Matchstand(m.getSieger() != null ? Matchwertung.Status.ENTSCHIEDEN : Matchwertung.Status.LAEUFT, 0, 0, 0, m.getSieger());
        // Ein strittiges Match zeigt den Sieger, der im Baum steht, nicht den nach Zettel
        if (m.isSiegerStrittig() || (s.status() == Matchwertung.Status.ENTSCHIEDEN && s.sieger() != m.getSieger())) {
            s = new Matchwertung.Matchstand(m.getSieger() == null ? s.status() : Matchwertung.Status.ENTSCHIEDEN,
                    s.punkteA(), s.punkteB(), s.geschossenePassen(), m.getSieger());
        }
        int groesse = groesse(m.getKlasse(), alle);
        Map<String, Finalmatch> baum = baum(alle);
        boolean[] fest = {true, true};
        for (Finalbaum.Ziel z : Finalbaum.vorgaenger(groesse, m.getRunde(), m.getNummer())) {
            Finalmatch x = baum.get(z.runde() + "|" + z.nummer());
            fest[z.seite() == Seite.A ? 0 : 1] = x == null || status(groesse, x, baum).amtlich();
        }
        Matchstatus st = status(groesse, m, baum);
        return new MatchDaten(m.getId(), m.getRunde(), m.getNummer(), m.getScheibe(),
                seite(m.getTeilnehmerA(), m.getMannschaftA(), m.getSetzA()),
                seite(m.getTeilnehmerB(), m.getMannschaftB(), m.getSetzB()), m.getPassenA(), m.getPassenB(), s.status(),
                s.punkteA(), s.punkteB(), m.getSieger(), bereit, freilos, m.getVersion(), m.getStechenA(), m.getStechenB(),
                f.maxPassen(finalrunde), f.pfeileProPasse() * f.maxProPfeil(), st, st.bezeichnung(), m.getErfassung(),
                freilos || m.getSieger() != null ? null : freigabe(m, alle), fest[0], fest[1],
                m.isUnterschriftA(), m.isUnterschriftB(), m.isUnterschriftSchreiber(), m.getZettelHinweis(), m.isSiegerStrittig(),
                m.entfallen(), m.nichtAngetreten());
    }

    static Seitendaten seite(Teilnehmer t, Mannschaft m, Integer setz) {
        if (m != null) {
            return new Seitendaten(m.getId(), m.getName(), m.vereinsname(), setz,
                    m.getMitglieder().stream().map(Teilnehmer::anzeigename).toList(), null, m.vereinszusatz());
        }
        return t == null ? null : new Seitendaten(t.getId(), t.anzeigename(), t.vereinsname(), setz, List.of(),
                t.getTurnier().nation(t), null);
    }

    private static List<Endplatz> platzierung(int groesse, List<Finalmatch> alle) {
        List<Endplatz> out = new ArrayList<>();
        int letzte = alle.isEmpty() ? 0 : Finalbaum.runden(groesse);
        Map<String, Finalmatch> baum = baum(alle);
        for (Finalmatch m : alle) {
            // Endplätze nur aus amtlichen Matches (07 D3 Punkt 6)
            if (m.getSieger() == null || !status(groesse, m, baum).amtlich()) continue;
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
            return new Endplatz(platz, team.getId(), team.getName(), team.vereinsname(), team.vereinszusatz());
        }
        Teilnehmer t = sieger ? m.siegerTeilnehmer() : m.verliererTeilnehmer();
        return new Endplatz(platz, t.getId(), t.anzeigename(), t.vereinsname(), null);
    }

    /** Größe eines erstellten Baums: doppelt so viele Plätze wie Matches in Runde 1. */
    static int groesse(Klasse k, List<Finalmatch> alle) {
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
