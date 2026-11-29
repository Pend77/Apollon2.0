package de.apollon.server.gleichstand;

import de.apollon.domain.mannschaft.Vereinsmannschaften;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.wertung.Gleichstandsfall;
import de.apollon.domain.wertung.Gleichstandspruefung;
import de.apollon.domain.wertung.Platzierung;
import de.apollon.domain.wertung.Rangliste;
import de.apollon.domain.wertung.Wertungseintrag;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.finale.Finalmatch;
import de.apollon.server.finale.FinalmatchRepository;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Wizard 6 "Gleichstände klären". Das Programm findet Stechen und Los selbst (docs/02_Wizards.md W6). */
@Service
@Transactional
public class GleichstandService {

    public record Beteiligter(long id, String name, String verein, int ringe, int zaehler1, int zaehler2, int stechen, int los) {
    }

    public record Fall(Gleichstandsfall.Art art, boolean erledigt, int ringe, List<Beteiligter> beteiligte) {
    }

    public record KlassenStand(int nummer, String name, int finalgroesse, boolean vollstaendig, int fehlend,
                               List<Fall> faelle, List<String> auslosungen, boolean wiederholbar, boolean finaleBegonnen) {
        public boolean offen() {
            return !vollstaendig || faelle.stream().anyMatch(f -> !f.erledigt());
        }
    }

    public record Uebersicht(boolean finale, boolean vereinsmannschaften, String zaehler1, String zaehler2,
                             List<KlassenStand> klassen, int vereinsmannschaftenGebildet) {
    }

    private final TurnierRepository turniere;
    private final Auswertung auswertung;
    private final AuslosungRepository auslosungen;
    private final FinalmatchRepository finalmatches;
    private final MannschaftRepository mannschaften;
    private final SecureRandom zufall = new SecureRandom();

    public GleichstandService(TurnierRepository turniere, Auswertung auswertung, AuslosungRepository auslosungen,
                              FinalmatchRepository finalmatches, MannschaftRepository mannschaften) {
        this.turniere = turniere;
        this.auswertung = auswertung;
        this.auslosungen = auslosungen;
        this.finalmatches = finalmatches;
        this.mannschaften = mannschaften;
    }

    @Transactional(readOnly = true)
    public Uebersicht uebersicht(long turnierId) {
        Turnier t = turnier(turnierId);
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        List<KlassenStand> klassen = finalklassen(t).stream().map(k -> stand(t, k, staende)).toList();
        int gebildet = (int) mannschaften.alleImTurnier(turnierId).stream().filter(Mannschaft::isAutomatisch).count();
        return new Uebersicht(t.isFinale(), t.isVereinsmannschaften(), t.getTyp().schema().zaehler1(),
                t.getTyp().schema().zaehler2(), klassen, gebildet);
    }

    /** "Wer hat gewonnen?" Die Reihenfolge der IDs ist Sieger zuerst. Die Sortierwerte vergibt das Programm. */
    public Uebersicht stechen(long turnierId, int klasseNummer, List<Long> reihenfolge) {
        Turnier t = turnier(turnierId);
        Klasse k = t.klasse(klasseNummer);
        pruefeFinaleNichtBegonnen(k);
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        Fall fall = stand(t, k, staende).faelle().stream().filter(f -> f.art() == Gleichstandsfall.Art.STECHEN).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("In " + k.getName() + " ist kein Stechen nötig."));
        Set<Long> beteiligt = fall.beteiligte().stream().map(Beteiligter::id).collect(Collectors.toSet());
        if (!beteiligt.equals(new HashSet<>(reihenfolge)) || reihenfolge.size() != beteiligt.size()) {
            throw new IllegalArgumentException("Bitte alle Beteiligten des Stechens genau einmal in eine Reihenfolge bringen.");
        }
        Map<String, Integer> werte = Gleichstandspruefung.reihenfolgeZuWerten(reihenfolge.stream().map(String::valueOf).toList());
        staende.values().stream().map(Auswertung.Stand::teilnehmer)
                .filter(x -> x.getKlasse().getId().equals(k.getId()))
                .forEach(x -> x.setStechen(werte.getOrDefault(String.valueOf(x.getId()), 0)));
        setzungVerworfen(k);
        return uebersicht(turnierId);
    }

    /**
     * Lost völlig gleiche Schützen per Zufall aus (nur für die Setzliste des Finales).
     *
     * @param wiederholen einmal erlaubt, solange das Finale nicht begonnen hat
     */
    public Uebersicht losen(long turnierId, int klasseNummer, boolean wiederholen) {
        Turnier t = turnier(turnierId);
        Klasse k = t.klasse(klasseNummer);
        pruefeFinaleNichtBegonnen(k);
        List<Auslosung> bisher = auslosungen.findByKlasseIdOrderByAusgelostAm(k.getId());
        if (wiederholen) {
            if (bisher.isEmpty()) throw new IllegalArgumentException("Es wurde noch nicht gelost.");
            if (bisher.stream().anyMatch(Auslosung::isWiederholung)) {
                throw new IllegalArgumentException("Die Auslosung wurde schon einmal wiederholt.");
            }
        }
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        KlassenStand stand = stand(t, k, staende);
        List<Fall> losfaelle = stand.faelle().stream().filter(f -> f.art() == Gleichstandsfall.Art.LOS)
                .filter(f -> wiederholen || !f.erledigt()).toList();
        if (losfaelle.isEmpty()) throw new IllegalArgumentException("In " + k.getName() + " muss nicht gelost werden.");

        Map<Long, Teilnehmer> nachId = staende.values().stream().map(Auswertung.Stand::teilnehmer)
                .collect(Collectors.toMap(Teilnehmer::getId, x -> x));
        List<Gleichstandsfall> offene = new ArrayList<>();
        for (Fall f : losfaelle) {
            f.beteiligte().forEach(b -> nachId.get(b.id()).setLos(0));
            offene.add(new Gleichstandsfall(Gleichstandsfall.Art.LOS, f.beteiligte().stream()
                    .map(b -> Wertungseintrag.von(String.valueOf(b.id()), null)).toList(), false));
        }
        Map<String, Integer> werte = Gleichstandspruefung.lose(offene, zufall);
        werte.forEach((id, w) -> nachId.get(Long.valueOf(id)).setLos(w));

        String text = losfaelle.stream().map(f -> f.beteiligte().stream()
                        .sorted(Comparator.comparingInt((Beteiligter b) -> -werte.get(String.valueOf(b.id()))))
                        .map(Beteiligter::name).collect(Collectors.joining(" vor ")))
                .collect(Collectors.joining(". "));
        auslosungen.save(new Auslosung(t, k, text, wiederholen));
        setzungVerworfen(k);
        return uebersicht(turnierId);
    }

    /**
     * Bildet Vereinsmannschaften aus den Besten je Verein (Funktionslandkarte 13.2.1).
     * Annahme: je Bogenart über alle Altersklassen, 3 Schützen je Mannschaft. Vorher automatisch gebildete werden ersetzt.
     */
    public Uebersicht vereinsmannschaftenBilden(long turnierId) {
        Turnier t = turnier(turnierId);
        if (!t.isVereinsmannschaften()) {
            throw new IllegalArgumentException("Vereinsmannschaften wurden beim Anlegen des Turniers nicht gewählt.");
        }
        mannschaften.alleImTurnier(turnierId).stream().filter(Mannschaft::isAutomatisch).forEach(mannschaften::delete);
        mannschaften.flush();
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        for (Bogenart bogen : Bogenart.values()) {
            List<Auswertung.Stand> kandidaten = staende.values().stream()
                    .filter(s -> s.vollstaendig() && s.teilnehmer().getKlasse().getBogenart() == bogen
                            && !s.teilnehmer().isAbmeldungMannschaft())
                    .toList();
            Map<String, Auswertung.Stand> nachId = kandidaten.stream()
                    .collect(Collectors.toMap(s -> String.valueOf(s.teilnehmer().getId()), s -> s));
            List<Vereinsmannschaften.Vorschlag> vorschlaege = Vereinsmannschaften.bilde(kandidaten.stream()
                            .map(s -> new Vereinsmannschaften.Kandidat(String.valueOf(s.teilnehmer().getId()),
                                    s.teilnehmer().getSchuetze().vereinsname(), s.summe())).toList(),
                    3, t.getTyp().schema());
            for (Vereinsmannschaften.Vorschlag v : vorschlaege) {
                List<Teilnehmer> mitglieder = v.mitglieder().stream().map(id -> nachId.get(id).teilnehmer()).toList();
                Teilnehmer erster = mitglieder.get(0);
                mannschaften.save(new Mannschaft(t, erster.getKlasse(), v.name() + " (" + bogen.bezeichnung() + ")",
                        erster.getSchuetze().getVerein(), true, mitglieder));
            }
        }
        return uebersicht(turnierId);
    }

    private KlassenStand stand(Turnier t, Klasse k, Map<Long, Auswertung.Stand> staende) {
        List<Auswertung.Stand> inKlasse = staende.values().stream()
                .filter(s -> s.teilnehmer().getKlasse().getId().equals(k.getId())).toList();
        int fehlend = (int) inKlasse.stream().filter(s -> !s.vollstaendig()).count();
        boolean vollstaendig = !inKlasse.isEmpty() && fehlend == 0;
        List<Fall> faelle = new ArrayList<>();
        if (vollstaendig) {
            Map<String, Auswertung.Stand> nachId = inKlasse.stream()
                    .collect(Collectors.toMap(s -> String.valueOf(s.teilnehmer().getId()), s -> s));
            List<Wertungseintrag> eintraege = inKlasse.stream().map(s -> new Wertungseintrag(String.valueOf(s.teilnehmer().getId()),
                    s.summe(), s.teilnehmer().getStechen(), s.teilnehmer().getLos())).toList();
            Gleichstandspruefung.stechen(eintraege, k.getFinalEinzel()).forEach(f -> faelle.add(fall(f, nachId)));
            // Los nur, wenn es um die Setzliste des Finales geht: mindestens einer der Gleichen liegt im Finalfeld
            Map<String, Integer> plaetze = Rangliste.berechne(t.getTyp().schema(), eintraege).stream()
                    .filter(p -> p.platz() != null)
                    .collect(Collectors.toMap(p -> p.eintrag().id(), Platzierung::platz));
            Gleichstandspruefung.los(eintraege, t.getTyp().schema()).stream()
                    .filter(f -> f.beteiligte().stream().anyMatch(e -> plaetze.get(e.id()) <= k.getFinalEinzel()))
                    .forEach(f -> faelle.add(fall(f, nachId)));
        }
        List<Auslosung> bisher = auslosungen.findByKlasseIdOrderByAusgelostAm(k.getId());
        boolean begonnen = finalmatches.begonnen(k.getId());
        List<String> protokoll = bisher.stream().map(a -> a.getAusgelostAm().toString().replace('T', ' ').substring(0, 16)
                + (a.isWiederholung() ? " (wiederholt): " : ": ") + a.getErgebnis()).toList();
        return new KlassenStand(k.getNummer(), k.getName(), k.getFinalEinzel(), vollstaendig, fehlend, faelle, protokoll,
                !bisher.isEmpty() && bisher.stream().noneMatch(Auslosung::isWiederholung) && !begonnen, begonnen);
    }

    private static Fall fall(Gleichstandsfall f, Map<String, Auswertung.Stand> nachId) {
        List<Beteiligter> b = f.beteiligte().stream().map(e -> {
            Teilnehmer x = nachId.get(e.id()).teilnehmer();
            var s = nachId.get(e.id()).summe();
            return new Beteiligter(x.getId(), x.anzeigename(), x.getSchuetze().vereinsname(), s.ringe(), s.zaehler1(),
                    s.zaehler2(), x.getStechen(), x.getLos());
        }).toList();
        return new Fall(f.art(), f.erledigt(), b.get(0).ringe(), b);
    }

    private List<Klasse> finalklassen(Turnier t) {
        if (!t.isFinale() || !t.getTyp().finaleMoeglich()) return List.of();
        return t.getKlassen().stream().filter(k -> k.getFinalEinzel() > 0).toList();
    }

    private void pruefeFinaleNichtBegonnen(Klasse k) {
        if (finalmatches.begonnen(k.getId())) {
            throw new IllegalArgumentException("Das Finale von " + k.getName() + " hat schon begonnen. Die Setzliste steht fest.");
        }
    }

    /** Ändert sich die Setzliste, wird ein noch nicht begonnener Finalbaum neu erzeugt. */
    private void setzungVerworfen(Klasse k) {
        List<Finalmatch> m = finalmatches.derKlasse(k.getId());
        if (!m.isEmpty()) finalmatches.deleteAll(m);
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
