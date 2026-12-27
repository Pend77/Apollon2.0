package de.apollon.server.ergebnis;

import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.regelwerk.Eingabeart;
import de.apollon.domain.wertung.Zonenwertung;
import de.apollon.domain.planung.Startplatz;
import de.apollon.domain.planung.Umgruppierung;
import de.apollon.domain.wertung.Pfeilwertung;
import de.apollon.domain.wertung.Plausibilitaet;
import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.server.protokoll.Aenderung;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.protokoll.Aenderungskontext;
import de.apollon.server.teilnehmer.Auflagen;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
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
import java.util.Objects;
import java.util.TreeMap;

/** Wizard 5 "Turniertag": Ergebnisse je Scheibe eingeben, parallel auf mehreren Geräten. */
@Service
@Transactional
public class EingabeService {

    public enum Status { LEER, TEIL, FERTIG }

    public record ScheibeStatus(int nummer, Status status, int schuetzen) {
    }

    public record DurchgangStatus(int nummer, java.time.LocalDate datum, List<ScheibeStatus> scheiben, long fertig) {
    }

    /** zaehler3 nur, wenn das Regelwerk einen dritten Zähler hat (07 B3), sonst null. */
    public record Uebersicht(long turnierId, String turnier, Turniertyp typ, String zaehler1, String zaehler2,
                             String zaehler3, Eingabeart eingabeart, List<ZaehlerFeld> zaehlerFelder, int distanzen, int pfeileProDistanz, int pfeileProPasse, List<String> pfeilwerte,
                             String scheibenwort, int laufenderDurchgang,
                             List<DurchgangStatus> durchgaenge) {
    }

    /** Ein Zähler, den die Helfer bei der Eingabe der Summen tippen (Feld 1 bis 3 im Ergebnis). */
    public record ZaehlerFeld(int feld, String name) {
        /** Zähler der Gleichstandsregel, die nicht das Programm selbst rechnet (07 B3), in der Reihenfolge der Felder. */
        public static List<ZaehlerFeld> von(de.apollon.domain.regelwerk.Gleichstandsregel g) {
            List<ZaehlerFeld> out = new ArrayList<>();
            for (int f = 1; f <= 3; f++) if (g.eingegeben(f)) out.add(new ZaehlerFeld(f, g.bezeichnung(f)));
            return out;
        }
    }

    /**
     * @param pfeile   null = nur Summen erfasst
     * @param zettel   der Papierzettel ist im Büro erfasst, ringe ist sein Wert (07 D1)
     * @param nurBuero das fragende Gerät darf hier nichts mehr ändern (14 M22 Fund P3). Am Laptop bleibt die Korrektur
     *                 der Summen möglich
     */
    public record DistanzWert(int distanz, int ringe, int zaehler1, int zaehler2, int zaehler3, List<String> pfeile,
                              int version, boolean zettel, boolean nurBuero) {
    }

    /**
     * Ein Schütze auf der Scheibe mit seiner Rundenvorgabe. Auf einer Scheibe sind die Werte normalerweise gleich,
     * nach Nachmeldungen oder Umsetzen aber nicht zwingend (z. B. 40er und Spot).
     * Bei Treffer nach Pfeil (07 B3) stehen in zonen die Tabellen je Durchgang, die letzte gilt für alle weiteren.
     */
    public record Schuetze(long teilnehmerId, char position, String name, String klasse, int distanzen,
                           int pfeileProDistanz, int pfeileProPasse, List<String> pfeilwerte, String auflage,
                           List<DistanzWert> ergebnisse, Eingabeart eingabeart, List<Zonenwertung> zonen,
                           List<DistanzVorgabe> jeDistanz) {
    }

    /** Vorgabe eines Durchgangs, falls die Durchgänge sich unterscheiden (DBSV FeWa, 07 B5). */
    public record DistanzVorgabe(int distanz, int pfeile, int pfeileProPasse, List<String> pfeilwerte,
                                 Eingabeart eingabeart, Zonenwertung zonen) {
        static List<DistanzVorgabe> von(Rundenvorgabe r) {
            if (r.jeDistanz().isEmpty()) return List.of();
            List<DistanzVorgabe> out = new ArrayList<>();
            for (int d = 1; d <= r.distanzen(); d++) {
                Rundenvorgabe v = r.distanz(d);
                out.add(new DistanzVorgabe(d, v.pfeileProDistanz(), v.pfeileProPasse(), v.werte(), v.eingabeart(), v.zonen(1)));
            }
            return out;
        }
    }

    public record ScheibeDaten(int durchgang, int scheibe, List<Schuetze> schuetzen, Integer naechsteScheibe) {
    }

    /**
     * Eingabe für einen Schützen. Entweder pfeile (elektronische Erfassung, Summen rechnet das Programm)
     * oder ringe mit Zählern (vom Papier übertragen). version null = neues Ergebnis.
     * Ohne Pfeile und ohne Ringe wird für diesen Schützen nichts gespeichert.
     */
    public record Eintrag(long teilnehmerId, Integer ringe, Integer zaehler1, Integer zaehler2, List<String> pfeile,
                          Integer version, Integer zaehler3) {
        boolean leer() {
            return ringe == null && (pfeile == null || pfeile.isEmpty());
        }
    }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmerRepo;
    private final ErgebnisRepository ergebnisse;
    private final ErgebnisProtokollRepository protokoll;
    private final Auswertung auswertung;
    private final AenderungService aenderungen;

    public EingabeService(TurnierRepository turniere, TeilnehmerRepository teilnehmerRepo, ErgebnisRepository ergebnisse,
                          ErgebnisProtokollRepository protokoll, Auswertung auswertung, AenderungService aenderungen) {
        this.aenderungen = aenderungen;
        this.turniere = turniere;
        this.teilnehmerRepo = teilnehmerRepo;
        this.ergebnisse = ergebnisse;
        this.protokoll = protokoll;
        this.auswertung = auswertung;
    }

    @Transactional(readOnly = true)
    public Uebersicht uebersicht(long turnierId) {
        Turnier t = turnier(turnierId);
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        List<DurchgangStatus> dgs = new ArrayList<>();
        int laufend = 0;
        int heute = 0;
        for (int d = 1; d <= t.getDurchgaenge(); d++) {
            Map<Integer, List<Auswertung.Stand>> jeScheibe = new TreeMap<>();
            for (Auswertung.Stand s : staende.values()) {
                Teilnehmer x = s.teilnehmer();
                if (x.getDurchgang() == d && x.getScheibe() != null) {
                    jeScheibe.computeIfAbsent(x.getScheibe(), k -> new ArrayList<>()).add(s);
                }
            }
            List<ScheibeStatus> scheiben = jeScheibe.entrySet().stream().map(e -> new ScheibeStatus(e.getKey(),
                    e.getValue().stream().allMatch(Auswertung.Stand::eigeneVollstaendig) ? Status.FERTIG
                            : e.getValue().stream().anyMatch(Auswertung.Stand::begonnen) ? Status.TEIL : Status.LEER,
                    e.getValue().size())).toList();
            long fertig = scheiben.stream().filter(s -> s.status() == Status.FERTIG).count();
            java.time.LocalDate datum = t.getDurchgangsplan().size() >= d ? t.getDurchgangsplan().get(d - 1).getDatum() : t.getDatum();
            boolean offen = !scheiben.isEmpty() && fertig < scheiben.size();
            if (laufend == 0 && offen) laufend = d;
            // An Turnieren über mehrere Tage: der offene Durchgang von heute geht vor
            if (heute == 0 && offen && java.time.LocalDate.now().equals(datum)) heute = d;
            dgs.add(new DurchgangStatus(d, datum, scheiben, fertig));
        }
        if (heute != 0) laufend = heute;
        return new Uebersicht(t.getId(), t.getName(), t.getTyp(), t.gleichstand().bezeichnung(1), t.gleichstand().bezeichnung(2),
                t.gleichstand().bezeichnung(3), t.runde().eingabeart(), ZaehlerFeld.von(t.gleichstand()), t.getDistanzen(), t.runde().pfeileProDistanz(), t.runde().pfeileProPasse(), standardWerte(t), wort(t), laufend == 0 ? 1 : laufend, dgs);
    }

    @Transactional(readOnly = true)
    public ScheibeDaten scheibe(long turnierId, int durchgang, int scheibe) {
        Turnier t = turnier(turnierId);
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        boolean laptop = Aenderungskontext.aktuell().laptop();
        Map<Long, List<Ergebnis>> roh = new HashMap<>();
        ergebnisse.imTurnier(turnierId).forEach(e -> roh.computeIfAbsent(e.getTeilnehmer().getId(), k -> new ArrayList<>()).add(e));
        List<Schuetze> schuetzen = staende.values().stream()
                .map(Auswertung.Stand::teilnehmer)
                .filter(x -> x.getDurchgang() == durchgang && Objects.equals(x.getScheibe(), scheibe))
                .sorted(Comparator.comparing(Teilnehmer::getPosition))
                .map(x -> {
                    Rundenvorgabe r = Auflagen.rundenvorgabe(x);
                    return new Schuetze(x.getId(), x.getPosition(), x.anzeigename(), x.getKlasse().getName(),
                            r.distanzen(), r.pfeileProDistanz(), r.pfeileProPasse(), r.werte(),
                            r.auflage() == null ? null : r.auflage().kurz(),
                            roh.getOrDefault(x.getId(), List.of()).stream().sorted(Comparator.comparingInt(Ergebnis::getDistanz))
                                    .map(e -> new DistanzWert(e.getDistanz(), e.wert().ringe(), e.wert().zaehler1(),
                                            e.wert().zaehler2(), e.wert().zaehler3(), e.pfeile(), e.getVersion(),
                                            e.zettel() != null, e.zettel() != null && !laptop)).toList(),
                            r.eingabeart(), r.zonen(), DistanzVorgabe.von(r));
                })
                .toList();
        if (schuetzen.isEmpty()) {
            throw new IllegalArgumentException("Auf " + wort(t) + " " + scheibe + " schießt in der " + durchgang + ". Startgruppe niemand.");
        }
        return new ScheibeDaten(durchgang, scheibe, schuetzen, naechste(turnierId, durchgang, scheibe));
    }

    /**
     * Speichert eine Distanz einer Scheibe. Alle Einträge werden vorher geprüft. Ist einer unplausibel,
     * wird nichts gespeichert und die Meldung nennt den Schützen.
     */
    public ScheibeDaten speichern(long turnierId, int durchgang, int scheibe, int distanz, List<Eintrag> eintraege,
                                  String geraet, boolean nurRinge) {
        Turnier t = turnier(turnierId);
        // "unbekannt" setzt der Controller ohne Gerätenamen, dann bleibt "Laptop" oder die Adresse
        if (!"unbekannt".equals(geraet)) Aenderungskontext.rolle(geraet);
        Map<Long, Ergebnis> vorhanden = new HashMap<>();
        ergebnisse.imTurnier(turnierId).stream().filter(e -> e.getDistanz() == distanz)
                .forEach(e -> vorhanden.put(e.getTeilnehmer().getId(), e));
        List<String> fehler = new ArrayList<>();
        for (Eintrag e : eintraege) {
            if (e.leer()) continue;
            Teilnehmer x = teilnehmerRepo.findByIdAndTurnierId(e.teilnehmerId(), turnierId)
                    .orElseThrow(() -> new IllegalArgumentException("Diesen Teilnehmer gibt es nicht."));
            if (x.getDurchgang() != durchgang || !Objects.equals(x.getScheibe(), scheibe)) {
                throw new IllegalArgumentException(x.anzeigename() + " schießt nicht auf dieser " + wort(t) + ".");
            }
            Rundenvorgabe r = Auflagen.rundenvorgabe(x);
            if (distanz < 1 || distanz > r.distanzen()) {
                throw new IllegalArgumentException(x.anzeigename() + " schießt keinen " + distanz + ". Durchgang.");
            }
            r = r.distanz(distanz);
            int pfeile = r.pfeileProDistanz();
            List<String> m;
            if (e.pfeile() != null && !e.pfeile().isEmpty()) {
                m = Pfeilwertung.pruefe(r, e.pfeile());
            } else {
                var wert = wert(e, nurRinge, distanz, r);
                m = nurRinge ? Plausibilitaet.pruefeNurRinge(wert.ringe(), pfeile, r)
                        : Plausibilitaet.pruefe(wert, pfeile, r);
            }
            m.forEach(text -> fehler.add(x.anzeigename() + ": " + text));
            Ergebnis alt = vorhanden.get(x.getId());
            if (alt != null && (e.version() == null || alt.getVersion() != e.version())) {
                throw new ObjectOptimisticLockingFailureException(Ergebnis.class, alt.getId());
            }
            if (alt == null && e.version() != null) {
                throw new ObjectOptimisticLockingFailureException(Ergebnis.class, x.getId());
            }
        }
        if (!fehler.isEmpty()) throw new IllegalArgumentException(String.join(" ", fehler));

        // Summen am Laptop überträgt das Büro vom Papierzettel (07 D1 Punkt 8)
        boolean laptop = Aenderungskontext.aktuell().laptop();
        for (Eintrag e : eintraege) {
            if (e.leer()) continue;
            boolean mitPfeilen = e.pfeile() != null && !e.pfeile().isEmpty();
            boolean vomZettel = laptop && !mitPfeilen;
            List<String> liste = mitPfeilen ? e.pfeile().stream().map(p -> p.trim().toUpperCase(java.util.Locale.ROOT)).toList() : null;
            Rundenvorgabe r = Auflagen.rundenvorgabe(teilnehmerRepo.getReferenceById(e.teilnehmerId()));
            var wert = mitPfeilen ? Pfeilwertung.werte(r, distanz, liste).ergebnis() : wert(e, nurRinge, distanz, r);
            Ergebnis alt = vorhanden.get(e.teilnehmerId());
            if (alt != null && alt.isAusZettel() && alt.zettel() != null && !vomZettel) {
                // Zettel ohne Tablet erfasst, das Tablet kommt später: der Zettel gilt weiter, das Tablet steht nur zum Vergleich (09 K4)
                alt.tabletNachtragen(wert);
                continue;
            }
            if (alt == null) {
                Teilnehmer x = teilnehmerRepo.getReferenceById(e.teilnehmerId());
                Ergebnis neu = vomZettel ? Ergebnis.ausZettel(x, distanz, wert, geraet) : new Ergebnis(x, distanz, wert, geraet);
                if (mitPfeilen) neu.setzePfeile(liste, wert, geraet);
                if (vomZettel) zettelUebernehmen(neu, wert, e, geraet);
                ergebnisse.save(neu);
                // Nach dem Abschluss braucht auch ein neues Ergebnis Begründung und Bestätigung (07 A2)
                if (t.isAbgeschlossen()) {
                    aenderungen.protokolliere(t, Aenderungsart.ERGEBNIS, neu.getId(), betrifft(x), x.getDurchgang(),
                            distanz + ". Durchgang", null, text(wert, liste));
                }
            } else if (!alt.wert().equals(wert) || !java.util.Objects.equals(alt.pfeile(), liste)) {
                // Der Papierzettel führt: Nach seiner Erfassung ändert nur noch das Büro das Ergebnis (07 D1)
                if (alt.zettel() != null && !vomZettel) {
                    throw new IllegalArgumentException(alt.getTeilnehmer().anzeigename() + ": Der Zettel ist schon im Büro "
                            + "erfasst. Korrekturen macht jetzt nur noch das Büro am Laptop.");
                }
                // Korrektur einer schon gespeicherten Zahl wird protokolliert. Neue Pfeile einer laufenden Distanz nicht.
                boolean nurErgaenzt = mitPfeilen && alt.pfeile() != null && liste.size() > alt.pfeile().size()
                        && liste.subList(0, alt.pfeile().size()).equals(alt.pfeile());
                if (!nurErgaenzt) {
                    protokoll.save(new ErgebnisProtokoll(alt.getId(), alt.wert(), wert, geraet));
                    Teilnehmer x = alt.getTeilnehmer();
                    aenderungen.protokolliere(t, Aenderungsart.ERGEBNIS, alt.getId(), betrifft(x), x.getDurchgang(),
                            distanz + ". Durchgang", text(alt.wert(), alt.pfeile()), text(wert, liste));
                }
                if (mitPfeilen) alt.setzePfeile(liste, wert, geraet);
                else {
                    alt.setzen(wert, geraet);
                    alt.ohnePfeile();
                }
                if (vomZettel) zettelUebernehmen(alt, wert, e, geraet);
            } else if (vomZettel && alt.zettel() == null) {
                // Gleiche Summen vom Zettel bestätigen ein vorläufiges Ergebnis
                zettelUebernehmen(alt, wert, e, geraet);
            }
        }
        ergebnisse.flush();
        return scheibe(turnierId, durchgang, scheibe);
    }

    /**
     * Prüft Summen beim Tippen nach der Rundenvorgabe des Schützen (07 B3). Ersetzt für die Eingabe die Prüfung
     * nach dem Turniertyp, damit sie für jedes Regelwerk stimmt.
     */
    @Transactional(readOnly = true)
    public List<String> pruefen(long turnierId, long teilnehmerId, int distanz, Eintrag e, boolean nurRinge) {
        Teilnehmer x = teilnehmerRepo.findByIdAndTurnierId(teilnehmerId, turnierId)
                .orElseThrow(() -> new IllegalArgumentException("Diesen Teilnehmer gibt es nicht."));
        Rundenvorgabe r = Auflagen.rundenvorgabe(x).distanz(distanz);
        if (e.ringe() == null) return List.of();
        var wert = wert(e, nurRinge, distanz, r);
        return nurRinge ? Plausibilitaet.pruefeNurRinge(wert.ringe(), r.pfeileProDistanz(), r)
                : Plausibilitaet.pruefe(wert, r.pfeileProDistanz(), r);
    }

    /** Summen vom Papier gelten als erfasster Zettel. Die Unterschriften hakt das Büro in der Zettelerfassung ab. */
    private static void zettelUebernehmen(Ergebnis ergebnis, de.apollon.domain.model.Ergebnis wert, Eintrag e, String von) {
        ergebnis.zettelSetzen(wert, von);
        ergebnis.zettelRohSetzen(e.ringe(), null);
    }

    /** "Testdaten verwerfen": löscht alle Ergebnisse eines Durchgangs. Die Oberfläche fragt vorher nach. */
    public int verwerfen(long turnierId, int durchgang) {
        Turnier t = turnier(turnierId);
        long anzahl = ergebnisse.imTurnier(turnierId).stream().filter(e -> e.getTeilnehmer().getDurchgang() == durchgang).count();
        if (anzahl > 0) {
            aenderungen.protokolliere(t, Aenderungsart.ERGEBNIS, null, durchgang + ". Startgruppe", durchgang,
                    "Alle Ergebnisse verworfen", anzahl + " Ergebnisse", null);
        }
        return ergebnisse.loescheDurchgang(turnierId, durchgang);
    }

    /** "Müller, Jürgen" */
    static String betrifft(Teilnehmer x) {
        return x.nachname() + ", " + x.vorname();
    }

    /** "281 Ringe (20/8), Pfeile X 10 9 ..." */
    static String text(de.apollon.domain.model.Ergebnis wert, List<String> pfeile) {
        String s = Aenderung.ergebnistext(wert.ringe(), wert.zaehler1(), wert.zaehler2());
        return pfeile == null || pfeile.isEmpty() ? s : s + ", Pfeile " + String.join(" ", pfeile);
    }

    /**
     * Feld, zweiter Tag (Apollon Handbuch Kapitel 20): Gruppen nach dem Ergebnis der ersten Distanz neu bilden.
     * Die Besten einer Klasse schießen zusammen, wer übrig bleibt, mit Schützen vom selben Pflock. Startnummern bleiben.
     */
    public void umgruppieren(long turnierId, int durchgang, int proGruppe) {
        Turnier t = turnier(turnierId);
        if (t.getTyp() != Turniertyp.FELD) throw new IllegalArgumentException("Umgruppieren gibt es nur beim Feld.");
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        List<Auswertung.Stand> imDurchgang = staende.values().stream()
                .filter(s -> s.teilnehmer().getDurchgang() == durchgang)
                .sorted(Comparator.comparingInt((Auswertung.Stand s) -> s.teilnehmer().getKlasse().getNummer()))
                .toList();
        List<Umgruppierung.Eintrag> eintraege = imDurchgang.stream().map(s -> new Umgruppierung.Eintrag(
                String.valueOf(s.teilnehmer().getId()), Auflagen.einheit(s.teilnehmer()), s.teilnehmer().getKlasse().getName(), s.distanzen().get(1))).toList();
        Map<String, Startplatz> neu = Umgruppierung.nachErgebnis(eintraege, proGruppe, 1);
        var vorher = aenderungen.bild(turnierId);
        imDurchgang.forEach(s -> s.teilnehmer().setStartplatz(neu.get(String.valueOf(s.teilnehmer().getId()))));
        aenderungen.vergleiche(t, vorher);
    }

    private Integer naechste(long turnierId, int durchgang, int scheibe) {
        return uebersicht(turnierId).durchgaenge().get(durchgang - 1).scheiben().stream()
                .filter(s -> s.nummer() > scheibe && s.status() != Status.FERTIG)
                .map(ScheibeStatus::nummer).findFirst().orElse(null);
    }

    /** Tastatur für die Übersicht: Werte der Standardauflage. Je Schütze gelten die Werte aus {@link Schuetze}. */
    private static List<String> standardWerte(Turnier t) {
        var runde = t.runde();
        var standard = t.regeln().katalog(runde, null).get(0).kennung();
        return t.regeln().rundenvorgabe(runde, t.getDistanzen(), standard, t.isMeisterschaft(), null).werte();
    }

    /** Summen vom Papier. Zähler, die das Programm selbst kennt (Summe der Jagdrunde, 07 B3), rechnet es selbst. */
    private static de.apollon.domain.model.Ergebnis wert(Eintrag e, boolean nurRinge, int distanz, Rundenvorgabe r) {
        var roh = new de.apollon.domain.model.Ergebnis(e.ringe(),
                nurRinge || e.zaehler1() == null ? 0 : e.zaehler1(), nurRinge || e.zaehler2() == null ? 0 : e.zaehler2(),
                nurRinge || e.zaehler3() == null ? 0 : e.zaehler3());
        return r.gleichstand().ergaenze(distanz, roh);
    }

    private static String wort(Turnier t) {
        return t.runde().parcours() ? "Gruppe" : "Scheibe";
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
