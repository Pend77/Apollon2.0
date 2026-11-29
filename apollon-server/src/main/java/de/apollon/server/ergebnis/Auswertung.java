package de.apollon.server.ergebnis;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.planung.Einheiten;
import de.apollon.domain.wertung.Platzierung;
import de.apollon.domain.wertung.Rangliste;
import de.apollon.domain.wertung.Wertungseintrag;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Gemeinsame Auswertung für Turniertag, Monitor, Gleichstände, Finale und Abschluss.
 * Ein Teilnehmer ist vollständig, wenn alle seine Distanzen erfasst sind.
 */
@Service
@Transactional(readOnly = true)
public class Auswertung {

    /**
     * Stand eines Teilnehmers.
     *
     * @param distanzen Distanz-Nummer zu Ergebnis
     * @param unfertig Distanzen, in denen noch nicht alle Pfeile eingegeben sind (Zwischenstand)
     */
    public record Stand(Teilnehmer teilnehmer, int soll, Map<Integer, Ergebnis> distanzen, java.util.Set<Integer> unfertig) {
        public boolean vollstaendig() {
            return distanzen.size() - unfertig.size() >= soll;
        }

        public boolean distanzFertig(int distanz) {
            return distanzen.containsKey(distanz) && !unfertig.contains(distanz);
        }

        public Ergebnis summe() {
            return distanzen.values().stream().reduce(Ergebnis.NULL, Ergebnis::plus);
        }

        public boolean begonnen() {
            return !distanzen.isEmpty();
        }
    }

    /** Eine Zeile der Rangliste mit dem zugehörigen Teilnehmer. */
    public record Rang(Platzierung platzierung, Stand stand) {
    }

    private final TeilnehmerRepository teilnehmer;
    private final ErgebnisRepository ergebnisse;

    public Auswertung(TeilnehmerRepository teilnehmer, ErgebnisRepository ergebnisse) {
        this.teilnehmer = teilnehmer;
        this.ergebnisse = ergebnisse;
    }

    public static int distanzen(Teilnehmer x) {
        Turnier t = x.getTurnier();
        Klasse k = x.getKlasse();
        return Einheiten.distanzen(t.getTyp(), t.getDistanzen(), k.getBogenart(), k.getAltersklasse(), t.isMeisterschaft());
    }

    /** Stand aller nicht abgemeldeten Teilnehmer, nach Teilnehmer-ID. */
    public Map<Long, Stand> staende(long turnierId) {
        List<Teilnehmer> alle = teilnehmer.alleImTurnier(turnierId);
        int proDistanz = alle.isEmpty() ? Integer.MAX_VALUE : alle.get(0).getTurnier().getTyp().pfeileProDistanz();
        Map<Long, Map<Integer, Ergebnis>> jeTeilnehmer = new HashMap<>();
        Map<Long, java.util.Set<Integer>> unfertig = new HashMap<>();
        for (var e : ergebnisse.imTurnier(turnierId)) {
            long id = e.getTeilnehmer().getId();
            jeTeilnehmer.computeIfAbsent(id, k -> new TreeMap<>()).put(e.getDistanz(), e.wert());
            if (!e.fertig(proDistanz)) {
                unfertig.computeIfAbsent(id, k -> new java.util.HashSet<>()).add(e.getDistanz());
            }
        }
        Map<Long, Stand> out = new HashMap<>();
        for (Teilnehmer x : alle) {
            if (x.isAbmeldungEinzel()) continue;
            out.put(x.getId(), new Stand(x, distanzen(x), jeTeilnehmer.getOrDefault(x.getId(), Map.of()),
                    unfertig.getOrDefault(x.getId(), java.util.Set.of())));
        }
        return out;
    }

    /**
     * Rangliste einer Klasse nach SpO.
     *
     * @param nurVollstaendige true für amtliche Listen: wer noch nicht alle Distanzen hat, steht ohne Platz am Ende.
     *                         false für den Monitor: Zwischenstand nach den bisher erfassten Distanzen.
     */
    public List<Rang> rangliste(Turnier t, Klasse k, Map<Long, Stand> staende, boolean nurVollstaendige) {
        Map<String, Stand> nachId = new HashMap<>();
        List<Wertungseintrag> eintraege = staende.values().stream()
                .filter(s -> s.teilnehmer().getKlasse().getId().equals(k.getId()))
                .map(s -> {
                    nachId.put(String.valueOf(s.teilnehmer().getId()), s);
                    boolean gewertet = nurVollstaendige ? s.vollstaendig() : s.begonnen();
                    return new Wertungseintrag(String.valueOf(s.teilnehmer().getId()), gewertet ? s.summe() : null,
                            s.teilnehmer().getStechen(), s.teilnehmer().getLos());
                }).toList();
        return Rangliste.berechne(t.getTyp().schema(), eintraege).stream()
                .map(p -> new Rang(p, nachId.get(p.eintrag().id()))).toList();
    }
}
