package de.apollon.server.ergebnis;

import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.wertung.Plausibilitaet;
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
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Zettelkontrolle (Wizard 5): Auch bei elektronischer Erfassung wird der Kontroll-Zettel am Laptop erfasst.
 * Die Zettelwerte werden ohne Blick auf die Tablet-Werte eingegeben und erst danach verglichen.
 * Bei einer Abweichung entscheidet das Wettkampfbüro, ob Zettel oder Tablet gilt. Das wird protokolliert.
 */
@Service
@Transactional
public class ZettelService {

    public enum Status { OFFEN, OK, ABWEICHUNG }

    public record Blatt(int startgruppe, int scheibe, int durchgang, Status status, int schuetzen) {
    }

    public record Uebersicht(String scheibenwort, String zaehler1, String zaehler2, int startgruppen, List<Blatt> blaetter,
                             long offen, long abweichungen, long ok) {
    }

    /** Vergleich je Schütze. Tablet-Werte erst sichtbar, wenn der Zettel für diesen Schützen erfasst ist. */
    public record Zeile(long teilnehmerId, char position, String name, String klasse, boolean tabletFertig,
                        Werte zettel, Werte tablet, Boolean gleich) {
    }

    public record Werte(int ringe, int zaehler1, int zaehler2) {
        static Werte von(de.apollon.domain.model.Ergebnis e) {
            return e == null ? null : new Werte(e.ringe(), e.zaehler1(), e.zaehler2());
        }
    }

    public record BlattDaten(int startgruppe, int scheibe, int durchgang, List<Zeile> zeilen, Blatt naechstesOffenes) {
    }

    public record Eintrag(long teilnehmerId, Integer ringe, Integer zaehler1, Integer zaehler2) {
    }

    public enum Gilt { ZETTEL, TABLET }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmerRepo;
    private final ErgebnisRepository ergebnisse;
    private final ErgebnisProtokollRepository protokoll;
    private final de.apollon.server.protokoll.AenderungService aenderungen;

    public ZettelService(TurnierRepository turniere, TeilnehmerRepository teilnehmerRepo, ErgebnisRepository ergebnisse,
                         ErgebnisProtokollRepository protokoll, de.apollon.server.protokoll.AenderungService aenderungen) {
        this.aenderungen = aenderungen;
        this.turniere = turniere;
        this.teilnehmerRepo = teilnehmerRepo;
        this.ergebnisse = ergebnisse;
        this.protokoll = protokoll;
    }

    /** Alle Blätter (Scheibe und Durchgang), für die eine elektronische Eingabe vorliegt. */
    @Transactional(readOnly = true)
    public Uebersicht uebersicht(long turnierId) {
        Turnier t = turnier(turnierId);
        Map<String, List<Ergebnis>> jeBlatt = new TreeMap<>();
        for (Ergebnis e : ergebnisse.imTurnier(turnierId)) {
            Teilnehmer x = e.getTeilnehmer();
            if (!e.braucheZettel() || x.getScheibe() == null || x.isAbmeldungEinzel()) continue;
            jeBlatt.computeIfAbsent(schluessel(x.getDurchgang(), x.getScheibe(), e.getDistanz()), k -> new ArrayList<>()).add(e);
        }
        List<Blatt> blaetter = new ArrayList<>();
        for (var eintrag : jeBlatt.entrySet()) {
            Ergebnis erstes = eintrag.getValue().get(0);
            blaetter.add(new Blatt(erstes.getTeilnehmer().getDurchgang(), erstes.getTeilnehmer().getScheibe(),
                    erstes.getDistanz(), status(eintrag.getValue()), eintrag.getValue().size()));
        }
        return new Uebersicht(wort(t), t.getTyp().schema().zaehler1(), t.getTyp().schema().zaehler2(), t.getDurchgaenge(),
                blaetter, blaetter.stream().filter(b -> b.status() == Status.OFFEN).count(),
                blaetter.stream().filter(b -> b.status() == Status.ABWEICHUNG).count(),
                blaetter.stream().filter(b -> b.status() == Status.OK).count());
    }

    @Transactional(readOnly = true)
    public BlattDaten blatt(long turnierId, int startgruppe, int scheibe, int durchgang) {
        Turnier t = turnier(turnierId);
        Map<Long, Ergebnis> nachTeilnehmer = new HashMap<>();
        ergebnisse.imTurnier(turnierId).stream().filter(e -> e.getDistanz() == durchgang)
                .forEach(e -> nachTeilnehmer.put(e.getTeilnehmer().getId(), e));
        List<Zeile> zeilen = teilnehmerRepo.alleImTurnier(turnierId).stream()
                .filter(x -> !x.isAbmeldungEinzel() && x.getDurchgang() == startgruppe && Objects.equals(x.getScheibe(), scheibe))
                .filter(x -> Auswertung.distanzen(x) >= durchgang)
                .sorted(Comparator.comparing(Teilnehmer::getPosition))
                .map(x -> {
                    Ergebnis e = nachTeilnehmer.get(x.getId());
                    boolean elektronisch = e != null && e.braucheZettel();
                    Werte zettel = elektronisch ? Werte.von(e.zettel()) : null;
                    Werte tablet = zettel != null ? Werte.von(e.wert()) : null;
                    return new Zeile(x.getId(), x.getPosition(), x.anzeigename(), x.getKlasse().getName(),
                            elektronisch && e.fertig(de.apollon.server.teilnehmer.Auflagen.rundenvorgabe(x).pfeileProDistanz()), zettel, tablet,
                            zettel == null ? null : zettel.equals(tablet));
                }).toList();
        if (zeilen.isEmpty()) {
            throw new IllegalArgumentException("Auf " + wort(t) + " " + scheibe + " schießt in der " + startgruppe + ". Startgruppe niemand.");
        }
        Blatt naechstes = uebersicht(turnierId).blaetter().stream()
                .filter(b -> b.status() == Status.OFFEN && !(b.startgruppe() == startgruppe && b.scheibe() == scheibe && b.durchgang() == durchgang))
                .findFirst().orElse(null);
        return new BlattDaten(startgruppe, scheibe, durchgang, zeilen, naechstes);
    }

    /** Zettelwerte speichern. Geprüft wird wie bei jeder Eingabe, verglichen wird danach. */
    public BlattDaten speichern(long turnierId, int startgruppe, int scheibe, int durchgang, List<Eintrag> eintraege, String von) {
        Turnier t = turnier(turnierId);
        Map<Long, Ergebnis> nachTeilnehmer = new HashMap<>();
        ergebnisse.imTurnier(turnierId).stream().filter(e -> e.getDistanz() == durchgang)
                .forEach(e -> nachTeilnehmer.put(e.getTeilnehmer().getId(), e));
        List<String> fehler = new ArrayList<>();
        for (Eintrag z : eintraege) {
            if (z.ringe() == null) continue;
            Ergebnis e = nachTeilnehmer.get(z.teilnehmerId());
            Teilnehmer x = e != null ? e.getTeilnehmer() : teilnehmerRepo.findByIdAndTurnierId(z.teilnehmerId(), turnierId)
                    .orElseThrow(() -> new IllegalArgumentException("Diesen Teilnehmer gibt es nicht."));
            if (x.getDurchgang() != startgruppe || !Objects.equals(x.getScheibe(), scheibe)) {
                throw new IllegalArgumentException(x.anzeigename() + " steht nicht auf diesem Zettel.");
            }
            if (e == null || !e.braucheZettel()) {
                fehler.add(x.anzeigename() + ": Am Tablet ist noch nichts erfasst. Ohne Tablet den Zettel über die Eingabe mit \"Nur Summen\" erfassen.");
                continue;
            }
            var wert = new de.apollon.domain.model.Ergebnis(z.ringe(), z.zaehler1() == null ? 0 : z.zaehler1(), z.zaehler2() == null ? 0 : z.zaehler2());
            Plausibilitaet.pruefe(wert, de.apollon.server.teilnehmer.Auflagen.rundenvorgabe(x).pfeileProDistanz(), t.getTyp().schema())
                    .forEach(m -> fehler.add(x.anzeigename() + ": " + m));
        }
        if (!fehler.isEmpty()) throw new IllegalArgumentException(String.join(" ", fehler));
        for (Eintrag z : eintraege) {
            if (z.ringe() == null) continue;
            nachTeilnehmer.get(z.teilnehmerId()).zettelSetzen(new de.apollon.domain.model.Ergebnis(z.ringe(),
                    z.zaehler1() == null ? 0 : z.zaehler1(), z.zaehler2() == null ? 0 : z.zaehler2()), von);
        }
        ergebnisse.flush();
        return blatt(turnierId, startgruppe, scheibe, durchgang);
    }

    /**
     * Abweichung auflösen. ZETTEL: das Ergebnis wird auf die Zettelwerte gesetzt (protokolliert), die Pfeile entfallen.
     * TABLET: der Zettel wird als falsch abgeschrieben gewertet, das Tablet-Ergebnis bleibt.
     */
    public BlattDaten entscheiden(long turnierId, long teilnehmerId, int durchgang, Gilt gilt, String von) {
        Ergebnis e = ergebnisse.imTurnier(turnierId).stream()
                .filter(x -> x.getTeilnehmer().getId() == teilnehmerId && x.getDistanz() == durchgang)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Dieses Ergebnis gibt es nicht."));
        if (e.zettel() == null) throw new IllegalArgumentException("Für diesen Schützen ist noch kein Zettel erfasst.");
        Teilnehmer x = e.getTeilnehmer();
        de.apollon.server.protokoll.Aenderungskontext.rolle(von);
        if (gilt == Gilt.ZETTEL) {
            aenderungen.protokolliere(x.getTurnier(), de.apollon.domain.protokoll.Aenderungsart.ERGEBNIS, e.getId(),
                    EingabeService.betrifft(x), x.getDurchgang(), durchgang + ". Durchgang, Zettel gilt",
                    EingabeService.text(e.wert(), e.pfeile()), EingabeService.text(e.zettel(), null));
            protokoll.save(new ErgebnisProtokoll(e.getId(), e.wert(), e.zettel(), von + " (Zettel gilt)"));
            e.setzen(e.zettel(), von);
            e.ohnePfeile();
            e.zettelSetzen(e.wert(), von);
        } else {
            aenderungen.protokolliere(x.getTurnier(), de.apollon.domain.protokoll.Aenderungsart.ZETTEL, e.getId(),
                    EingabeService.betrifft(x), x.getDurchgang(), durchgang + ". Durchgang, Tablet gilt, Zettel berichtigt",
                    EingabeService.text(e.zettel(), null), EingabeService.text(e.wert(), null));
            protokoll.save(new ErgebnisProtokoll(e.getId(), e.zettel(), e.wert(), von + " (Tablet gilt, Zettel berichtigt)"));
            e.zettelSetzen(e.wert(), von);
        }
        ergebnisse.flush();
        return blatt(turnierId, x.getDurchgang(), x.getScheibe(), durchgang);
    }

    private static Status status(List<Ergebnis> blatt) {
        if (blatt.stream().anyMatch(e -> e.zettel() != null && !e.zettel().equals(e.wert()))) return Status.ABWEICHUNG;
        if (blatt.stream().anyMatch(e -> e.zettel() == null)) return Status.OFFEN;
        return Status.OK;
    }

    private static String schluessel(int startgruppe, int scheibe, int durchgang) {
        return String.format("%02d|%04d|%02d", startgruppe, scheibe, durchgang);
    }

    private static String wort(Turnier t) {
        return t.getTyp() == Turniertyp.FELD || t.getTyp() == Turniertyp.DREI_D ? "Gruppe" : "Scheibe";
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
