package de.apollon.server.planung;

import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.planung.Einheiten;
import de.apollon.domain.planung.Auflagenschema;
import de.apollon.domain.planung.Scheibenbelegung;
import de.apollon.domain.planung.Scheibenplan;
import de.apollon.domain.planung.Startplatz;
import de.apollon.domain.planung.Wettkampfvorgabe;
import de.apollon.domain.regelwerk.Pflock;
import de.apollon.server.teilnehmer.Auflagen;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.TreeMap;

/** Wizard 3 "Scheibenplan". */
@Service
@Transactional
public class ScheibenplanService {

    /** NUR_NEUE: Nachmeldungen auf freie Plätze, die bestehende Einteilung bleibt. */
    /** ERSTE_RUNDE bildet die Gruppen der zweiten Runde nach dem Ergebnis der ersten (Handbuch Kapitel 20, 14 M20). */
    public enum Verteilung { AUSLOSEN, MELDEREIHENFOLGE, NUR_NEUE, ERSTE_RUNDE }

    /** @param mannschaft nur im reinen Mannschaftsturnier (07 H2), sonst null */
    public record Platz(char position, long teilnehmerId, String name, String verein, String klasse, String auflage,
                        Pflock pflock, String mannschaft) {
    }

    /** Klasse, für die das Regelwerk keinen Pflock nennt (04 Nr. 68). @param pflock vom Büro gewählt oder null */
    public record KlassePflock(int nummer, String klasse, Pflock pflock) {
    }

    /**
     * Eine Auflage auf der Scheibe (07 K2, K3): für eine Hälfte ({@code LINKS}, {@code RECHTS}) oder die ganze Scheibe
     * ({@code haelfte} null). {@code anzahl} ist die Zahl der aufgezogenen Auflagen, bei 40ern eine je Schütze.
     */
    public record Bild(String haelfte, String auflage, String kurz, String platzbedarf, List<Character> positionen,
                       int anzahl) {
    }

    /** Eine aufgezogene Auflage im Schema, Kreise in cm auf der Scheibe 130 × 130 ({@code Auflagenschema}). */
    public record Figur(String auflage, String kurz, String haelfte, String buchstaben, List<Auflagenschema.Kreis> kreise) {
        public static Figur aus(Auflagenschema.Figur f) {
            return new Figur(f.auflage().bezeichnung(), f.auflage().kurz(), f.haelfte() == null ? null : f.haelfte().name(),
                    f.buchstaben(), f.kreise());
        }
    }

    /** @param hinweis z. B. „Die rechte Hälfte ist frei.“, kein Fehler */
    public record Scheibe(int nummer, String auflage, Integer entfernung, List<Platz> plaetze, List<Bild> bilder,
                          List<Figur> figuren, String hinweis) {
    }

    /** @param auflagen wie viele Auflagen aufgezogen werden, bei 60ern eine je Hälfte, bei 122 cm eine je Scheibe */
    public record Material(String auflage, int schuetzen, int scheiben, int auflagen) {
    }

    /**
     * @param startzeit  Beginn der Startgruppe oder null, W3 kann ihn ändern (07 C1)
     * @param sortierung Warnung, wenn die Entfernungen nicht zur Schießleitung hin sortiert liegen (09 K6), sonst null.
     *                   W3 bietet dann „Scheibenplan neu sortieren“ an.
     */
    public record DurchgangPlan(int nummer, List<Scheibe> scheiben, List<Platz> ohnePlatz, List<Material> material,
                                List<String> warnungen, java.time.LocalDateTime startzeit, String sortierung) {
    }

    /** @param schiessleitung LINKS, RECHTS oder null, wenn nicht sortiert wird (09 K6) */
    public record Plan(Turniertyp typ, String scheibenwort, int proScheibeVorschlag, int maxProScheibe, int maxScheiben,
                       List<DurchgangPlan> durchgaenge, String entfernungEinheit, String schiessleitung,
                       List<KlassePflock> pflockOffen, List<Pflock> pflockWahl, boolean zweiteRunde) {
    }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final de.apollon.server.protokoll.AenderungService protokoll;
    private final de.apollon.server.teilnehmer.MannschaftRepository mannschaften;
    private final de.apollon.server.ergebnis.Auswertung auswertung;

    public ScheibenplanService(TurnierRepository turniere, TeilnehmerRepository teilnehmer,
                               de.apollon.server.protokoll.AenderungService protokoll,
                               de.apollon.server.teilnehmer.MannschaftRepository mannschaften,
                               de.apollon.server.ergebnis.Auswertung auswertung) {
        this.auswertung = auswertung;
        this.mannschaften = mannschaften;
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.protokoll = protokoll;
    }

    @Transactional(readOnly = true)
    public Plan plan(long turnierId) {
        Turnier t = turnier(turnierId);
        List<Teilnehmer> alle = aktive(turnierId);
        Map<Long, de.apollon.server.teilnehmer.Mannschaft> teams = teams(t);
        List<DurchgangPlan> dps = new ArrayList<>();
        for (int d = 1; d <= t.getDurchgaenge(); d++) {
            int dg = d;
            List<Teilnehmer> imDurchgang = alle.stream().filter(x -> x.getDurchgang() == dg).toList();
            Map<Integer, List<Teilnehmer>> jeScheibe = new TreeMap<>();
            List<Platz> ohne = new ArrayList<>();
            for (Teilnehmer x : imDurchgang) {
                if (x.getScheibe() == null) ohne.add(platz(x, ' ', teams));
                else jeScheibe.computeIfAbsent(x.getScheibe(), k -> new ArrayList<>()).add(x);
            }
            List<Scheibe> scheiben = new ArrayList<>();
            Map<String, int[]> material = new java.util.TreeMap<>();
            Map<String, java.util.Set<Integer>> scheibenJeAuflage = new java.util.HashMap<>();
            List<String> warnungen = new ArrayList<>();
            for (var e : jeScheibe.entrySet()) {
                List<Teilnehmer> belegt = e.getValue().stream().sorted(Comparator.comparing(Teilnehmer::getPosition)).toList();
                Optional<Wettkampfvorgabe> v = Auflagen.vorgabe(belegt.get(0));
                List<Scheibenbelegung.Belegt> b = belegung(belegt);
                Scheibenbelegung.pruefe(e.getKey(), b, t.runde().einheit().kurz()).ifPresent(warnungen::add);
                List<Scheibenbelegung.Auflagenbild> bilder = Scheibenbelegung.bilder(b);
                String auflagen = belegt.stream().map(Auflagen::kurz).filter(java.util.Objects::nonNull).distinct()
                        .collect(java.util.stream.Collectors.joining(" und "));
                scheiben.add(new Scheibe(e.getKey(), auflagen.isEmpty() ? null : auflagen,
                        v.map(Wettkampfvorgabe::entfernungMeter).orElse(null),
                        belegt.stream().map(x -> platz(x, x.getPosition(), teams)).toList(),
                        bilder.stream().map(ScheibenplanService::bild).toList(),
                        Auflagenschema.figuren(bilder).stream().map(Figur::aus).toList(), freieHaelfte(bilder)));
                for (Teilnehmer x : belegt) {
                    Auflagen.vorgabe(x).ifPresent(w -> {
                        material.computeIfAbsent(w.auflage().bezeichnung(), k -> new int[2])[0]++;
                        scheibenJeAuflage.computeIfAbsent(w.auflage().bezeichnung(), k -> new java.util.HashSet<>()).add(e.getKey());
                    });
                }
                for (var bild : bilder) material.computeIfAbsent(bild.auflage().bezeichnung(), k -> new int[2])[1] += bild.anzahl();
            }
            int gebraucht = hoechsteScheibe(imDurchgang);
            if (gebraucht > t.runde().maxScheiben()) {
                warnungen.add("Es werden mehr als " + t.runde().maxScheiben() + " " + wort(t) + "n gebraucht. "
                        + ratBeiZuVielen(t, alle, d));
            } else if (t.getScheiben() != null && gebraucht > t.getScheiben()) {
                // 11 L1 Punkt 7: schon warnen, wenn mehr gebraucht werden als in Station 1 angegeben
                warnungen.add("Gebraucht werden " + gebraucht + " " + t.scheibenwort()
                        + ", es stehen aber nur " + t.getScheiben() + " zur Verfügung (Station 1). " + ratBeiZuVielen(t, alle, d));
            }
            if (t.isNurMannschaften()) mannschaftsWarnungen(t, imDurchgang, teams, warnungen);
            dps.add(new DurchgangPlan(d, scheiben, ohne,
                    material.entrySet().stream().map(e -> new Material(e.getKey(), e.getValue()[0],
                            scheibenJeAuflage.get(e.getKey()).size(), e.getValue()[1])).toList(),
                    warnungen, startzeit(t, d), t.schiessleitung().pruefe(entfernungenVon(scheiben), t.runde().einheit().kurz())
                            .orElse(null)));
        }
        int max = t.runde().gruppeMax();
        return new Plan(t.getTyp(), wort(t), Math.min(4, max), max, t.runde().maxScheiben(), dps, t.runde().einheit().kurz(),
                t.schiessleitung().sortiert() ? t.schiessleitung().name() : null,
                t.getKlassen().stream().filter(Klasse::pflockWaehlbar).filter(k -> alle.stream().anyMatch(x -> x.getKlasse() == k))
                        .map(k -> new KlassePflock(k.getNummer(), k.getName(), k.getPflockFestgelegt())).toList(),
                t.regeln().pflockWahl(t.runde()), t.getErsteRunde() != null);
    }

    private static int hoechsteScheibe(List<Teilnehmer> imDurchgang) {
        return imDurchgang.stream().map(Teilnehmer::getScheibe).filter(java.util.Objects::nonNull).mapToInt(Integer::intValue).max().orElse(0);
    }

    /**
     * Was hilft, wenn eine Startgruppe zu voll ist (14 M22 Fund P2): Haben andere Startgruppen noch Scheiben frei, dorthin
     * umsetzen. Erst wenn alle voll sind, hilft eine weitere. Wer noch keinen Platz hat, zählt mit vier je Scheibe.
     */
    private static String ratBeiZuVielen(Turnier t, List<Teilnehmer> alle, int startgruppe) {
        int grenze = t.getScheiben() == null ? t.runde().maxScheiben() : Math.min(t.getScheiben(), t.runde().maxScheiben());
        int jeScheibe = Math.min(4, t.runde().gruppeMax());
        List<Integer> frei = new ArrayList<>();
        for (int d = 1; d <= t.getDurchgaenge(); d++) {
            int dg = d;
            List<Teilnehmer> dort = alle.stream().filter(x -> x.getDurchgang() == dg).toList();
            int ohne = (int) dort.stream().filter(x -> x.getScheibe() == null).count();
            if (d != startgruppe && hoechsteScheibe(dort) + (ohne + jeScheibe - 1) / jeScheibe < grenze) frei.add(d);
        }
        if (frei.isEmpty()) return "Eine weitere Startgruppe wäre sinnvoll.";
        String gruppen = frei.stream().map(n -> n + ".").collect(java.util.stream.Collectors.joining(", "));
        int komma = gruppen.lastIndexOf(", ");
        if (komma > 0) gruppen = gruppen.substring(0, komma) + " und " + gruppen.substring(komma + 2);
        return "In der " + gruppen + " Startgruppe ist noch Platz. Bitte Schützen in Station 2 oder ganze Klassen in Station 1 dorthin umsetzen.";
    }

    /** „Von welchem Pflock schießt diese Klasse?“ null = keiner. Gilt für die nächste Einteilung (04 Nr. 68). */
    public Plan pflock(long turnierId, int klasseNummer, Pflock pflock) {
        Klasse k = turnier(turnierId).getKlassen().stream().filter(x -> x.getNummer() == klasseNummer).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Diese Klasse gibt es im Turnier nicht."));
        if (!k.pflockWaehlbar()) throw new IllegalArgumentException("Den Pflock dieser Klasse legt die Sportordnung fest.");
        k.setPflockFestgelegt(pflock);
        turniere.flush();
        return plan(turnierId);
    }

    private static Map<Integer, Integer> entfernungenVon(List<Scheibe> scheiben) {
        Map<Integer, Integer> out = new TreeMap<>();
        for (Scheibe s : scheiben) if (s.entfernung() != null) out.put(s.nummer(), s.entfernung());
        return out;
    }

    /**
     * „Scheibenplan neu sortieren“ (09 K6 Punkt 3): Die Scheiben der Startgruppe bekommen neue Nummern, damit die
     * Entfernungen wieder zur Schießleitung hin sortiert liegen. Wer zusammen auf einer Scheibe schießt, bleibt
     * zusammen. Jeder geänderte Startplatz wird protokolliert (A2).
     */
    public Plan sortieren(long turnierId, int startgruppe) {
        Turnier t = turnier(turnierId);
        if (!t.schiessleitung().sortiert()) {
            throw new IllegalArgumentException("Für dieses Turnier ist nicht eingestellt, wo die Schießleitung steht.");
        }
        if (startgruppe < 1 || startgruppe > t.getDurchgaenge()) {
            throw new IllegalArgumentException("Diese Startgruppe gibt es nicht.");
        }
        var vorher = protokoll.bild(turnierId);
        Map<Integer, Integer> entfernungen = entfernungen(turnierId).getOrDefault(startgruppe, Map.of());
        Map<Integer, Integer> neu = t.schiessleitung().neueNummern(entfernungen);
        for (Teilnehmer x : aktive(turnierId)) {
            if (x.getDurchgang() != startgruppe || x.startplatz() == null) continue;
            Integer nr = neu.get(x.getScheibe());
            if (nr != null) x.setStartplatz(new Startplatz(nr, x.getPosition()));
        }
        startnummernVergeben(turnierId);
        protokoll.vergleiche(t, vorher);
        return plan(turnierId);
    }

    /**
     * Auflagen je Startgruppe und Scheibe als Werte des Fachkerns, für den Auflagenplan (07 K3). Leer bei Feld und 3D.
     */
    @Transactional(readOnly = true)
    public List<de.apollon.domain.planung.Auflagenplan.Startgruppe> belegung(long turnierId) {
        Turnier t = turnier(turnierId);
        List<Teilnehmer> alle = aktive(turnierId).stream().filter(x -> x.startplatz() != null).toList();
        List<de.apollon.domain.planung.Auflagenplan.Startgruppe> out = new ArrayList<>();
        for (int d = 1; d <= t.getDurchgaenge(); d++) {
            int dg = d;
            Map<Integer, List<Teilnehmer>> jeScheibe = new TreeMap<>();
            alle.stream().filter(x -> x.getDurchgang() == dg)
                    .forEach(x -> jeScheibe.computeIfAbsent(x.getScheibe(), k -> new ArrayList<>()).add(x));
            List<de.apollon.domain.planung.Auflagenplan.Scheibe> scheiben = new ArrayList<>();
            jeScheibe.forEach((nr, belegt) -> scheiben.add(new de.apollon.domain.planung.Auflagenplan.Scheibe(nr,
                    Scheibenbelegung.bilder(belegung(belegt)))));
            out.add(new de.apollon.domain.planung.Auflagenplan.Startgruppe(d, scheiben));
        }
        return out;
    }

    /** Entfernung einer belegten Scheibe, null bei Feld und 3D oder wenn sie leer ist. */
    @Transactional(readOnly = true)
    public Map<Integer, Map<Integer, Integer>> entfernungen(long turnierId) {
        Map<Integer, Map<Integer, Integer>> out = new TreeMap<>();
        for (Teilnehmer x : aktive(turnierId)) {
            if (x.startplatz() == null) continue;
            Auflagen.vorgabe(x).ifPresent(v -> out.computeIfAbsent(x.getDurchgang(), k -> new TreeMap<>())
                    .putIfAbsent(x.getScheibe(), v.entfernungMeter()));
        }
        return out;
    }

    /**
     * Verteilt die Schützen neu. Vorhandene Startplätze des Durchgangs werden überschrieben.
     *
     * @param durchgang null = alle Durchgänge
     */
    public Plan erstellen(long turnierId, Integer durchgang, int proScheibe, Verteilung verteilung, Long zufallsSamen) {
        var vorher = protokoll.bild(turnierId);
        Plan p = erstellenOhneProtokoll(turnierId, durchgang, proScheibe, verteilung, zufallsSamen);
        protokoll.vergleiche(turnier(turnierId), vorher);
        return p;
    }

    private Plan erstellenOhneProtokoll(long turnierId, Integer durchgang, int proScheibe, Verteilung verteilung, Long zufallsSamen) {
        Turnier t = turnier(turnierId);
        if (proScheibe < 1 || proScheibe > t.runde().gruppeMax()) {
            throw new IllegalArgumentException("Je " + wort(t) + " sind 1 bis " + t.runde().gruppeMax()
                    + " Schützen möglich.");
        }
        Random zufall = zufallsSamen == null ? new Random() : new Random(zufallsSamen);
        List<Teilnehmer> alle = aktive(turnierId);
        Map<Long, de.apollon.server.teilnehmer.Mannschaft> teams = teams(t);
        for (int d = 1; d <= t.getDurchgaenge(); d++) {
            if (durchgang != null && durchgang != d) continue;
            int dg = d;
            // nach Klassenreihenfolge, damit gleiche Einheiten zusammen liegen und die Liste lesbar bleibt
            // im reinen Mannschaftsturnier je Klasse Mannschaft für Mannschaft (07 H2)
            List<Teilnehmer> imDurchgang = alle.stream().filter(x -> x.getDurchgang() == dg)
                    .sorted(Comparator.comparingInt((Teilnehmer x) -> (teams.containsKey(x.getId())
                                    ? teams.get(x.getId()).getKlasse() : x.getKlasse()).getNummer())
                            .thenComparing(x -> teams.containsKey(x.getId()) ? teams.get(x.getId()).getId() : Long.MAX_VALUE)
                            .thenComparing(Teilnehmer::getId))
                    .toList();
            if (verteilung == Verteilung.NUR_NEUE) {
                List<Scheibenplan.Belegung> vorhanden = imDurchgang.stream().filter(x -> x.startplatz() != null)
                        .map(x -> new Scheibenplan.Belegung(x.startplatz(), Auflagen.einheit(x), belag(x), schluessel(x, teams))).toList();
                List<Teilnehmer> neue = imDurchgang.stream().filter(x -> x.startplatz() == null).toList();
                Map<String, Startplatz> plaetze = Scheibenplan.ergaenze(neue.stream().map(x -> new Scheibenplan.Schuetze(
                        String.valueOf(x.getId()), x.vereinsname(), Auflagen.einheit(x), belag(x), schluessel(x, teams))).toList(), vorhanden, proScheibe);
                neue.forEach(x -> x.setStartplatz(plaetze.get(String.valueOf(x.getId()))));
                continue;
            }
            if (verteilung == Verteilung.ERSTE_RUNDE) {
                if (t.getErsteRunde() == null) throw new IllegalArgumentException("Dieses Turnier ist keine zweite Runde.");
                var staende = auswertung.staende(turnierId);
                Map<String, Startplatz> neu = de.apollon.domain.planung.Umgruppierung.nachErgebnis(imDurchgang.stream().map(x -> {
                    var erste = staende.get(x.getId()).erste();
                    return new de.apollon.domain.planung.Umgruppierung.Eintrag(String.valueOf(x.getId()), Auflagen.einheit(x), x.getKlasse().getName(),
                            erste == null ? null : erste.summe());
                }).toList(), proScheibe, 1);
                imDurchgang.forEach(x -> x.setStartplatz(neu.get(String.valueOf(x.getId()))));
                continue;
            }
            List<Scheibenplan.Schuetze> liste = imDurchgang.stream().map(x -> new Scheibenplan.Schuetze(
                    String.valueOf(x.getId()), x.vereinsname(), Auflagen.einheit(x), belag(x), schluessel(x, teams))).toList();
            Scheibenplan.Plan p = Scheibenplan.erstelle(liste, proScheibe, 1,
                    verteilung == Verteilung.MELDEREIHENFOLGE ? Scheibenplan.Verteilung.MELDEREIHENFOLGE
                            : Scheibenplan.Verteilung.AUSLOSEN_VEREINE_TRENNEN, zufall, t.schiessleitung());
            for (Teilnehmer x : imDurchgang) x.setStartplatz(p.plaetze().get(String.valueOf(x.getId())));
        }
        startnummernVergeben(turnierId);
        return plan(turnierId);
    }

    /** Setzt einen Schützen von Hand. Ist der Platz belegt, wird getauscht. Ohne Scheibe wird der Platz frei. */
    public Plan setzen(long turnierId, long teilnehmerId, Integer scheibe, Character position) {
        var vorher = protokoll.bild(turnierId);
        Plan p = setzenOhneProtokoll(turnierId, teilnehmerId, scheibe, position);
        protokoll.vergleiche(turnier(turnierId), vorher);
        return p;
    }

    private Plan setzenOhneProtokoll(long turnierId, long teilnehmerId, Integer scheibe, Character position) {
        Turnier t = turnier(turnierId);
        Teilnehmer x = teilnehmer.findByIdAndTurnierId(teilnehmerId, turnierId)
                .orElseThrow(() -> new IllegalArgumentException("Diesen Teilnehmer gibt es nicht."));
        if (scheibe == null) {
            x.startplatzLoeschen();
            return plan(turnierId);
        }
        if (scheibe < 1) throw new IllegalArgumentException(wort(t) + "nnummern beginnen bei 1.");
        char pos = position == null ? freiePosition(t, x.getDurchgang(), scheibe) : Character.toUpperCase(position);
        Einheiten.pruefePosition(t.runde().gruppeMax(), pos);
        Startplatz ziel = new Startplatz(scheibe, pos);
        Startplatz alt = x.startplatz();
        Optional<Teilnehmer> getauscht = aktive(turnierId).stream()
                .filter(o -> !o.getId().equals(x.getId()) && o.getDurchgang() == x.getDurchgang() && ziel.equals(o.startplatz()))
                .findFirst();
        pruefeUmsetzen(t, x, ziel, getauscht.orElse(null), alt);
        getauscht.ifPresent(o -> {
            if (alt == null) o.startplatzLoeschen();
            else o.setStartplatz(alt);
        });
        x.setStartplatz(ziel);
        startnummernVergeben(turnierId);
        return plan(turnierId);
    }

    /**
     * Prüft vor dem Umsetzen die Zielscheibe und bei einem Tausch auch die alte Scheibe mit
     * {@link Scheibenbelegung#pruefe} (07 K2). Wer eine ungültige Scheibe verlässt, ohne zu tauschen, wird nicht
     * aufgehalten, so lässt sich ein alter Plan reparieren.
     */
    private void pruefeUmsetzen(Turnier t, Teilnehmer x, Startplatz ziel, Teilnehmer getauscht, Startplatz alt) {
        List<Teilnehmer> imDurchgang = aktive(t.getId()).stream()
                .filter(o -> o.getDurchgang() == x.getDurchgang() && o.startplatz() != null).toList();
        java.util.Set<Integer> betroffen = new java.util.TreeSet<>();
        betroffen.add(ziel.scheibe());
        if (getauscht != null && alt != null) betroffen.add(alt.scheibe());
        for (int nr : betroffen) {
            List<Scheibenbelegung.Belegt> nachher = new ArrayList<>();
            for (Teilnehmer o : imDurchgang) {
                if (o == x || o == getauscht) continue;
                if (o.getScheibe() == nr) nachher.add(new Scheibenbelegung.Belegt(o.getPosition(), belag(o)));
            }
            if (ziel.scheibe() == nr) nachher.add(new Scheibenbelegung.Belegt(ziel.position(), belag(x)));
            if (getauscht != null && alt != null && alt.scheibe() == nr) {
                nachher.add(new Scheibenbelegung.Belegt(alt.position(), belag(getauscht)));
            }
            Optional<String> fehler = Scheibenbelegung.pruefe(nr, nachher, t.runde().einheit().kurz());
            if (fehler.isPresent()) throw new IllegalArgumentException(fehler.get());
        }
    }

    private static List<Scheibenbelegung.Belegt> belegung(List<Teilnehmer> belegt) {
        return belegt.stream().map(x -> new Scheibenbelegung.Belegt(x.getPosition(), belag(x))).toList();
    }

    /** Entfernung und Auflage, null bei Feld und 3D. */
    private static Scheibenbelegung.Belag belag(Teilnehmer x) {
        return Auflagen.vorgabe(x).map(Scheibenbelegung.Belag::aus).orElse(null);
    }

    private static Bild bild(Scheibenbelegung.Auflagenbild b) {
        return new Bild(b.haelfte() == null ? null : b.haelfte().name(), b.auflage().bezeichnung(), b.auflage().kurz(),
                b.platzbedarf().name(), b.positionen(), b.anzahl());
    }

    /** Hinweis, wenn eine Hälfte leer bleibt (09 K1 Punkt 3). Bei einer Auflage für alle gibt es keine Hälften. */
    private static String freieHaelfte(List<Scheibenbelegung.Auflagenbild> bilder) {
        if (bilder.isEmpty() || bilder.get(0).haelfte() == null) return null;
        boolean links = bilder.stream().anyMatch(b -> b.haelfte() == Scheibenbelegung.Haelfte.LINKS);
        boolean rechts = bilder.stream().anyMatch(b -> b.haelfte() == Scheibenbelegung.Haelfte.RECHTS);
        if (!links) return "Die linke Hälfte ist frei.";
        if (!rechts) return "Die rechte Hälfte ist frei.";
        return null;
    }

    /** Startnummern laufen über alle Durchgänge in der Reihenfolge der Startplätze. */
    private void startnummernVergeben(long turnierId) {
        List<Teilnehmer> mitPlatz = aktive(turnierId).stream().filter(x -> x.startplatz() != null)
                .sorted(Comparator.comparingInt(Teilnehmer::getDurchgang).thenComparing(Teilnehmer::getScheibe)
                        .thenComparing(Teilnehmer::getPosition))
                .toList();
        if (turnier(turnierId).getErsteRunde() != null) {
            // In der zweiten Runde behält jeder seine Startnummer, nur neue bekommen eine dazu (14 M20)
            int hoechste = mitPlatz.stream().filter(x -> x.getStartnummer() != null).mapToInt(Teilnehmer::getStartnummer).max().orElse(0);
            for (Teilnehmer x : mitPlatz) if (x.getStartnummer() == null) x.setStartnummer(++hoechste);
            return;
        }
        int n = 1;
        for (Teilnehmer x : mitPlatz) x.setStartnummer(n++);
    }

    private char freiePosition(Turnier t, int durchgang, int scheibe) {
        List<Character> belegt = aktive(t.getId()).stream()
                .filter(o -> o.getDurchgang() == durchgang && Integer.valueOf(scheibe).equals(o.getScheibe()))
                .map(Teilnehmer::getPosition).toList();
        for (int i = 0; i < t.runde().gruppeMax(); i++) {
            if (!belegt.contains(Einheiten.position(i))) return Einheiten.position(i);
        }
        throw new IllegalArgumentException(wort(t) + " " + scheibe + " ist voll.");
    }

    private List<Teilnehmer> aktive(long turnierId) {
        return teilnehmer.alleImTurnier(turnierId).stream().filter(x -> !x.isAbmeldungEinzel()).toList();
    }

    private static String einheit(Turnier t, Klasse k) {
        return t.regeln().einheit(t.runde(), k.kennung(), t.isMeisterschaft(), null);
    }

    private static Optional<Wettkampfvorgabe> vorgabe(Turnier t, Klasse k) {
        return t.regeln().vorgabe(t.runde(), k.kennung(), t.isMeisterschaft());
    }

    /** Feld und 3D schießen in Gruppen statt auf Scheiben. */
    public static String wort(Turnier t) {
        return t.runde().parcours() ? "Gruppe" : "Scheibe";
    }

    /** Mannschaft je Teilnehmer, nur im reinen Mannschaftsturnier (07 H2), sonst leer. */
    private Map<Long, de.apollon.server.teilnehmer.Mannschaft> teams(Turnier t) {
        Map<Long, de.apollon.server.teilnehmer.Mannschaft> out = new java.util.HashMap<>();
        if (t.isNurMannschaften()) {
            mannschaften.alleImTurnier(t.getId()).stream().filter(m -> !m.isAutomatisch())
                    .forEach(m -> m.getMitglieder().forEach(x -> out.put(x.getId(), m)));
        }
        return out;
    }

    private static String schluessel(Teilnehmer x, Map<Long, de.apollon.server.teilnehmer.Mannschaft> teams) {
        return teams.containsKey(x.getId()) ? String.valueOf(teams.get(x.getId()).getId()) : null;
    }

    /** Wer ohne Mannschaft schießt oder nicht mit seiner Mannschaft auf einer Scheibe steht. Nur Hinweise. */
    private static void mannschaftsWarnungen(Turnier t, List<Teilnehmer> imDurchgang,
                                             Map<Long, de.apollon.server.teilnehmer.Mannschaft> teams, List<String> warnungen) {
        List<String> ohne = imDurchgang.stream().filter(x -> !teams.containsKey(x.getId())).map(Teilnehmer::anzeigename).toList();
        if (!ohne.isEmpty()) warnungen.add("Ohne Mannschaft und damit ohne Wertung: " + String.join(", ", ohne) + ".");
        Map<de.apollon.server.teilnehmer.Mannschaft, java.util.Set<Integer>> scheiben = new java.util.LinkedHashMap<>();
        imDurchgang.stream().filter(x -> x.getScheibe() != null && teams.containsKey(x.getId()))
                .forEach(x -> scheiben.computeIfAbsent(teams.get(x.getId()), k -> new java.util.TreeSet<>()).add(x.getScheibe()));
        scheiben.forEach((m, s) -> {
            if (s.size() > 1) warnungen.add("Die Mannschaft " + m.getName() + " schießt auf mehreren " + wort(t) + "n: "
                    + s.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(", ")) + ".");
        });
    }

    private static Platz platz(Teilnehmer x, char position, Map<Long, de.apollon.server.teilnehmer.Mannschaft> teams) {
        return new Platz(position, x.getId(), x.anzeigename(), x.vereinsname(), x.getKlasse().getName(), Auflagen.kurz(x),
                x.getKlasse().pflock(), teams.containsKey(x.getId()) ? teams.get(x.getId()).getName() : null);
    }

    private static java.time.LocalDateTime startzeit(Turnier t, int startgruppe) {
        return t.getDurchgangsplan().stream().filter(x -> x.getNummer() == startgruppe).findFirst()
                .map(de.apollon.server.turnier.Durchgang::getStartzeit).orElse(null);
    }

    /** „Wann geht es los?“ Tag und Uhrzeit einer Startgruppe ändern (07 C1). Uhrzeit null = noch offen. */
    public Plan startzeit(long turnierId, int startgruppe, java.time.LocalDate datum, java.time.LocalTime uhrzeit) {
        turnier(turnierId).startzeitSetzen(startgruppe, datum, uhrzeit);
        turniere.flush();
        return plan(turnierId);
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
