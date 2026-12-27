package de.apollon.server.abschluss;

import de.apollon.domain.meldung.Meldeklasse;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerService;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * W8: In welcher Klasse wird an die nächste Meisterschaft gemeldet (14 Aufgabe M9, 04 Nr. 74)? Die meldende Stufe legt es
 * fest, die Regeln stehen in {@link Meldeklasse}.
 */
@Service
@Transactional
public class MeldeklasseService {

    public record Wahl(String wert, String text) {
    }

    /** @param als gewählte Altersgruppe, dieselbe wie die Klasse, wenn nichts festgelegt ist */
    public record KlassenWahl(int nummer, String name, String als, List<Wahl> wahl) {
    }

    /**
     * @param naechste   Name der nächsten Meisterschaft
     * @param sportjahre dieses und das nächste Sportjahr
     * @param sportjahr  Sportjahr der nächsten Meisterschaft, festgelegt oder vorgeschlagen
     */
    public record Einstellung(String naechste, List<Integer> sportjahre, int sportjahr, List<KlassenWahl> klassen) {
    }

    private final TurnierRepository turniere;
    private final AenderungService protokoll;

    public MeldeklasseService(TurnierRepository turniere, AenderungService protokoll) {
        this.turniere = turniere;
        this.protokoll = protokoll;
    }

    @Transactional(readOnly = true)
    public Einstellung einstellung(long turnierId) {
        Turnier t = turnier(turnierId);
        List<KlassenWahl> klassen = t.getKlassen().stream().map(k -> new KlassenWahl(k.getNummer(), k.getName(),
                k.getWeitermeldungAls() == null ? k.getAltersgruppe() : k.getWeitermeldungAls(),
                Meldeklasse.wahl(t.regeln(), t.runde(), k.kennung()).stream().map(a -> new Wahl(a, name(t, k, a))).toList())).toList();
        Ebene e = t.getEbene();
        String naechste = e == null || e == Ebene.DEUTSCH ? "nächste Meisterschaft" : Ebene.values()[e.ordinal() + 1].bezeichnung();
        return new Einstellung(naechste, List.of(t.getSportjahr(), t.getSportjahr() + 1), sportjahr(t), klassen);
    }

    public Einstellung sportjahrSetzen(long turnierId, Integer jahr) {
        Turnier t = turnier(turnierId);
        int alt = sportjahr(t);
        t.setWeitermeldungSportjahr(jahr);
        protokoll.protokolliere(t, Aenderungsart.TURNIER, null, t.getName(), null, "Sportjahr der nächsten Meisterschaft", alt, sportjahr(t));
        return einstellung(turnierId);
    }

    public Einstellung klasseSetzen(long turnierId, int nummer, String altersgruppe) {
        Turnier t = turnier(turnierId);
        Klasse k = t.klasse(nummer);
        if (altersgruppe != null && !Meldeklasse.wahl(t.regeln(), t.runde(), k.kennung()).contains(altersgruppe)) {
            throw new IllegalArgumentException("In dieser Klasse lässt sich " + k.getName() + " nicht weitermelden.");
        }
        String alt = name(t, k, k.getWeitermeldungAls());
        k.setWeitermeldungAls(altersgruppe);
        protokoll.protokolliere(t, Aenderungsart.TURNIER, null, k.getName(), null, "Klasse der nächsten Meisterschaft", alt,
                name(t, k, k.getWeitermeldungAls()));
        return einstellung(turnierId);
    }

    static int sportjahr(Turnier t) {
        return t.getWeitermeldungSportjahr() != null ? t.getWeitermeldungSportjahr()
                : Meldeklasse.sportjahrVorschlag(t.getDatum(), t.getSportjahr());
    }

    /** Vom Büro festgelegte Altersgruppen je Klasse dieses Turniers. */
    static Map<Klassenkennung, String> festgelegt(Turnier t) {
        Map<Klassenkennung, String> als = new HashMap<>();
        t.getKlassen().stream().filter(k -> k.getWeitermeldungAls() != null).forEach(k -> als.put(k.kennung(), k.getWeitermeldungAls()));
        return als;
    }

    static Meldeklasse.Ergebnis fuer(Turnier t, Teilnehmer x, Map<Klassenkennung, String> als) {
        var s = x.getSchuetze();
        Geschlecht g = s.getGeschlecht() == null ? x.getKlasse().getGeschlecht() : s.getGeschlecht();
        return Meldeklasse.ermittle(t.regeln(), t.runde(), x.getKlasse().kennung(), g, s.getGeburtsdatum(), t.getSportjahr(), sportjahr(t), als);
    }

    private static String name(Turnier t, Klasse k, String altersgruppe) {
        if (altersgruppe == null || altersgruppe.equals(k.getAltersgruppe())) return k.getName();
        return t.regeln().katalog(t.runde(), null).stream().filter(w -> w.kennung().bogenklasse().equals(k.getBogenklasse())
                        && w.kennung().altersgruppe().equals(altersgruppe)
                        && (w.kennung().geschlecht() == k.getGeschlecht() || w.kennung().geschlecht() == Geschlecht.GEMISCHT
                        || k.getGeschlecht() == Geschlecht.GEMISCHT))
                .map(w -> w.name()).distinct().collect(java.util.stream.Collectors.joining(" oder "));
    }

    private Turnier turnier(long id) {
        Turnier t = turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
        if (!TeilnehmerService.weitermeldungFragen(t)) {
            throw new IllegalArgumentException("Bei diesem Turnier wird nicht an eine nächste Meisterschaft weitergemeldet.");
        }
        return t;
    }
}
