package de.apollon.server.ergebnis;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.monitor.Platzverlauf;
import de.apollon.domain.wertung.Pfeilwertung;
import de.apollon.domain.wertung.Platzierung;
import de.apollon.domain.wertung.Rangliste;
import de.apollon.domain.wertung.Wertungseintrag;
import de.apollon.server.teilnehmer.Auflagen;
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
     * @param beanstandet true, wenn ein Zettel beanstandet ist (07 D1). Das Ergebnis zählt dann nicht, der Teilnehmer
     *                    bekommt keinen Platz und nimmt an Stechen und Finale nicht teil.
     * @param vorlaeufig  true, wenn mindestens ein Ergebnis noch nicht amtlich ist (Anzeige „vorläufig“)
     * @param zweite      true, wenn das Turnier die zweite Runde ist (14 M20). Dann zählt die erste mit.
     * @param erste       Stand derselben Person in derselben Klasse der ersten Runde, null wenn sie dort fehlt
     */
    public record Stand(Teilnehmer teilnehmer, int soll, Map<Integer, Ergebnis> distanzen, java.util.Set<Integer> unfertig,
                        boolean beanstandet, boolean vorlaeufig, boolean zweite, Stand erste) {
        /** Mit beiden Runden, wenn es eine erste gibt (04 Nr. 50: Jeder startet in beiden). */
        public boolean vollstaendig() {
            return eigeneVollstaendig() && (!zweite || (erste != null && erste.vollstaendig()));
        }

        /** Nur die Durchgänge dieses Turniers. */
        public boolean eigeneVollstaendig() {
            return distanzen.size() - unfertig.size() >= soll;
        }

        /** Dieser Stand ohne die erste Runde, für die Liste je Runde und für Rekorde. */
        public Stand nurEigene() {
            return zweite ? new Stand(teilnehmer, soll, distanzen, unfertig, beanstandet, vorlaeufig, false, null) : this;
        }

        /** Alle Durchgänge in der Reihenfolge, in der geschossen wurde, die der ersten Runde zuerst. */
        public List<Ergebnis> alleDurchgaenge() {
            return java.util.stream.Stream.concat(erste == null ? java.util.stream.Stream.of() : erste.distanzen().values().stream(),
                    distanzen.values().stream()).toList();
        }

        public boolean distanzFertig(int distanz) {
            return distanzen.containsKey(distanz) && !unfertig.contains(distanz);
        }

        public Ergebnis summe() {
            return alleDurchgaenge().stream().reduce(Ergebnis.NULL, Ergebnis::plus);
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
    private final de.apollon.server.finale.FinalmatchRepository finalmatches;

    public Auswertung(TeilnehmerRepository teilnehmer, ErgebnisRepository ergebnisse,
                      de.apollon.server.finale.FinalmatchRepository finalmatches) {
        this.teilnehmer = teilnehmer;
        this.ergebnisse = ergebnisse;
        this.finalmatches = finalmatches;
    }

    public static int distanzen(Teilnehmer x) {
        return Auflagen.rundenvorgabe(x).distanzen();
    }

    /**
     * true, wenn bei einem Teilnehmer der Klasse Stechen oder Los für eine andere Summe gesetzt wurden als die
     * aktuelle. Dann ist die Entscheidung überholt und gilt für die ganze Klasse nicht mehr.
     */
    public static boolean gleichstandUeberholt(List<Stand> inKlasse) {
        return inKlasse.stream().anyMatch(s -> s.teilnehmer().gleichstandUeberholt(s.vollstaendig() ? s.summe() : null));
    }

    /** Stand aller nicht abgemeldeten Teilnehmer, nach Teilnehmer-ID. */
    public Map<Long, Stand> staende(long turnierId) {
        List<Teilnehmer> alle = teilnehmer.alleImTurnier(turnierId);
        Map<Long, de.apollon.domain.planung.Rundenvorgabe> vorgabe = new HashMap<>();
        alle.forEach(x -> vorgabe.put(x.getId(), Auflagen.rundenvorgabe(x)));
        Map<Long, Map<Integer, Ergebnis>> jeTeilnehmer = new HashMap<>();
        Map<Long, java.util.Set<Integer>> unfertig = new HashMap<>();
        java.util.Set<Long> beanstandet = new java.util.HashSet<>();
        java.util.Set<Long> vorlaeufig = new java.util.HashSet<>();
        for (var e : ergebnisse.imTurnier(turnierId)) {
            long id = e.getTeilnehmer().getId();
            // Papierzettel führt (07 D1): ein beanstandetes Ergebnis zählt nicht
            var status = e.status();
            if (status == de.apollon.domain.zettel.Ergebnisstatus.BEANSTANDET) {
                beanstandet.add(id);
                continue;
            }
            if (status != de.apollon.domain.zettel.Ergebnisstatus.AMTLICH) vorlaeufig.add(id);
            jeTeilnehmer.computeIfAbsent(id, k -> new TreeMap<>()).put(e.getDistanz(), e.wert());
            // Pfeilzahl je Teilnehmer, nicht die des ersten im Turnier
            var r = vorgabe.get(id);
            // Pfeilzahl je Durchgang, z. B. DBSV FeWa (07 B5)
            if (!e.fertig(r == null ? Integer.MAX_VALUE : r.distanz(e.getDistanz()).pfeileProDistanz())) {
                unfertig.computeIfAbsent(id, k -> new java.util.HashSet<>()).add(e.getDistanz());
            }
        }
        Map<Long, Stand> out = new HashMap<>();
        Turnier erste = alle.isEmpty() ? null : alle.get(0).getTurnier().getErsteRunde();
        Map<String, Stand> ersteRunde = new HashMap<>();
        if (erste != null) staende(erste.getId()).values().forEach(s -> ersteRunde.put(person(s.teilnehmer()), s));
        for (Teilnehmer x : alle) {
            if (x.isAbmeldungEinzel()) continue;
            Stand davor = ersteRunde.get(person(x));
            out.put(x.getId(), new Stand(x, distanzen(x), jeTeilnehmer.getOrDefault(x.getId(), Map.of()),
                    unfertig.getOrDefault(x.getId(), java.util.Set.of()), beanstandet.contains(x.getId()) || (davor != null && davor.beanstandet()),
                    vorlaeufig.contains(x.getId()) || (davor != null && davor.vorlaeufig()), erste != null, davor));
        }
        return out;
    }

    /** Dieselbe Person in derselben Klasse, das gibt es je Turnier nur einmal. */
    private static String person(Teilnehmer x) {
        return x.getSchuetze().getId() + "|" + x.getKlasse().kennung();
    }

    /**
     * Pfeile je Teilnehmer und Durchgang für den Positionswechsel auf dem Monitor (07 C2).
     *
     * @param nurSummen Teilnehmer mit mindestens einem Ergebnis ohne Pfeile (Eingabe „Nur Summen“)
     */
    public record Pfeilstand(Map<Long, Map<Integer, List<String>>> pfeile, java.util.Set<Long> nurSummen) {
    }

    public Pfeilstand pfeile(long turnierId) {
        Map<Long, Map<Integer, List<String>>> pfeile = new HashMap<>();
        java.util.Set<Long> nurSummen = new java.util.HashSet<>();
        for (var e : ergebnisse.imTurnier(turnierId)) {
            long id = e.getTeilnehmer().getId();
            List<String> p = e.pfeile();
            if (p == null) nurSummen.add(id);
            else pfeile.computeIfAbsent(id, k -> new TreeMap<>()).put(e.getDistanz(), p);
        }
        return new Pfeilstand(pfeile, nurSummen);
    }

    /** Stand eines Teilnehmers nach den ersten {@code passen} Passen, gerechnet aus seinen Pfeilen (07 C2.2). */
    public static Stand nachPassen(Stand s, Map<Integer, List<String>> pfeile, int passen) {
        var r = Auflagen.rundenvorgabe(s.teilnehmer());
        Map<Integer, Ergebnis> distanzen = new TreeMap<>();
        java.util.Set<Integer> unfertig = new java.util.HashSet<>();
        Platzverlauf.nachPassen(r, pfeile, passen).forEach((d, p) -> {
            distanzen.put(d, Pfeilwertung.werte(r, d, p).ergebnis());
            if (p.size() < r.distanz(d).pfeileProDistanz()) unfertig.add(d);
        });
        return new Stand(s.teilnehmer(), s.soll(), distanzen, unfertig, s.beanstandet(), s.vorlaeufig(), s.zweite(), s.erste());
    }

    /**
     * Rangliste einer Klasse nach SpO.
     *
     * @param nurVollstaendige true für amtliche Listen: wer noch nicht alle Distanzen hat, steht ohne Platz am Ende.
     *                         false für den Monitor: Zwischenstand nach den bisher erfassten Distanzen.
     */
    public List<Rang> rangliste(Turnier t, Klasse k, Map<Long, Stand> staende, boolean nurVollstaendige) {
        Map<String, Stand> nachId = new HashMap<>();
        List<Stand> inKlasse = staende.values().stream()
                .filter(s -> s.teilnehmer().getKlasse().getId().equals(k.getId())).toList();
        // Nach einer Ergebniskorrektur gelten Stechen und Los der Klasse nicht mehr (06_Umsetzung_Review Aufgabe 4).
        // Hat das Finale schon begonnen, bleibt die Setzliste und damit auch die Entscheidung.
        // Im Finale aller Bogenklassen (DBSV) entscheiden Stechen und Los nur dort, nie über den Platz in der Klasse.
        boolean ohneEntscheidung = t.gesamtfinale() || gleichstandUeberholt(inKlasse) && !finalmatches.begonnen(k.getId());
        List<Wertungseintrag> eintraege = inKlasse.stream()
                .map(s -> {
                    nachId.put(String.valueOf(s.teilnehmer().getId()), s);
                    boolean gewertet = nurVollstaendige ? s.vollstaendig() : s.begonnen();
                    return new Wertungseintrag(String.valueOf(s.teilnehmer().getId()), gewertet ? s.summe() : null,
                            ohneEntscheidung ? 0 : s.teilnehmer().getStechen(), ohneEntscheidung ? 0 : s.teilnehmer().getLos());
                }).toList();
        return Rangliste.berechne(t.gleichstand(), eintraege).stream()
                .map(p -> new Rang(p, nachId.get(p.eintrag().id()))).toList();
    }
}
