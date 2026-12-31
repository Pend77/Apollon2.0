package de.apollon.server.teilnehmer;

import de.apollon.domain.regelwerk.Eroeffnungsvorschlag;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Wildcard;
import de.apollon.server.finale.FinalmatchRepository;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Klasseneröffnung nach Meldeschluss (07 Aufgabe B5, DBSV WKO 1.11.2). Die Fachregel steht im Regelwerk
 * ({@code Regelwerksdefinition.klasseneroeffnung}). Hier werden die Meldungen gezählt, Vorschläge gezeigt und nach
 * Bestätigung durch das Büro die Schützen umgesetzt.
 */
@Service
public class KlasseneroeffnungService {

    /** Ein Vorschlag für W3. zusammenlegen = das Büro kann ihn mit einem Klick übernehmen. */
    public record Vorschlag(int klasseNummer, String klasse, int meldungen, int mindestens,
                            Eroeffnungsvorschlag.Art art, Integer zielNummer, String ziel, boolean wildcard,
                            boolean zusammenlegen, String text, List<WildcardBewerber> wildcards) {
    }

    /** Wer eine Wildcard bekommen darf (WKO 1.11.2, {@link Wildcard}). */
    public record WildcardBewerber(long teilnehmer, String name, String verein, Integer vorleistung) {
    }

    /**
     * @param aktiv            false, wenn das Regelwerk keine Klasseneröffnung kennt oder keine Meisterschaft ist
     * @param mindestens       gilt gerade
     * @param vorgabe          Vorgabe des Regelwerks
     */
    public record Uebersicht(boolean aktiv, int mindestens, int mindestensJugend, int vorgabe, int vorgabeJugend,
                             List<Vorschlag> vorschlaege) {
    }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final TeilnehmerService teilnehmerService;
    private final FinalmatchRepository finalmatches;
    private final AenderungService protokoll;

    public KlasseneroeffnungService(TurnierRepository turniere, TeilnehmerRepository teilnehmer,
                                    TeilnehmerService teilnehmerService, FinalmatchRepository finalmatches,
                                    AenderungService protokoll) {
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.teilnehmerService = teilnehmerService;
        this.finalmatches = finalmatches;
        this.protokoll = protokoll;
    }

    @Transactional(readOnly = true)
    public Uebersicht uebersicht(long turnierId) {
        Turnier t = turnier(turnierId);
        var regel = t.eroeffnung();
        var vorgabe = t.regeln().eroeffnung();
        if (!regel.aktiv()) {
            return new Uebersicht(false, 0, 0, vorgabe.mindestens(), vorgabe.mindestensJugend(), List.of());
        }
        Map<Klassenkennung, Klasse> nachKennung = new LinkedHashMap<>();
        Map<Klassenkennung, Integer> meldungen = new LinkedHashMap<>();
        for (Klasse k : t.getKlassen()) {
            nachKennung.put(k.kennung(), k);
            meldungen.put(k.kennung(), 0);
        }
        List<Teilnehmer> gemeldet = teilnehmer.alleImTurnier(turnierId).stream().filter(x -> !x.isAbmeldungEinzel()).toList();
        for (Teilnehmer x : gemeldet) meldungen.merge(x.getKlasse().kennung(), 1, Integer::sum);
        List<Vorschlag> out = t.regeln().klasseneroeffnung(t.runde(), meldungen, regel).stream()
                .map(v -> vorschlag(v, nachKennung.get(v.klasse()), v.ziel() == null ? null : nachKennung.get(v.ziel()), gemeldet))
                .toList();
        return new Uebersicht(true, regel.mindestens(), regel.mindestensJugend(), vorgabe.mindestens(),
                vorgabe.mindestensJugend(), out);
    }

    private static List<WildcardBewerber> wildcards(Klasse k, List<Teilnehmer> gemeldet) {
        List<Teilnehmer> alle = gemeldet.stream().filter(x -> x.getKlasse().getNummer() == k.getNummer()
                || Integer.valueOf(k.getNummer()).equals(x.getWildcardAus())).toList();
        List<Long> berechtigt = Wildcard.berechtigt(alle.stream()
                .map(x -> new Wildcard.Bewerber(x.getId(), x.getVorleistung(), x.getWildcardAus() != null)).toList());
        return alle.stream().filter(x -> berechtigt.contains(x.getId()))
                .sorted(Comparator.comparing(Teilnehmer::getVorleistung, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Teilnehmer::anzeigename))
                .map(x -> new WildcardBewerber(x.getId(), x.anzeigename(), x.vereinsname(), x.getVorleistung())).toList();
    }

    private static Vorschlag vorschlag(Eroeffnungsvorschlag v, Klasse k, Klasse ziel, List<Teilnehmer> gemeldet) {
        String anfang = "Nur " + v.meldungen() + (v.meldungen() == 1 ? " Meldung" : " Meldungen") + ", nötig sind "
                + v.mindestens() + ".";
        String text;
        boolean zusammenlegen = false;
        List<WildcardBewerber> wildcards = List.of();
        if (ziel == null) {
            text = anfang + " Eine passende Klasse gibt es nicht. Die Klasse wird nicht eröffnet.";
        } else if (v.wildcard()) {
            wildcards = wildcards(k, gemeldet);
            text = anfang + " Die Klasse " + ziel.getName() + " schießt eine andere Entfernung oder Auflage. "
                    + (wildcards.isEmpty() ? "Die zwei Wildcards für diese Klasse sind vergeben."
                    : "Die zwei Besten dürfen auf Wunsch mit einer Wildcard dort starten.");
        } else {
            zusammenlegen = true;
            text = anfang + " Sollen alle in der Klasse " + ziel.getName() + " starten?";
        }
        return new Vorschlag(k.getNummer(), k.getName(), v.meldungen(), v.mindestens(), v.art(),
                ziel == null ? null : ziel.getNummer(), ziel == null ? null : ziel.getName(), v.wildcard(),
                zusammenlegen, text, wildcards);
    }

    /** „Wer möchte dort starten?“ Der Schütze startet mit Wildcard in der höheren Klasse. Wird protokolliert. */
    @Transactional
    public Uebersicht wildcard(long turnierId, int klasseNummer, long teilnehmerId) {
        Turnier t = turnier(turnierId);
        Vorschlag v = uebersicht(turnierId).vorschlaege().stream().filter(x -> x.klasseNummer() == klasseNummer)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Die Klasse hat genug Meldungen."));
        if (v.wildcards().stream().noneMatch(x -> x.teilnehmer() == teilnehmerId)) {
            throw new IllegalArgumentException("Für diesen Schützen gibt es keine Wildcard. Sie steht nur den zwei Besten der Klasse zu.");
        }
        Klasse nach = klasse(t, v.zielNummer()).orElseThrow();
        if (finalmatches.begonnen(nach.getId())) {
            throw new IllegalArgumentException("Das Finale von " + nach.getName() + " hat schon begonnen. Dort kann niemand mehr dazukommen.");
        }
        var vorher = protokoll.bild(turnierId);
        Teilnehmer x = teilnehmer.findById(teilnehmerId).orElseThrow();
        teilnehmerService.umsetzen(x, nach);
        x.setWildcardAus(klasseNummer);
        protokoll.vergleiche(t, vorher);
        return uebersicht(turnierId);
    }

    /** Eigene Mindestzahlen, null = Vorgabe des Regelwerks. */
    @Transactional
    public Uebersicht mindestzahlen(long turnierId, Integer mindestens, Integer mindestensJugend) {
        turnier(turnierId).setEroeffnung(mindestens, mindestensJugend);
        return uebersicht(turnierId);
    }

    /** Das Büro bestätigt den Vorschlag: alle Schützen der Klasse starten in der Zielklasse. Wird protokolliert. */
    @Transactional
    public Uebersicht bestaetigen(long turnierId, int klasseNummer) {
        Turnier t = turnier(turnierId);
        Vorschlag v = uebersicht(turnierId).vorschlaege().stream().filter(x -> x.klasseNummer() == klasseNummer)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Die Klasse hat genug Meldungen."));
        if (!v.zusammenlegen()) {
            throw new IllegalArgumentException("Für die Klasse " + v.klasse() + " gibt es keine Klasse, in der alle starten können.");
        }
        Klasse von = klasse(t, v.klasseNummer()).orElseThrow();
        Klasse nach = klasse(t, v.zielNummer()).orElseThrow();
        if (finalmatches.begonnen(von.getId()) || finalmatches.begonnen(nach.getId())) {
            throw new IllegalArgumentException("Das Finale hat schon begonnen. Die Klassen lassen sich nicht mehr zusammenlegen.");
        }
        var vorher = protokoll.bild(turnierId);
        teilnehmer.alleImTurnier(turnierId).stream()
                .filter(x -> !x.isAbmeldungEinzel() && x.getKlasse().getId().equals(von.getId()))
                .forEach(x -> teilnehmerService.umsetzen(x, nach));
        protokoll.vergleiche(t, vorher);
        return uebersicht(turnierId);
    }

    private static Optional<Klasse> klasse(Turnier t, Integer nummer) {
        return t.getKlassen().stream().filter(k -> nummer != null && k.getNummer() == nummer).findFirst();
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
