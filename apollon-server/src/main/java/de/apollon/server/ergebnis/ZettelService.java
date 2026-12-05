package de.apollon.server.ergebnis;

import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.domain.wertung.Pfeilwertung;
import de.apollon.domain.wertung.Plausibilitaet;
import de.apollon.domain.zettel.Ergebnisstatus;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.protokoll.Aenderungskontext;
import de.apollon.server.teilnehmer.Auflagen;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Zettelerfassung am Laptop (Wizard 5). Der unterschriebene Papierzettel ist das führende Dokument, das elektronische
 * Ergebnis nur vorläufig (07_Neue_Anforderungen D1). Der Zettel wird ohne Blick auf die Tablet-Werte eingegeben.
 * Weicht er ab, gilt immer der Zettel, eine Wahl „Tablet gilt“ gibt es nicht. Hat das Büro falsch abgetippt, wird der
 * Zettel neu erfasst. Amtlich wird ein Ergebnis erst mit beiden Unterschriften (04_Offene_Fragen Nr. 37).
 */
@Service
@Transactional
public class ZettelService {

    /** Stand eines Blatts: der schlechteste Status seiner Zeilen. */
    public enum Status { OFFEN, UNTERSCHRIFT, BEANSTANDET, AMTLICH }

    public record Blatt(int startgruppe, int scheibe, int durchgang, Status status, int schuetzen) {
    }

    /**
     * @param offen        Blätter, deren Zettel noch nicht erfasst ist
     * @param unterschrift Blätter, auf denen eine Unterschrift fehlt
     * @param abweichungen Zeilen, in denen der Zettel das Tablet ersetzt hat (nur zur Information)
     */
    public record Uebersicht(String scheibenwort, String zaehler1, String zaehler2, String zaehler3,
                             List<EingabeService.ZaehlerFeld> zaehlerFelder, int startgruppen, List<Blatt> blaetter,
                             long offen, long unterschrift, long beanstandet, long amtlich, long abweichungen) {
    }

    /**
     * Eine Zeile des Zettels. Die Werte des Tablets sind erst sichtbar, wenn der Zettel für diesen Schützen erfasst ist.
     *
     * @param zettelSumme Summe, wie sie auf dem Zettel steht
     * @param gleich      true, wenn Zettel und Tablet übereinstimmen, null ohne Zettel
     * @param meldung     was das Büro jetzt tun soll, z. B. „Zettel zur Unterschrift zurückgeben“
     */
    public record Zeile(long teilnehmerId, char position, String name, String klasse, boolean tabletFertig,
                        Werte zettel, Werte tablet, Boolean gleich, Integer zettelSumme, List<String> zettelPfeile,
                        boolean unterschriftSchuetze, boolean unterschriftSchreiber, Ergebnisstatus status,
                        String statusText, String meldung) {
    }

    public record Werte(int ringe, int zaehler1, int zaehler2, int zaehler3) {
        static Werte von(de.apollon.domain.model.Ergebnis e) {
            return e == null ? null : new Werte(e.ringe(), e.zaehler1(), e.zaehler2(), e.zaehler3());
        }
    }

    public record BlattDaten(int startgruppe, int scheibe, int durchgang, List<Zeile> zeilen, Blatt naechstesOffenes) {
    }

    /**
     * Zettelwerte eines Schützen. ringe ist die Summe, wie sie auf dem Zettel steht. Sind die Pfeile eingetippt,
     * rechnet das Programm Pfeilsumme und Zähler selbst und wendet die Zettelregel des Regelwerks an.
     * Unterschriften null = unverändert.
     */
    public record Eintrag(long teilnehmerId, Integer ringe, Integer zaehler1, Integer zaehler2, Integer zaehler3,
                          List<String> pfeile, Boolean unterschriftSchuetze, Boolean unterschriftSchreiber) {
        boolean mitPfeilen() {
            return pfeile != null && !pfeile.isEmpty();
        }

        List<String> pfeilListe() {
            return mitPfeilen() ? pfeile.stream().map(p -> p.trim().toUpperCase(Locale.ROOT)).toList() : null;
        }
    }

    /** Unterschriften eines Schützen auf einem schon erfassten Zettel. */
    public record Unterschrift(long teilnehmerId, boolean schuetze, boolean schreiber) {
    }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmerRepo;
    private final ErgebnisRepository ergebnisse;
    private final ErgebnisProtokollRepository protokoll;
    private final AenderungService aenderungen;

    public ZettelService(TurnierRepository turniere, TeilnehmerRepository teilnehmerRepo, ErgebnisRepository ergebnisse,
                         ErgebnisProtokollRepository protokoll, AenderungService aenderungen) {
        this.aenderungen = aenderungen;
        this.turniere = turniere;
        this.teilnehmerRepo = teilnehmerRepo;
        this.ergebnisse = ergebnisse;
        this.protokoll = protokoll;
    }

    /** Alle Blätter (Scheibe und Durchgang), für die ein Ergebnis vorliegt. */
    @Transactional(readOnly = true)
    public Uebersicht uebersicht(long turnierId) {
        Turnier t = turnier(turnierId);
        Map<String, List<Ergebnis>> jeBlatt = new TreeMap<>();
        long abweichungen = 0;
        for (Ergebnis e : ergebnisse.imTurnier(turnierId)) {
            Teilnehmer x = e.getTeilnehmer();
            if (x.getScheibe() == null || x.isAbmeldungEinzel()) continue;
            jeBlatt.computeIfAbsent(schluessel(x.getDurchgang(), x.getScheibe(), e.getDistanz()), k -> new ArrayList<>()).add(e);
            if (e.zettel() != null && !e.tablet().equals(e.wert())) abweichungen++;
        }
        List<Blatt> blaetter = new ArrayList<>();
        for (var eintrag : jeBlatt.entrySet()) {
            Ergebnis erstes = eintrag.getValue().get(0);
            blaetter.add(new Blatt(erstes.getTeilnehmer().getDurchgang(), erstes.getTeilnehmer().getScheibe(),
                    erstes.getDistanz(), status(eintrag.getValue()), eintrag.getValue().size()));
        }
        return new Uebersicht(wort(t), t.gleichstand().bezeichnung(1), t.gleichstand().bezeichnung(2),
                t.gleichstand().bezeichnung(3), EingabeService.ZaehlerFeld.von(t.gleichstand()), t.getDurchgaenge(),
                blaetter, anzahl(blaetter, Status.OFFEN), anzahl(blaetter, Status.UNTERSCHRIFT),
                anzahl(blaetter, Status.BEANSTANDET), anzahl(blaetter, Status.AMTLICH), abweichungen);
    }

    @Transactional(readOnly = true)
    public BlattDaten blatt(long turnierId, int startgruppe, int scheibe, int durchgang) {
        Turnier t = turnier(turnierId);
        Map<Long, Ergebnis> nachTeilnehmer = nachTeilnehmer(turnierId, durchgang);
        List<Zeile> zeilen = teilnehmerRepo.alleImTurnier(turnierId).stream()
                .filter(x -> !x.isAbmeldungEinzel() && x.getDurchgang() == startgruppe && Objects.equals(x.getScheibe(), scheibe))
                .filter(x -> Auswertung.distanzen(x) >= durchgang)
                .sorted(Comparator.comparing(Teilnehmer::getPosition))
                .map(x -> zeile(x, nachTeilnehmer.get(x.getId()), durchgang))
                .toList();
        if (zeilen.isEmpty()) {
            throw new IllegalArgumentException("Auf " + wort(t) + " " + scheibe + " schießt in der " + startgruppe + ". Startgruppe niemand.");
        }
        Blatt naechstes = uebersicht(turnierId).blaetter().stream()
                .filter(b -> b.status() == Status.OFFEN && !(b.startgruppe() == startgruppe && b.scheibe() == scheibe && b.durchgang() == durchgang))
                .findFirst().orElse(null);
        return new BlattDaten(startgruppe, scheibe, durchgang, zeilen, naechstes);
    }

    private static Zeile zeile(Teilnehmer x, Ergebnis e, int durchgang) {
        boolean erfasst = e != null && e.zettel() != null;
        Werte zettel = erfasst ? Werte.von(e.zettel()) : null;
        Werte tablet = erfasst ? Werte.von(e.tablet()) : null;
        Ergebnisstatus status = e == null ? null : e.status();
        String meldung = e == null ? null
                : e.getZettelHinweis() != null ? e.getZettelHinweis()
                : status == Ergebnisstatus.ZETTEL_ERFASST ? "Zettel zur Unterschrift zurückgeben."
                : null;
        return new Zeile(x.getId(), x.getPosition(), x.anzeigename(), x.getKlasse().getName(),
                e != null && e.fertig(Auflagen.rundenvorgabe(x).distanz(durchgang).pfeileProDistanz()),
                zettel, tablet, zettel == null ? null : zettel.equals(tablet), erfasst ? e.getZettelSumme() : null,
                erfasst ? e.zettelPfeile() : null, e != null && e.isUnterschriftSchuetze(),
                e != null && e.isUnterschriftSchreiber(), status, status == null ? null : status.bezeichnung(), meldung);
    }

    /**
     * Zettelwerte speichern. Geprüft wird wie bei jeder Eingabe. Weicht der Zettel vom Ergebnis ab, gilt der Zettel
     * (protokolliert). Die Tablet-Werte bleiben zur Anzeige stehen.
     */
    public BlattDaten speichern(long turnierId, int startgruppe, int scheibe, int durchgang, List<Eintrag> eintraege, String von) {
        Turnier t = turnier(turnierId);
        Aenderungskontext.rolle(von);
        Map<Long, Ergebnis> nachTeilnehmer = nachTeilnehmer(turnierId, durchgang);
        List<String> fehler = new ArrayList<>();
        Map<Long, de.apollon.domain.model.Ergebnis> gueltig = new HashMap<>();
        for (Eintrag z : eintraege) {
            if (z.ringe() == null && !z.mitPfeilen()) continue;
            Ergebnis e = nachTeilnehmer.get(z.teilnehmerId());
            Teilnehmer x = e != null ? e.getTeilnehmer() : teilnehmerRepo.findByIdAndTurnierId(z.teilnehmerId(), turnierId)
                    .orElseThrow(() -> new IllegalArgumentException("Diesen Teilnehmer gibt es nicht."));
            if (x.getDurchgang() != startgruppe || !Objects.equals(x.getScheibe(), scheibe)) {
                throw new IllegalArgumentException(x.anzeigename() + " steht nicht auf diesem Zettel.");
            }
            if (e == null) {
                fehler.add(x.anzeigename() + ": Am Tablet ist noch nichts erfasst. Ohne Tablet den Zettel über die Eingabe mit \"Nur Summen\" erfassen.");
                continue;
            }
            var r = Auflagen.rundenvorgabe(x).distanz(durchgang);
            List<String> m;
            de.apollon.domain.model.Ergebnis wert;
            if (z.mitPfeilen()) {
                m = Pfeilwertung.pruefe(r, z.pfeilListe());
                if (!m.isEmpty()) {
                    m.forEach(text -> fehler.add(x.anzeigename() + ": " + text));
                    continue;
                }
                // Pfeile des Zettels eingetippt: Summenfehler nach der Zettelregel des Regelwerks (07 D1 Punkt 5)
                var pfeilwert = Pfeilwertung.werte(r, durchgang, z.pfeilListe()).ergebnis();
                int summe = t.regeln().zettelregel(t.runde())
                        .summe(z.ringe() == null ? pfeilwert.ringe() : z.ringe(), pfeilwert.ringe());
                wert = new de.apollon.domain.model.Ergebnis(summe, pfeilwert.zaehler1(), pfeilwert.zaehler2(), pfeilwert.zaehler3());
            } else {
                wert = r.gleichstand().ergaenze(durchgang, new de.apollon.domain.model.Ergebnis(z.ringe(),
                        z.zaehler1() == null ? 0 : z.zaehler1(), z.zaehler2() == null ? 0 : z.zaehler2(),
                        z.zaehler3() == null ? 0 : z.zaehler3()));
                m = Plausibilitaet.pruefe(wert, r.pfeileProDistanz(), r);
            }
            m.forEach(text -> fehler.add(x.anzeigename() + ": " + text));
            gueltig.put(z.teilnehmerId(), wert);
        }
        if (!fehler.isEmpty()) throw new IllegalArgumentException(String.join(" ", fehler));
        for (Eintrag z : eintraege) {
            var wert = gueltig.get(z.teilnehmerId());
            if (wert == null) continue;
            Ergebnis e = nachTeilnehmer.get(z.teilnehmerId());
            Teilnehmer x = e.getTeilnehmer();
            List<String> pfeile = z.pfeilListe();
            if (!wert.equals(e.wert())) {
                // Der Zettel gilt (WA Book 3, 12.1.1, DBSV WKO 1.6.7, DSB SpO 6.3.6.1.6)
                aenderungen.protokolliere(t, Aenderungsart.ERGEBNIS, e.getId(), EingabeService.betrifft(x), x.getDurchgang(),
                        durchgang + ". Durchgang, Zettel gilt", EingabeService.text(e.wert(), e.pfeile()),
                        EingabeService.text(wert, pfeile));
                protokoll.save(new ErgebnisProtokoll(e.getId(), e.wert(), wert, von + " (Zettel gilt)"));
                e.tabletMerken();
                if (pfeile != null) e.setzePfeile(pfeile, wert, von);
                else {
                    e.setzen(wert, von);
                    e.ohnePfeile();
                }
            }
            e.zettelSetzen(wert, von);
            e.zettelRohSetzen(z.ringe() == null ? wert.ringe() : z.ringe(), pfeile);
            if (e.isBeanstandet()) {
                aenderungen.protokolliere(t, Aenderungsart.ERGEBNIS, e.getId(), EingabeService.betrifft(x), x.getDurchgang(),
                        durchgang + ". Durchgang, Zettel", "beanstandet", "Zettel liegt vor");
                e.beanstanden(false);
            }
            unterschriftenSetzen(t, e, z.unterschriftSchuetze() == null ? e.isUnterschriftSchuetze() : z.unterschriftSchuetze(),
                    z.unterschriftSchreiber() == null ? e.isUnterschriftSchreiber() : z.unterschriftSchreiber());
        }
        ergebnisse.flush();
        return blatt(turnierId, startgruppe, scheibe, durchgang);
    }

    /** „Schütze hat unterschrieben“ und „Schreiber hat unterschrieben“ für schon erfasste Zettel. */
    public BlattDaten unterschriften(long turnierId, int startgruppe, int scheibe, int durchgang, List<Unterschrift> liste, String von) {
        Turnier t = turnier(turnierId);
        Aenderungskontext.rolle(von);
        Map<Long, Ergebnis> nachTeilnehmer = nachTeilnehmer(turnierId, durchgang);
        for (Unterschrift u : liste) {
            Ergebnis e = nachTeilnehmer.get(u.teilnehmerId());
            if (e == null || e.getTeilnehmer().getDurchgang() != startgruppe || !Objects.equals(e.getTeilnehmer().getScheibe(), scheibe)) {
                throw new IllegalArgumentException("Dieses Ergebnis steht nicht auf diesem Zettel.");
            }
            if (e.zettel() == null) {
                throw new IllegalArgumentException(e.getTeilnehmer().anzeigename() + ": Bitte erst die Werte vom Zettel eintippen.");
            }
            unterschriftenSetzen(t, e, u.schuetze(), u.schreiber());
        }
        ergebnisse.flush();
        return blatt(turnierId, startgruppe, scheibe, durchgang);
    }

    private void unterschriftenSetzen(Turnier t, Ergebnis e, boolean schuetze, boolean schreiber) {
        if (schuetze == e.isUnterschriftSchuetze() && schreiber == e.isUnterschriftSchreiber()) return;
        Teilnehmer x = e.getTeilnehmer();
        aenderungen.protokolliere(t, Aenderungsart.ZETTEL, e.getId(), EingabeService.betrifft(x), x.getDurchgang(),
                e.getDistanz() + ". Durchgang, Unterschriften",
                unterschriftText(e.isUnterschriftSchuetze(), e.isUnterschriftSchreiber()), unterschriftText(schuetze, schreiber));
        e.unterschriften(schuetze, schreiber);
    }

    private static String unterschriftText(boolean schuetze, boolean schreiber) {
        if (schuetze && schreiber) return "Schütze und Schreiber";
        if (schuetze) return "nur Schütze";
        if (schreiber) return "nur Schreiber";
        return "keine";
    }

    /**
     * „Zettel neu erfassen“: Das Büro hat falsch abgetippt. Werte und Unterschriften des Zettels entfallen, der alte
     * Eintrag bleibt im Protokoll. Das Ergebnis bleibt, bis der Zettel neu eingegeben ist.
     */
    public BlattDaten neuErfassen(long turnierId, long teilnehmerId, int durchgang, String von) {
        Ergebnis e = ergebnis(turnierId, teilnehmerId, durchgang);
        if (e.zettel() == null) throw new IllegalArgumentException("Für diesen Schützen ist noch kein Zettel erfasst.");
        Teilnehmer x = e.getTeilnehmer();
        Aenderungskontext.rolle(von);
        aenderungen.protokolliere(x.getTurnier(), Aenderungsart.ZETTEL, e.getId(), EingabeService.betrifft(x), x.getDurchgang(),
                durchgang + ". Durchgang, Zettel wird neu erfasst", EingabeService.text(e.zettel(), e.zettelPfeile()), null);
        e.zettelVerwerfen();
        ergebnisse.flush();
        return blatt(turnierId, x.getDurchgang(), x.getScheibe(), durchgang);
    }

    /**
     * „Zettel fehlt oder ist nicht unterschrieben“ festhalten (04_Offene_Fragen Nr. 37). Das Ergebnis zählt dann nicht.
     * Ein amtliches Ergebnis lässt sich nicht beanstanden. {@code ja = false} nimmt die Beanstandung zurück.
     */
    public BlattDaten beanstanden(long turnierId, long teilnehmerId, int durchgang, boolean ja, String von) {
        Ergebnis e = ergebnis(turnierId, teilnehmerId, durchgang);
        Teilnehmer x = e.getTeilnehmer();
        if (ja == e.isBeanstandet()) return blatt(turnierId, x.getDurchgang(), x.getScheibe(), durchgang);
        if (ja && e.status() == Ergebnisstatus.AMTLICH) {
            throw new IllegalArgumentException("Der Zettel ist erfasst und unterschrieben. Das Ergebnis ist amtlich.");
        }
        Aenderungskontext.rolle(von);
        aenderungen.protokolliere(x.getTurnier(), Aenderungsart.ERGEBNIS, e.getId(), EingabeService.betrifft(x), x.getDurchgang(),
                durchgang + ". Durchgang, Zettel", ja ? "Ergebnis zählt" : "beanstandet",
                ja ? "beanstandet, Zettel fehlt oder ist nicht unterschrieben" : "Ergebnis zählt");
        e.beanstanden(ja);
        ergebnisse.flush();
        return blatt(turnierId, x.getDurchgang(), x.getScheibe(), durchgang);
    }

    private Ergebnis ergebnis(long turnierId, long teilnehmerId, int durchgang) {
        return ergebnisse.imTurnier(turnierId).stream()
                .filter(x -> x.getTeilnehmer().getId() == teilnehmerId && x.getDistanz() == durchgang)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Dieses Ergebnis gibt es nicht."));
    }

    private Map<Long, Ergebnis> nachTeilnehmer(long turnierId, int durchgang) {
        Map<Long, Ergebnis> out = new HashMap<>();
        ergebnisse.imTurnier(turnierId).stream().filter(e -> e.getDistanz() == durchgang)
                .forEach(e -> out.put(e.getTeilnehmer().getId(), e));
        return out;
    }

    private static Status status(List<Ergebnis> blatt) {
        if (blatt.stream().anyMatch(e -> e.status() == Ergebnisstatus.VORLAEUFIG)) return Status.OFFEN;
        if (blatt.stream().anyMatch(e -> e.status() == Ergebnisstatus.ZETTEL_ERFASST)) return Status.UNTERSCHRIFT;
        if (blatt.stream().anyMatch(e -> e.status() == Ergebnisstatus.BEANSTANDET)) return Status.BEANSTANDET;
        return Status.AMTLICH;
    }

    private static long anzahl(List<Blatt> blaetter, Status s) {
        return blaetter.stream().filter(b -> b.status() == s).count();
    }

    private static String schluessel(int startgruppe, int scheibe, int durchgang) {
        return String.format("%02d|%04d|%02d", startgruppe, scheibe, durchgang);
    }

    private static String wort(Turnier t) {
        return t.runde().parcours() ? "Gruppe" : "Scheibe";
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
