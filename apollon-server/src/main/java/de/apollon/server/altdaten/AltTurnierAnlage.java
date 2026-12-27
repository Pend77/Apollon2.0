package de.apollon.server.altdaten;

import de.apollon.domain.altdaten.Altklasse;
import de.apollon.domain.altdaten.Altturnier;
import de.apollon.domain.altdaten.Altturnier.Starter;
import de.apollon.domain.altdaten.Altturnier.Startgruppe;
import de.apollon.domain.altdaten.Altturnier.Team;
import de.apollon.domain.meldung.Weitermeldung;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.planung.Startplatz;
import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.server.abschluss.ErgebnisService;
import de.apollon.server.ergebnis.Ergebnis;
import de.apollon.server.ergebnis.ErgebnisRepository;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.stamm.Schuetze;
import de.apollon.server.stamm.Verein;
import de.apollon.server.teilnehmer.Auflagen;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Legt ein altes Turnier an und schließt es ab (14 M15). Läuft in der Transaktion von {@link AltImportService}. */
@Component
class AltTurnierAnlage {

    private static final String VON = "Altes Apollon";

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final ErgebnisRepository ergebnisse;
    private final MannschaftRepository mannschaften;
    private final AenderungService protokoll;
    private final ErgebnisService abschluss;

    AltTurnierAnlage(TurnierRepository turniere, TeilnehmerRepository teilnehmer, ErgebnisRepository ergebnisse,
                     MannschaftRepository mannschaften, AenderungService protokoll, ErgebnisService abschluss) {
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.ergebnisse = ergebnisse;
        this.mannschaften = mannschaften;
        this.protokoll = protokoll;
        this.abschluss = abschluss;
    }

    /** @param schuetze Schütze im Stamm zu einem alten Starter */
    long anlegen(Altturnier alt, AltImportService.TurnierAngabe a, Map<Starter, Schuetze> schuetze) {
        if (a.name() == null || a.name().isBlank()) throw new IllegalArgumentException("Wie heißt das alte Turnier?");
        if (a.datum() == null) throw new IllegalArgumentException("An welchem Tag begann das alte Turnier?");
        // Eine Startgruppe vor dem ersten Turniertag gibt es nicht
        LocalDate beginn = alt.startgruppen().stream().map(Startgruppe::datum).filter(Objects::nonNull)
                .min(Comparator.naturalOrder()).filter(d -> d.isBefore(a.datum())).orElse(a.datum());
        Turnier t = new Turnier(a.name().trim(), alt.typ(), beginn);
        t.setOrt(leer(a.ort()));
        t.setVeranstalter(leer(a.veranstalter()));
        boolean mitTeams = !alt.teams().isEmpty();
        t.setOptionen(a.ebene() != null, false, false, mitTeams);
        t.setEbene(a.ebene());
        t.setAblauf(alt.startgruppen().size(), alt.distanzen(),
                alt.startgruppen().stream().map(g -> new Turnier.Termin(g.datum(), g.uhrzeit())).toList());
        boolean nurDreier = alt.teams().stream().filter(x -> x.klasse().art() != Altklasse.Art.MIXED).allMatch(x -> x.mitglieder().size() == 3);
        t.setMannschaftsbildung(mitTeams ? nurDreier ? "SPO" : "APOLLON" : null, false);
        klassen(alt, t);
        t.setWizardSchritt(8);
        turniere.save(t);

        Map<Starter, Teilnehmer> neu = new HashMap<>();
        List<Ergebnis> werte = new ArrayList<>();
        for (Starter s : alt.starter()) {
            Klasse k = t.klasse(s.klasse().kennung()).orElseThrow();
            Teilnehmer x = new Teilnehmer(t, schuetze.get(s), k, s.gruppe());
            x.setStartplatz(new Startplatz(s.scheibe(), s.position()));
            x.setVorleistung(s.vorleistung());
            if (s.verzicht()) x.setWeitermeldung(Weitermeldung.Wunsch.NEIN);
            // Ohne Ergebnis nicht angetreten. Sonst bliebe das Turnier für immer ein Zwischenstand
            if (!s.angetreten()) x.setAbmeldung(true, false);
            teilnehmer.save(x);
            neu.put(s, x);
            int soll = Math.min(Auflagen.rundenvorgabe(x).distanzen(), alt.distanzen());
            for (int d = 1; d <= s.ergebnisse().size(); d++) {
                var wert = s.ergebnisse().get(d - 1);
                if (d > soll && wert.ringe() == 0) continue;
                Ergebnis e = Ergebnis.ausZettel(x, d, wert, VON);
                e.zettelSetzen(wert, VON);
                e.unterschriften(true, true);
                werte.add(e);
            }
        }
        ergebnisse.saveAll(werte);
        for (Team x : alt.teams()) mannschaften.save(mannschaft(t, x, neu));
        // Das Protokoll fragt die Datenbank, ob es schon Ergebnisse gibt
        ergebnisse.flush();
        protokoll.protokolliereOhnePruefung(t, Aenderungsart.TURNIER, t.getId(), "Turnier", "Herkunft", null,
                "aus dem alten Apollon übernommen", null);
        abschluss.abschliessen(t.getId(), true);
        return t.getId();
    }

    private static void klassen(Altturnier alt, Turnier t) {
        Map<Klassenkennung, Set<Integer>> gruppen = new java.util.LinkedHashMap<>();
        alt.starter().stream().sorted(Comparator.comparingInt(Starter::klassennummer))
                .forEach(s -> gruppen.computeIfAbsent(s.klasse().kennung(), k -> new HashSet<>()).add(s.gruppe()));
        for (Team x : alt.teams()) gruppen.computeIfAbsent(teamklasse(x), k -> new HashSet<>());
        gruppen.forEach((k, g) -> t.klasseHinzufuegen(t.regeln().klasse(t.runde(), k), 0,
                g.size() == 1 ? g.iterator().next() : null));
    }

    /** Mixed-Teams gehören in Apollon Neu zur Klasse der Männer. */
    static Klassenkennung teamklasse(Team x) {
        Klassenkennung k = x.klasse().kennung();
        return k.geschlecht() == Geschlecht.GEMISCHT ? new Klassenkennung(k.bogenklasse(), k.altersgruppe(), Geschlecht.MAENNLICH) : k;
    }

    private static Mannschaft mannschaft(Turnier t, Team x, Map<Starter, Teilnehmer> neu) {
        List<Teilnehmer> mitglieder = x.mitglieder().stream().map(neu::get).toList();
        Set<Verein> vereine = mitglieder.stream().map(Teilnehmer::verein).collect(Collectors.toSet());
        Verein v = vereine.size() == 1 ? vereine.iterator().next() : null;
        Klasse k = t.klasse(teamklasse(x)).orElseThrow();
        return x.klasse().art() == Altklasse.Art.MIXED ? Mannschaft.mixed(t, k, x.name(), v, false, mitglieder)
                : new Mannschaft(t, k, x.name(), v, false, mitglieder);
    }

    private static String leer(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
