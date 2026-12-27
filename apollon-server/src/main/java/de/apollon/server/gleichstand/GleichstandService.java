package de.apollon.server.gleichstand;

import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.mannschaft.Mixedbildung;
import de.apollon.domain.model.Geschlecht;
import de.apollon.server.ergebnis.Teamauswertung;
import de.apollon.domain.mannschaft.Vereinsmannschaften;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.wertung.Gleichstandsfall;
import de.apollon.domain.wertung.Gleichstandspruefung;
import de.apollon.domain.wertung.Platzierung;
import de.apollon.domain.wertung.Rangliste;
import de.apollon.domain.wertung.Wertungseintrag;
import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.finale.Finalmatch;
import de.apollon.server.finale.FinalmatchRepository;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.MannschaftService;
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

    private static final java.time.format.DateTimeFormatter AUSGELOST = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm");

    public record Beteiligter(long id, String name, String verein, int ringe, int zaehler1, int zaehler2, int stechen, int los,
                              int zaehler3) {
    }

    /** @param plaetze beim Stechen die Zahl der freien Finalplätze */
    public record Fall(Gleichstandsfall.Art art, boolean erledigt, int ringe, int plaetze, List<Beteiligter> beteiligte) {
    }

    /**
     * @param finalgroesse     tatsächliche Größe des Finalfelds, 0 = kein Finale (oder noch nicht entschieden)
     * @param hoechstens       Obergrenze aus Wizard 1
     * @param schuetzen        Schützen mit vollständigem Ergebnis
     * @param groesseFrage     true, wenn das Büro entscheiden muss (2 oder 3 Schützen, 04_Offene_Fragen Nr. 11)
     * @param groesseGeaendert true, wenn das Büro die Größe selbst gewählt hat
     * @param hinweis          Text, wenn ein Ergebnis nach Stechen oder Los geändert wurde, sonst null
     * @param ohneFinale       nur Mannschaft und Mixed: Text, wenn gewertete Teams nicht finalfähig sind (SpO 6.5.3.3), sonst null
     * @param gesperrt         Text, solange Stechen, Los und Finale warten müssen: Ergebnisse nicht amtlich, Liste nicht
     *                         ausgehängt oder Einspruchsfrist läuft (07 D1, 04_Offene_Fragen Nr. 39), sonst null
     */
    public record KlassenStand(int nummer, String name, int finalgroesse, int hoechstens, int schuetzen,
                               boolean groesseFrage, boolean groesseGeaendert, boolean vollstaendig, int fehlend,
                               List<Fall> faelle, List<String> auslosungen, boolean wiederholbar, boolean finaleBegonnen,
                               String hinweis, Wettbewerb wettbewerb, String ohneFinale,
                               String gesperrt) {
        public boolean offen() {
            return !vollstaendig || gesperrt != null || groesseFrage || faelle.stream().anyMatch(f -> !f.erledigt());
        }
    }

    /**
     * @param mixedMoeglich true, wenn Mixed-Teams gebildet werden können (Finale und Mannschaften im Freien)
     * @param mixedGebildet Zahl der gebildeten Mixed-Teams
     */
    public record Uebersicht(boolean finale, boolean vereinsmannschaften, String zaehler1, String zaehler2,
                             List<KlassenStand> klassen, int vereinsmannschaftenGebildet, boolean mixedMoeglich,
                             int mixedGebildet, String zaehler3, List<Integer> finalgroessen,
                             int aushangfrist, int aushangfristRegelwerk) {
    }

    private final TurnierRepository turniere;
    private final Auswertung auswertung;
    private final AuslosungRepository auslosungen;
    private final FinalmatchRepository finalmatches;
    private final MannschaftRepository mannschaften;
    private final Teamauswertung teams;
    private final SecureRandom zufall = new SecureRandom();
    private final AenderungService protokoll;
    private final de.apollon.server.ergebnis.Freigabe freigabe;

    /**
     * Führt eine Entscheidung aus und protokolliert jede Änderung an Teilnehmern und Mannschaften (Stechen, Los,
     * Mannschaften). Nach dem Aushang braucht das Ändern einer schon getroffenen Entscheidung eine Begründung (07 A2).
     */
    private <T> T mitProtokoll(long turnierId, java.util.function.Supplier<T> aktion) {
        AenderungService.Bild vorher = protokoll.bild(turnierId);
        T ergebnis = aktion.get();
        mannschaften.flush();
        protokoll.vergleiche(turnier(turnierId), vorher);
        return ergebnis;
    }

    public GleichstandService(TurnierRepository turniere, Auswertung auswertung, AuslosungRepository auslosungen,
                              FinalmatchRepository finalmatches, MannschaftRepository mannschaften, Teamauswertung teams,
                              AenderungService protokoll, de.apollon.server.ergebnis.Freigabe freigabe) {
        this.freigabe = freigabe;
        this.protokoll = protokoll;
        this.teams = teams;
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
        var lage = freigabe.lage(t);
        List<KlassenStand> klassen = new ArrayList<>(finalklassen(t).stream().map(k -> stand(t, k, staende, lage)).toList());
        if (t.gesamtfinale() && !t.getKlassen().isEmpty()) klassen.add(gesamtStand(t, staende, lage));
        teams.wettkaempfe(t, staende).forEach(w -> klassen.add(teamStand(t, w, lage)));
        int gebildet = (int) mannschaften.alleImTurnier(turnierId).stream().filter(Mannschaft::isAutomatisch).count();
        return new Uebersicht(t.isFinale(), t.isVereinsmannschaften(), t.gleichstand().bezeichnung(1),
                t.gleichstand().bezeichnung(2), klassen, gebildet, Teamauswertung.aktiv(t),
                mannschaften.mixedImTurnier(turnierId).size(), t.gleichstand().bezeichnung(3), t.finalgroessen(),
                (int) t.aushangfrist().toMinutes(), (int) t.regeln().aushangfrist().toMinutes());
    }

    /**
     * „Wie lange muss die amtliche Liste aushängen, bevor es mit Stechen und Finale weitergeht?“ (04_Offene_Fragen
     * Nr. 39). null = Vorgabe des Regelwerks.
     */
    public Uebersicht aushangfrist(long turnierId, Integer minuten) {
        if (minuten != null && (minuten < 0 || minuten > 24 * 60)) {
            throw new IllegalArgumentException("Bitte eine Frist zwischen 0 und 1440 Minuten angeben.");
        }
        Turnier t = turnier(turnierId);
        t.setAushangfrist(minuten);
        return uebersicht(turnierId);
    }

    /**
     * "Wer kommt weiter?" SpO 6.4.3.1.1 und 6.5.3.1.1: Das Stechen entscheidet nur über das Weiterkommen.
     * Es müssen genau so viele weiterkommen, wie Finalplätze frei sind.
     */
    public Uebersicht stechen(long turnierId, int klasseNummer, List<Long> weiter) {
        return mitProtokoll(turnierId, () -> stechenEinzel(turnierId, klasseNummer, weiter));
    }

    private Uebersicht stechenEinzel(long turnierId, int klasseNummer, List<Long> weiter) {
        Turnier t = turnier(turnierId);
        Klasse k = t.klasse(klasseNummer);
        pruefeFinaleNichtBegonnen(k);
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        ueberholteZuruecksetzen(k, staende);
        Fall fall = frei(stand(t, k, staende)).faelle().stream().filter(f -> f.art() == Gleichstandsfall.Art.STECHEN).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("In " + k.getName() + " ist kein Stechen nötig."));
        Set<Long> beteiligt = fall.beteiligte().stream().map(Beteiligter::id).collect(Collectors.toSet());
        Set<Long> gewaehlt = new HashSet<>(weiter == null ? List.of() : weiter);
        if (!beteiligt.containsAll(gewaehlt)) {
            throw new IllegalArgumentException("Bitte nur Schützen auswählen, die am Stechen beteiligt sind.");
        }
        if (gewaehlt.size() != fall.plaetze()) {
            throw new IllegalArgumentException("Bitte genau " + fall.plaetze()
                    + " Schützen auswählen, die weiterkommen. So viele Plätze sind frei.");
        }
        Map<String, Integer> werte = Gleichstandspruefung.stechenWerte(
                beteiligt.stream().map(String::valueOf).toList(),
                gewaehlt.stream().map(String::valueOf).collect(Collectors.toSet()));
        staende.values().stream()
                .filter(s -> s.teilnehmer().getKlasse().getId().equals(k.getId()))
                .forEach(s -> {
                    Teilnehmer x = s.teilnehmer();
                    x.setStechen(werte.getOrDefault(String.valueOf(x.getId()), 0));
                    if (x.getStechen() > 0) x.gleichstandBezugSetzen(s.summe());
                });
        setzungVerworfen(k);
        return uebersicht(turnierId);
    }

    /**
     * K.O.-Runde (DFBV 7.2, 07 Aufgabe B3): "In welcher Reihenfolge sind sie eingelaufen?" Die Liste nennt alle
     * Beteiligten eines Falls, der Beste zuerst. Das Ergebnis zählt wie ein Stechen nach allen Zählern.
     */
    public Uebersicht koRunde(long turnierId, int klasseNummer, List<Long> reihenfolge) {
        return mitProtokoll(turnierId, () -> koRundeEinzel(turnierId, klasseNummer, reihenfolge));
    }

    private Uebersicht koRundeEinzel(long turnierId, int klasseNummer, List<Long> reihenfolge) {
        Turnier t = turnier(turnierId);
        Klasse k = t.klasse(klasseNummer);
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        ueberholteZuruecksetzen(k, staende);
        List<Long> liste = reihenfolge == null ? List.of() : reihenfolge;
        Fall fall = frei(stand(t, k, staende)).faelle().stream().filter(f -> f.art() == Gleichstandsfall.Art.KO_RUNDE)
                .filter(f -> f.beteiligte().stream().map(Beteiligter::id).collect(Collectors.toSet()).equals(new HashSet<>(liste)))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Bitte alle Schützen dieser K.O.-Runde in ihrer Reihenfolge angeben."));
        if (liste.size() != fall.beteiligte().size()) {
            throw new IllegalArgumentException("Bitte jeden Schützen genau einmal nennen.");
        }
        Map<String, Integer> werte = Gleichstandspruefung.reihenfolgeZuWerten(liste.stream().map(String::valueOf).toList());
        liste.forEach(id -> {
            Auswertung.Stand s = staende.get(id);
            s.teilnehmer().setStechen(werte.get(String.valueOf(id)));
            s.teilnehmer().gleichstandBezugSetzen(s.summe());
        });
        return uebersicht(turnierId);
    }

    /**
     * "Mit wie vielen Schützen wird das Finale geschossen?" Das Büro ändert den Vorschlag nach Teilnehmerzahl
     * (04_Offene_Fragen Nr. 11 und 12). 0 = kein Finale, null = zurück zum Vorschlag.
     */
    public Uebersicht finalgroesse(long turnierId, int klasseNummer, Integer groesse) {
        Turnier t = turnier(turnierId);
        Klasse k = t.klasse(klasseNummer);
        if (k.getFinalEinzel() <= 0) throw new IllegalArgumentException("In " + k.getName() + " ist kein Finale vorgesehen.");
        pruefeFinaleNichtBegonnen(k);
        protokoll.protokolliere(t, Aenderungsart.FINALGROESSE, k.getId(), k.getName(), null, "Finalgröße",
                finalgroesseText(k.getFinalFestgelegt()), finalgroesseText(groesse));
        k.setFinalFestgelegt(groesse);
        setzungVerworfen(k);
        return uebersicht(turnierId);
    }

    /**
     * Lost völlig gleiche Schützen per Zufall aus (nur für die Setzliste des Finales).
     *
     * @param wiederholen einmal erlaubt, solange das Finale nicht begonnen hat
     */
    public Uebersicht losen(long turnierId, int klasseNummer, boolean wiederholen) {
        return mitProtokoll(turnierId, () -> losenEinzel(turnierId, klasseNummer, wiederholen));
    }

    /** null = Vorschlag nach Teilnehmerzahl, dann gibt es noch keinen festgelegten Wert. */
    private static String finalgroesseText(Integer groesse) {
        if (groesse == null) return null;
        return groesse == 0 ? "kein Finale" : groesse + " Schützen";
    }

    private Uebersicht losenEinzel(long turnierId, int klasseNummer, boolean wiederholen) {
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
        ueberholteZuruecksetzen(k, staende);
        KlassenStand stand = frei(stand(t, k, staende));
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
        werte.forEach((id, w) -> {
            nachId.get(Long.valueOf(id)).setLos(w);
            nachId.get(Long.valueOf(id)).gleichstandBezugSetzen(staende.get(Long.valueOf(id)).summe());
        });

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
     * Je Gruppe von Klassen aus W1 (14 M11, 04 Nr. 76), 3 Schützen je Mannschaft. Vorher automatisch gebildete werden ersetzt.
     */
    public Uebersicht vereinsmannschaftenBilden(long turnierId) {
        return mitProtokoll(turnierId, () -> vereinsmannschaftenBildenOhneProtokoll(turnierId));
    }

    private Uebersicht vereinsmannschaftenBildenOhneProtokoll(long turnierId) {
        Turnier t = turnier(turnierId);
        if (!t.isVereinsmannschaften()) {
            throw new IllegalArgumentException("Vereinsmannschaften wurden beim Anlegen des Turniers nicht gewählt.");
        }
        mannschaften.alleImTurnier(turnierId).stream().filter(Mannschaft::isAutomatisch).forEach(mannschaften::delete);
        mannschaften.flush();
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        var gruppen = t.mannschaftsgruppen();
        for (Klasse ziel : t.getKlassen()) {
            List<Auswertung.Stand> kandidaten = staende.values().stream()
                    .filter(s -> s.vollstaendig() && ziel.kennung().equals(gruppen.get(s.teilnehmer().getKlasse().kennung()))
                            && !s.teilnehmer().isAbmeldungMannschaft())
                    .toList();
            Map<String, Auswertung.Stand> nachId = kandidaten.stream()
                    .collect(Collectors.toMap(s -> String.valueOf(s.teilnehmer().getId()), s -> s));
            List<Vereinsmannschaften.Vorschlag> vorschlaege = Vereinsmannschaften.bilde(kandidaten.stream()
                            .map(s -> new Vereinsmannschaften.Kandidat(String.valueOf(s.teilnehmer().getId()),
                                    vereinId(s.teilnehmer()),
                                    s.teilnehmer().vereinsname(), s.summe())).toList(),
                    3, t.gleichstand());
            for (Vereinsmannschaften.Vorschlag v : vorschlaege) {
                List<Teilnehmer> mitglieder = v.mitglieder().stream().map(id -> nachId.get(id).teilnehmer()).toList();
                Teilnehmer erster = mitglieder.get(0);
                mannschaften.save(Mannschaft.vereinsmannschaft(t, ziel, v.name() + " (" + ziel.getName() + ")", erster.verein(), mitglieder));
            }
        }
        return uebersicht(turnierId);
    }

    /**
     * Wurde ein Ergebnis nach Stechen oder Los geändert, gilt die Entscheidung nicht mehr (06_Umsetzung_Review
     * Aufgabe 4). Beim Lesen werden die Werte als 0 behandelt, siehe {@link Auswertung#gleichstandUeberholt}.
     * Hier, vor einer neuen Entscheidung, werden sie für die ganze Klasse gelöscht. Nach Beginn des Finales nicht.
     */
    public void ueberholteZuruecksetzen(long turnierId, int klasseNummer) {
        ueberholteZuruecksetzen(turnier(turnierId).klasse(klasseNummer), auswertung.staende(turnierId));
    }

    private void ueberholteZuruecksetzen(Klasse k, Map<Long, Auswertung.Stand> staende) {
        if (finalmatches.begonnen(k.getId())) return;
        List<Auswertung.Stand> inKlasse = staende.values().stream()
                .filter(s -> s.teilnehmer().getKlasse().getId().equals(k.getId())).toList();
        if (!Auswertung.gleichstandUeberholt(inKlasse)) return;
        inKlasse.forEach(s -> {
            s.teilnehmer().setStechen(0);
            s.teilnehmer().setLos(0);
            s.teilnehmer().gleichstandBezugSetzen(null);
        });
        setzungVerworfen(k);
    }

    /** Stechen, Los und Finale warten, bis die Ergebnisse amtlich sind und die Einspruchsfrist abgelaufen ist (07 D1). */
    private static KlassenStand frei(KlassenStand s) {
        if (s.gesperrt() != null) throw new IllegalArgumentException(s.gesperrt());
        return s;
    }

    private KlassenStand stand(Turnier t, Klasse k, Map<Long, Auswertung.Stand> staende) {
        return stand(t, k, staende, freigabe.lage(t));
    }

    private KlassenStand stand(Turnier t, Klasse k, Map<Long, Auswertung.Stand> staende,
                               de.apollon.server.ergebnis.Freigabe.Lage lage) {
        // Wer einen beanstandeten Zettel hat, nimmt an Stechen und Finale nicht teil (07 D1)
        List<Auswertung.Stand> inKlasse = staende.values().stream()
                .filter(s -> s.teilnehmer().getKlasse().getId().equals(k.getId()) && !s.beanstandet()).toList();
        int fehlend = (int) inKlasse.stream().filter(s -> !s.vollstaendig()).count();
        boolean vollstaendig = !inKlasse.isEmpty() && fehlend == 0;
        boolean begonnenVorher = finalmatches.begonnen(k.getId());
        boolean ueberholt = Auswertung.gleichstandUeberholt(inKlasse);
        // Überholte Entscheidungen zählen nicht mehr, solange das Finale nicht begonnen hat
        boolean ohneEntscheidung = ueberholt && !begonnenVorher;
        String hinweis = !ueberholt ? null : begonnenVorher
                ? "Ein Ergebnis wurde nach Stechen oder Los geändert. Das Finale hat schon begonnen, die Setzliste bleibt. Bitte prüfen."
                : "Ein Ergebnis wurde nach Stechen oder Los geändert. Bitte neu klären.";
        List<Fall> faelle = new ArrayList<>();
        Integer effektiv = vollstaendig
                ? Finaltabelle.effektiv(k.getFinalEinzel(), k.getFinalFestgelegt(), inKlasse.size(), t.finalgroessen())
                : Integer.valueOf(Finaltabelle.vorschlag(k.getFinalEinzel(), inKlasse.size(), t.finalgroessen()));
        int groesse = effektiv == null ? 0 : effektiv;
        if (vollstaendig && groesse > 0) {
            Map<String, Auswertung.Stand> nachId = inKlasse.stream()
                    .collect(Collectors.toMap(s -> String.valueOf(s.teilnehmer().getId()), s -> s));
            List<Wertungseintrag> eintraege = inKlasse.stream().map(s -> new Wertungseintrag(String.valueOf(s.teilnehmer().getId()),
                    s.summe(), ohneEntscheidung ? 0 : s.teilnehmer().getStechen(), ohneEntscheidung ? 0 : s.teilnehmer().getLos())).toList();
            Gleichstandspruefung.stechen(eintraege, groesse).forEach(f -> faelle.add(fall(f, nachId, ohneEntscheidung)));
            // Los nur, wenn es um die Setzliste des Finales geht: mindestens einer der Gleichen liegt im Finalfeld
            Map<String, Integer> plaetze = Rangliste.berechne(t.gleichstand(), eintraege).stream()
                    .filter(p -> p.platz() != null)
                    .collect(Collectors.toMap(p -> p.eintrag().id(), Platzierung::platz));
            Gleichstandspruefung.los(eintraege, t.gleichstand()).stream()
                    .filter(f -> f.beteiligte().stream().anyMatch(e -> plaetze.get(e.id()) <= groesse))
                    .forEach(f -> faelle.add(fall(f, nachId, ohneEntscheidung)));
        }
        if (vollstaendig && t.gleichstand().sonderverfahren() == Gleichstandsregel.Sonderverfahren.KO_RUNDE) {
            Map<String, Auswertung.Stand> nachId = inKlasse.stream()
                    .collect(Collectors.toMap(s -> String.valueOf(s.teilnehmer().getId()), s -> s));
            List<Wertungseintrag> eintraege = inKlasse.stream().map(s -> new Wertungseintrag(String.valueOf(s.teilnehmer().getId()),
                    s.summe(), ohneEntscheidung ? 0 : s.teilnehmer().getStechen(), 0)).toList();
            Gleichstandspruefung.koRunde(eintraege, t.gleichstand(), KO_RUNDE_BIS_PLATZ)
                    .forEach(f -> faelle.add(fall(f, nachId, ohneEntscheidung)));
        }
        boolean koRunde = t.gleichstand().sonderverfahren() == Gleichstandsregel.Sonderverfahren.KO_RUNDE;
        String gesperrt = vollstaendig && (groesse > 0 || koRunde)
                ? lage.sperre(inKlasse.stream().map(Auswertung.Stand::teilnehmer).toList()) : null;
        List<Auslosung> bisher = auslosungen.findByKlasseIdOrderByAusgelostAm(k.getId());
        boolean begonnen = begonnenVorher;
        List<String> protokoll = bisher.stream().map(a -> a.getAusgelostAm().format(AUSGELOST)
                + (a.isWiederholung() ? " (wiederholt): " : ": ") + a.getErgebnis()).toList();
        return new KlassenStand(k.getNummer(), k.getName(), groesse, k.getFinalEinzel(), inKlasse.size(),
                vollstaendig && effektiv == null, k.getFinalFestgelegt() != null, vollstaendig, fehlend, faelle, protokoll,
                !bisher.isEmpty() && bisher.stream().noneMatch(Auslosung::isWiederholung) && !begonnen && !ohneEntscheidung,
                begonnen, hinweis, Wettbewerb.EINZEL, null, gesperrt);
    }

    private static Fall fall(Gleichstandsfall f, Map<String, Auswertung.Stand> nachId, boolean ohneEntscheidung) {
        List<Beteiligter> b = f.beteiligte().stream().map(e -> {
            Teilnehmer x = nachId.get(e.id()).teilnehmer();
            var s = nachId.get(e.id()).summe();
            return new Beteiligter(x.getId(), x.anzeigename(), x.vereinsname(), s.ringe(), s.zaehler1(),
                    s.zaehler2(), ohneEntscheidung ? 0 : x.getStechen(), ohneEntscheidung ? 0 : x.getLos(), s.zaehler3());
        }).toList();
        return new Fall(f.art(), f.erledigt(), b.get(0).ringe(), f.plaetze(), b);
    }

    // ---------- Mannschaft und Mixed (06_Umsetzung_Review Aufgabe 7) ----------

    /** "Wer kommt weiter?" für Mannschaft oder Mixed. Bei EINZEL wie {@link #stechen(long, int, List)}. */
    public Uebersicht stechen(long turnierId, int klasseNummer, List<Long> weiter, Wettbewerb w) {
        if (w == null || w == Wettbewerb.EINZEL) return stechen(turnierId, klasseNummer, weiter);
        return mitProtokoll(turnierId, () -> stechenTeam(turnierId, klasseNummer, weiter, w));
    }

    private Uebersicht stechenTeam(long turnierId, int klasseNummer, List<Long> weiter, Wettbewerb w) {
        Turnier t = turnier(turnierId);
        Teamauswertung.Wettkampf wk = wettkampf(t, t.klasse(klasseNummer), w);
        pruefeFinaleNichtBegonnen(wk);
        ueberholteZuruecksetzen(wk);
        Fall fall = frei(teamStand(t, wk)).faelle().stream().filter(f -> f.art() == Gleichstandsfall.Art.STECHEN).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("In " + wk.name() + " ist kein Stechen nötig."));
        Set<Long> beteiligt = fall.beteiligte().stream().map(Beteiligter::id).collect(Collectors.toSet());
        Set<Long> gewaehlt = new HashSet<>(weiter == null ? List.of() : weiter);
        if (!beteiligt.containsAll(gewaehlt)) {
            throw new IllegalArgumentException("Bitte nur Mannschaften auswählen, die am Stechen beteiligt sind.");
        }
        if (gewaehlt.size() != fall.plaetze()) {
            throw new IllegalArgumentException("Bitte genau " + fall.plaetze()
                    + " Mannschaften auswählen, die weiterkommen. So viele Plätze sind frei.");
        }
        Map<String, Integer> werte = Gleichstandspruefung.stechenWerte(
                beteiligt.stream().map(String::valueOf).toList(),
                gewaehlt.stream().map(String::valueOf).collect(Collectors.toSet()));
        for (Teamauswertung.Team x : wk.teams()) {
            x.mannschaft().setStechen(werte.getOrDefault(x.id(), 0));
            if (x.mannschaft().getStechen() > 0) x.mannschaft().gleichstandBezugSetzen(x.summe());
        }
        setzungVerworfen(wk.klasse(), w);
        return uebersicht(turnierId);
    }

    /** Auslosung für Mannschaft oder Mixed. Bei EINZEL wie {@link #losen(long, int, boolean)}. */
    public Uebersicht losen(long turnierId, int klasseNummer, boolean wiederholen, Wettbewerb w) {
        if (w == null || w == Wettbewerb.EINZEL) return losen(turnierId, klasseNummer, wiederholen);
        return mitProtokoll(turnierId, () -> losenTeam(turnierId, klasseNummer, wiederholen, w));
    }

    private Uebersicht losenTeam(long turnierId, int klasseNummer, boolean wiederholen, Wettbewerb w) {
        Turnier t = turnier(turnierId);
        Teamauswertung.Wettkampf wk = wettkampf(t, t.klasse(klasseNummer), w);
        pruefeFinaleNichtBegonnen(wk);
        List<Auslosung> bisher = auslosungen.findByKlasseIdAndWettbewerbOrderByAusgelostAm(wk.klasse().getId(), w);
        if (wiederholen) {
            if (bisher.isEmpty()) throw new IllegalArgumentException("Es wurde noch nicht gelost.");
            if (bisher.stream().anyMatch(Auslosung::isWiederholung)) {
                throw new IllegalArgumentException("Die Auslosung wurde schon einmal wiederholt.");
            }
        }
        ueberholteZuruecksetzen(wk);
        List<Fall> losfaelle = frei(teamStand(t, wk)).faelle().stream().filter(f -> f.art() == Gleichstandsfall.Art.LOS)
                .filter(f -> wiederholen || !f.erledigt()).toList();
        if (losfaelle.isEmpty()) throw new IllegalArgumentException("In " + wk.name() + " muss nicht gelost werden.");
        Map<Long, Teamauswertung.Team> nachId = wk.teams().stream()
                .collect(Collectors.toMap(x -> x.mannschaft().getId(), x -> x));
        List<Gleichstandsfall> offene = new ArrayList<>();
        for (Fall f : losfaelle) {
            f.beteiligte().forEach(b -> nachId.get(b.id()).mannschaft().setLos(0));
            offene.add(new Gleichstandsfall(Gleichstandsfall.Art.LOS, f.beteiligte().stream()
                    .map(b -> Wertungseintrag.von(String.valueOf(b.id()), null)).toList(), false));
        }
        Map<String, Integer> werte = Gleichstandspruefung.lose(offene, zufall);
        werte.forEach((id, wert) -> {
            Teamauswertung.Team x = nachId.get(Long.valueOf(id));
            x.mannschaft().setLos(wert);
            x.mannschaft().gleichstandBezugSetzen(x.summe());
        });
        String text = losfaelle.stream().map(f -> f.beteiligte().stream()
                        .sorted(Comparator.comparingInt((Beteiligter b) -> -werte.get(String.valueOf(b.id()))))
                        .map(Beteiligter::name).collect(Collectors.joining(" vor ")))
                .collect(Collectors.joining(". "));
        auslosungen.save(new Auslosung(t, wk.klasse(), w, text, wiederholen));
        setzungVerworfen(wk.klasse(), w);
        return uebersicht(turnierId);
    }

    /**
     * "Mixed-Teams bilden": je Verein, Bogenart und Altersklasse die beste Frau und der beste Mann der Qualifikation
     * ({@link Mixedbildung}). Ersetzt die bisher automatisch gebildeten Teams, solange kein Mixed-Finale begonnen hat. Von
     * Hand gebildete bleiben, ihre Schützen kommen in kein weiteres Team (07 H1).
     */
    public Uebersicht mixedBilden(long turnierId) {
        return mitProtokoll(turnierId, () -> mixedBildenOhneProtokoll(turnierId));
    }

    private Uebersicht mixedBildenOhneProtokoll(long turnierId) {
        Turnier t = turnier(turnierId);
        if (!Teamauswertung.aktiv(t)) {
            throw new IllegalArgumentException("Mixed-Finale gibt es hier nicht. Es braucht Finale und Mannschaften, beim DSB nur im Freien.");
        }
        List<Mannschaft> bisher = mannschaften.mixedImTurnier(turnierId);
        if (bisher.stream().anyMatch(m -> finalmatches.begonnen(m.getKlasse().getId(), Wettbewerb.MIXED))) {
            throw new IllegalArgumentException("Ein Mixed-Finale hat schon begonnen. Die Teams bleiben.");
        }
        for (Klasse k : t.getKlassen()) {
            List<Finalmatch> alt = finalmatches.derKlasse(k.getId(), Wettbewerb.MIXED);
            if (!alt.isEmpty()) finalmatches.deleteAll(alt);
        }
        finalmatches.flush();
        mannschaften.deleteAll(bisher.stream().filter(Mannschaft::isAutomatisch).toList());
        mannschaften.flush();
        List<Mannschaft> vonHand = bisher.stream().filter(m -> !m.isAutomatisch()).toList();
        Set<Long> vergeben = vonHand.stream().flatMap(m -> m.getMitglieder().stream()).map(Teilnehmer::getId).collect(Collectors.toSet());
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        for (Klasse maenner : t.getKlassen()) {
            if (maenner.getGeschlecht() != Geschlecht.MAENNLICH) continue;
            Klasse frauen = t.getKlassen().stream().filter(k -> k.gleicheGruppe(maenner) && k.getGeschlecht() == Geschlecht.WEIBLICH)
                    .findFirst().orElse(null);
            if (frauen == null) continue;
            List<Auswertung.Stand> kandidaten = staende.values().stream()
                    .filter(s -> s.teilnehmer().getKlasse() == maenner || s.teilnehmer().getKlasse() == frauen)
                    .filter(s -> !s.teilnehmer().isAbmeldungMannschaft()).toList();
            if (kandidaten.stream().anyMatch(s -> !s.vollstaendig())) {
                throw new IllegalArgumentException("In " + maenner.getName() + " oder " + frauen.getName()
                        + " fehlen noch Ergebnisse. Mixed-Teams werden aus der fertigen Qualifikation gebildet.");
            }
            Map<String, Teilnehmer> nachId = kandidaten.stream()
                    .collect(Collectors.toMap(s -> String.valueOf(s.teilnehmer().getId()), Auswertung.Stand::teilnehmer));
            Set<String> namen = vonHand.stream().filter(m -> m.getKlasse() == maenner).map(Mannschaft::getName).collect(Collectors.toSet());
            List<Mixedbildung.Paar> paare = Mixedbildung.bilde(kandidaten.stream()
                    .filter(s -> !vergeben.contains(s.teilnehmer().getId()))
                    .map(s -> new Mixedbildung.Kandidat(String.valueOf(s.teilnehmer().getId()), vereinId(s.teilnehmer()),
                            s.teilnehmer().vereinsname(), s.teilnehmer().getKlasse() == frauen, s.summe()))
                    .toList(), t.gleichstand());
            for (Mixedbildung.Paar p : paare) {
                Teilnehmer frau = nachId.get(p.frau());
                Teilnehmer mann = nachId.get(p.mann());
                mannschaften.save(Mannschaft.mixed(t, maenner, MannschaftService.mixedName(p.verein(), maenner, namen),
                        mann.verein(), true, List.of(frau, mann)));
            }
        }
        return uebersicht(turnierId);
    }

    /** Schlüssel für Vereinsmannschaften und Mixed-Teams (06_Umsetzung_Review Aufgabe 12), null ohne Verein. */
    private static String vereinId(Teilnehmer x) {
        var v = x.verein();
        return v == null || v.getId() == null ? null : String.valueOf(v.getId());
    }

    private Teamauswertung.Wettkampf wettkampf(Turnier t, Klasse k, Wettbewerb w) {
        return teams.wettkampf(t, k, w, auswertung.staende(t.getId()))
                .orElseThrow(() -> new IllegalArgumentException("In " + k.getName() + " gibt es kein "
                        + w.bezeichnung() + "-Finale."));
    }

    private void pruefeFinaleNichtBegonnen(Teamauswertung.Wettkampf wk) {
        if (finalmatches.begonnen(wk.klasse().getId(), wk.wettbewerb())) {
            throw new IllegalArgumentException("Das Finale von " + wk.name() + " hat schon begonnen. Die Setzliste steht fest.");
        }
    }

    /** Wie {@link #ueberholteZuruecksetzen(Klasse, Map)} für die Teams eines Wettbewerbs. */
    private void ueberholteZuruecksetzen(Teamauswertung.Wettkampf wk) {
        if (finalmatches.begonnen(wk.klasse().getId(), wk.wettbewerb()) || !Teamauswertung.ueberholt(wk)) return;
        wk.teams().forEach(x -> {
            x.mannschaft().setStechen(0);
            x.mannschaft().setLos(0);
            x.mannschaft().gleichstandBezugSetzen(null);
        });
        setzungVerworfen(wk.klasse(), wk.wettbewerb());
    }

    /** Für Wizard 7: vor dem Erstellen überholte Entscheidungen eines Team-Wettbewerbs löschen. */
    public void ueberholteZuruecksetzen(long turnierId, int klasseNummer, Wettbewerb w) {
        if (w == null || w == Wettbewerb.EINZEL) {
            ueberholteZuruecksetzen(turnierId, klasseNummer);
            return;
        }
        // Das Finale aller Bogenklassen kennt kein Stechen und kein Los
        if (w == Wettbewerb.GESAMT) return;
        Turnier t = turnier(turnierId);
        teams.wettkampf(t, t.klasse(klasseNummer), w, auswertung.staende(turnierId)).ifPresent(this::ueberholteZuruecksetzen);
    }

    /**
     * Finale über alle Bogenklassen (DBSV WKO 7.5). Setzliste nach Bogenfaktor, Gleichstände regelt die Reihenfolge
     * in {@link de.apollon.server.ergebnis.Gesamtfinale}, deshalb gibt es hier keine Fälle.
     */
    private KlassenStand gesamtStand(Turnier t, Map<Long, Auswertung.Stand> staende,
                                     de.apollon.server.ergebnis.Freigabe.Lage lage) {
        Klasse anker = de.apollon.server.ergebnis.Gesamtfinale.anker(t);
        var g = de.apollon.server.ergebnis.Gesamtfinale.stand(t, staende);
        boolean vollstaendig = !g.startberechtigt().isEmpty() && g.fehlend() == 0;
        return new KlassenStand(anker.getNummer(), "Finale aller Bogenklassen", vollstaendig ? g.groesse() : 0,
                de.apollon.domain.regelwerk.dbsv.DbsvFinale.GROESSE, g.startberechtigt().size(), false, false, vollstaendig,
                g.fehlend(), List.of(), List.of(), false, finalmatches.begonnen(anker.getId(), Wettbewerb.GESAMT), null,
                Wettbewerb.GESAMT, null,
                vollstaendig ? lage.sperre(g.startberechtigt().stream().map(Auswertung.Stand::teilnehmer).toList()) : null);
    }

    /** Wie {@link #stand} für Mannschaft und Mixed. Größe nach Zahl der gewerteten Teams ({@link Teamauswertung#groesse}). */
    private KlassenStand teamStand(Turnier t, Teamauswertung.Wettkampf wk) {
        return teamStand(t, wk, freigabe.lage(t));
    }

    private KlassenStand teamStand(Turnier t, Teamauswertung.Wettkampf wk, de.apollon.server.ergebnis.Freigabe.Lage lage) {
        Klasse k = wk.klasse();
        Wettbewerb w = wk.wettbewerb();
        boolean begonnen = finalmatches.begonnen(k.getId(), w);
        boolean ueberholt = Teamauswertung.ueberholt(wk);
        boolean ohneEntscheidung = ueberholt && !begonnen;
        String hinweis = !ueberholt ? null : begonnen
                ? "Ein Ergebnis wurde nach Stechen oder Los geändert. Das Finale hat schon begonnen, die Setzliste bleibt. Bitte prüfen."
                : "Ein Ergebnis wurde nach Stechen oder Los geändert. Bitte neu klären.";
        int gewertet = wk.finalfaehig().size();
        int groesse = wk.vollstaendig() ? Teamauswertung.groesse(t, w, gewertet) : 0;
        int ohneFinale = wk.nichtFinalfaehig();
        String ohneFinaleText = null;
        if (ohneFinale > 0) {
            // World Archery im Feld und 3D: je ein Schütze jeder Bogenart
            boolean jeBogen = w == Wettbewerb.MANNSCHAFT && !t.regeln().pruefeMannschaft(t.runde(), List.of()).isEmpty();
            String fehlt = jeBogen ? " nicht je einen gewerteten Schützen jeder Bogenart"
                    : " keine " + t.regeln().teamgroesse(t.runde(), w) + " gewerteten Schützen";
            ohneFinaleText = ohneFinale == 1
                    ? "1 " + (w == Wettbewerb.MIXED ? "Team hat" : "Mannschaft hat") + fehlt + " und nimmt nicht am Finale teil."
                    : ohneFinale + " " + (w == Wettbewerb.MIXED ? "Teams haben" : "Mannschaften haben") + fehlt + " und nehmen nicht am Finale teil.";
        }
        List<Fall> faelle = new ArrayList<>();
        if (groesse > 0) {
            Map<String, Teamauswertung.Team> nachId = wk.finalfaehig().stream()
                    .collect(Collectors.toMap(Teamauswertung.Team::id, x -> x));
            List<Wertungseintrag> eintraege = Teamauswertung.eintraege(wk, ohneEntscheidung);
            Gleichstandspruefung.stechen(eintraege, groesse).forEach(f -> faelle.add(teamFall(f, nachId, ohneEntscheidung)));
            Map<String, Integer> plaetze = Rangliste.berechne(t.gleichstand(), eintraege).stream()
                    .filter(p -> p.platz() != null)
                    .collect(Collectors.toMap(p -> p.eintrag().id(), Platzierung::platz));
            Gleichstandspruefung.los(eintraege, t.gleichstand()).stream()
                    .filter(f -> f.beteiligte().stream().anyMatch(e -> plaetze.get(e.id()) <= groesse))
                    .forEach(f -> faelle.add(teamFall(f, nachId, ohneEntscheidung)));
        }
        List<Auslosung> bisher = auslosungen.findByKlasseIdAndWettbewerbOrderByAusgelostAm(k.getId(), w);
        List<String> protokoll = bisher.stream().map(a -> a.getAusgelostAm().format(AUSGELOST)
                + (a.isWiederholung() ? " (wiederholt): " : ": ") + a.getErgebnis()).toList();
        return new KlassenStand(k.getNummer(), wk.name(), groesse, Teamauswertung.hoechstens(t, w), gewertet, false, false,
                wk.vollstaendig(), wk.fehlend(), faelle, protokoll,
                !bisher.isEmpty() && bisher.stream().noneMatch(Auslosung::isWiederholung) && !begonnen && !ohneEntscheidung,
                begonnen, hinweis, w, ohneFinaleText, groesse > 0
                        ? lage.sperre(wk.teams().stream().flatMap(x -> x.mannschaft().getMitglieder().stream()).toList()) : null);
    }

    private static Fall teamFall(Gleichstandsfall f, Map<String, Teamauswertung.Team> nachId, boolean ohneEntscheidung) {
        List<Beteiligter> b = f.beteiligte().stream().map(e -> {
            Teamauswertung.Team x = nachId.get(e.id());
            Mannschaft m = x.mannschaft();
            return new Beteiligter(m.getId(), m.getName(), m.vereinsname(),
                    x.summe().ringe(), x.summe().zaehler1(), x.summe().zaehler2(),
                    ohneEntscheidung ? 0 : m.getStechen(), ohneEntscheidung ? 0 : m.getLos(), x.summe().zaehler3());
        }).toList();
        return new Fall(f.art(), f.erledigt(), b.get(0).ringe(), f.plaetze(), b);
    }

    private void setzungVerworfen(Klasse k, Wettbewerb w) {
        List<Finalmatch> m = finalmatches.derKlasse(k.getId(), w);
        if (!m.isEmpty()) finalmatches.deleteAll(m);
    }

    /** Annahme (07 B3): Die K.O.-Runde des DFBV entscheidet nur um die Medaillenplätze. */
    static final int KO_RUNDE_BIS_PLATZ = 3;

    /** Klassen, die W6 zeigt: mit Finale, und bei einer K.O.-Runde (DFBV) alle. */
    private List<Klasse> finalklassen(Turnier t) {
        if (t.gleichstand().sonderverfahren() == Gleichstandsregel.Sonderverfahren.KO_RUNDE) return t.getKlassen();
        if (!t.isFinale() || !t.runde().finaleMoeglich()) return List.of();
        // DBSV Parcours: kein Finale je Klasse, sondern eines über alle Bogenklassen (gesamtStand)
        if (t.gesamtfinale()) return List.of();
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
