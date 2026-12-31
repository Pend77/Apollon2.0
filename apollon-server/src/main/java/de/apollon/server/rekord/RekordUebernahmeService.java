package de.apollon.server.rekord;

import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.domain.rekord.Rekord;
import de.apollon.domain.rekord.Rekordliste;
import de.apollon.domain.rekord.Rekordpruefung.Markierung;
import de.apollon.domain.rekord.Rekorduebernahme;
import de.apollon.domain.rekord.Rekorduebernahme.Kandidat;
import de.apollon.domain.rekord.Rekorduebernahme.Vorschlag;
import de.apollon.server.abschluss.ErgebnisService;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Neue Rekorde eines Turniers in W8 zeigen und in den Stamm übernehmen (07 Aufgabe F3). Die Kandidaten sind genau die
 * Markierungen der Ergebnisliste (F2). Jede Übernahme steht im Änderungsprotokoll des Turniers (A2).
 */
@Service
public class RekordUebernahmeService {

    /**
     * Ein neuer Rekord, wie W8 und das PDF ihn zeigen.
     *
     * @param kennung       fester Schlüssel für die Übernahme, bleibt gleich, solange sich das Ergebnis nicht ändert
     * @param klasse        Klasse des Rekords, bei einem Junior im Herrenrekord die Herrenklasse
     * @param gleichstand   das Ergebnis stellt den Rekord nur ein
     * @param vorgeschlagen bestes Ergebnis für diesen Rekord im Turnier
     * @param hinweis       warum nicht vorgeschlagen, sonst null
     */
    public record Neu(String kennung, String ebene, String kuerzel, String gebiet, String klasse, boolean mannschaft,
                      String inhaber, String verein, int ringe, int bisherRinge, String bisherInhaber,
                      LocalDate bisherDatum, boolean gleichstand, boolean vorgeschlagen, String hinweis,
                      boolean uebernommen) {
    }

    /** Ein aus diesem Turnier übernommener Rekord, der nicht mehr zu den Ergebnissen passt (13 B6), und warum. */
    public record Ueberholt(long id, String kuerzel, String gebiet, String klasse, String inhaber, String verein, int ringe,
                            String grund) {
    }

    /**
     * @param abgeschlossen erst nach dem Abschluss lässt sich übernehmen
     * @param pruefung      das Turnier prüft überhaupt Rekorde (W1)
     */
    public record Uebersicht(boolean abgeschlossen, boolean pruefung, List<Neu> rekorde, List<Ueberholt> ueberholt) {
    }

    private final ErgebnisService ergebnisse;
    private final RekordService rekorde;
    private final RekordpruefungService rekordpruefung;
    private final AenderungService aenderungen;
    private final TurnierRepository turniere;

    public RekordUebernahmeService(ErgebnisService ergebnisse, RekordService rekorde, RekordpruefungService rekordpruefung,
                                   AenderungService aenderungen, TurnierRepository turniere) {
        this.ergebnisse = ergebnisse;
        this.rekorde = rekorde;
        this.rekordpruefung = rekordpruefung;
        this.aenderungen = aenderungen;
        this.turniere = turniere;
    }

    @Transactional(readOnly = true)
    public Uebersicht uebersicht(long turnierId) {
        Turnier t = turnier(turnierId);
        List<Stand> alle = vorschlaege(t);
        return new Uebersicht(t.isAbgeschlossen(), rekordpruefung.pruefer(t) != null,
                alle.stream().map(v -> neu(v.vorschlag(), v.uebernommen())).toList(), ueberholt(t, alle));
    }

    private List<Ueberholt> ueberholt(Turnier t, List<Stand> alle) {
        return rekorde.ausTurnier(t.getId()).stream()
                .filter(r -> alle.stream().noneMatch(s -> RekordService.derselbe(r, s.vorschlag().neu())))
                .map(r -> {
                    boolean nurName = alle.stream().map(s -> s.vorschlag().neu())
                            .anyMatch(n -> n.schluessel().equals(r.schluessel()) && n.ringe() == r.ringe());
                    RekordService.Zeile z = RekordService.anzeige(r);
                    return new Ueberholt(r.id(), r.ebene().kuerzel(), r.gebiet(), z.klasseName(), r.inhaber(),
                            r.inhaberVerein(), r.ringe(), nurName ? "Der Name im Turnier lautet anders."
                            : "So steht es nicht mehr in den Ergebnissen.");
                }).toList();
    }

    /** Nimmt einen Rekord wieder aus dem Stamm, der nicht mehr zu den Ergebnissen passt (13 B6). Ein abgelöster gilt dann wieder. */
    @Transactional
    public Uebersicht zuruecknehmen(long turnierId, long rekordId) {
        Turnier t = turnier(turnierId);
        if (!t.isAbgeschlossen()) {
            throw new IllegalArgumentException("Das geht erst nach dem Abschluss, damit sich die Ergebnisse nicht mehr ändern. Ist das Turnier fertig?");
        }
        Ueberholt u = ueberholt(t, vorschlaege(t)).stream().filter(x -> x.id() == rekordId).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Dieser Rekord passt zu den Ergebnissen oder steht nicht mehr im Stamm. Bitte die Seite neu laden."));
        rekorde.loeschen(rekordId);
        aenderungen.protokolliereOhnePruefung(t, Aenderungsart.REKORD, rekordId, u.inhaber(),
                u.kuerzel() + " " + u.klasse() + (u.gebiet() == null ? "" : " " + u.gebiet()),
                u.ringe() + " " + u.inhaber(), null, "Rekord wieder aus dem Stamm genommen");
        return uebersicht(turnierId);
    }

    /** Übernimmt die gewählten Rekorde. Schon übernommene werden übersprungen. */
    @Transactional
    public Uebersicht uebernehmen(long turnierId, List<String> kennungen) {
        Turnier t = turnier(turnierId);
        if (!t.isAbgeschlossen()) {
            throw new IllegalArgumentException("Rekorde werden erst nach dem Abschluss übernommen. Ist das Turnier fertig?");
        }
        if (kennungen == null || kennungen.isEmpty()) throw new IllegalArgumentException("Welche Rekorde sollen in den Stamm?");
        List<Stand> alle = vorschlaege(t);
        Set<String> gewaehlt = new HashSet<>(kennungen);
        Set<String> bekannt = new HashSet<>();
        alle.forEach(s -> bekannt.add(kennung(s.vorschlag().neu())));
        if (!bekannt.containsAll(gewaehlt)) {
            throw new IllegalArgumentException("Ein gewählter Rekord steht nicht mehr in der Liste. Bitte die Seite neu laden.");
        }
        for (Stand s : alle) {
            Rekord r = s.vorschlag().neu();
            if (s.uebernommen() || !gewaehlt.contains(kennung(r))) continue;
            long id = rekorde.uebernehmenAusTurnier(r, t.getId());
            Neu n = neu(s.vorschlag(), false);
            aenderungen.protokolliereOhnePruefung(t, Aenderungsart.REKORD, id, n.inhaber(),
                    n.kuerzel() + " " + n.klasse() + (n.gebiet() == null ? "" : " " + n.gebiet()),
                    n.bisherRinge() + " " + n.bisherInhaber(), n.ringe() + " " + n.inhaber(),
                    "Neuer Rekord in den Stamm übernommen");
        }
        return uebersicht(turnierId);
    }

    private record Stand(Vorschlag vorschlag, boolean uebernommen) {
    }

    private List<Stand> vorschlaege(Turnier t) {
        List<Kandidat> kandidaten = new ArrayList<>();
        for (ErgebnisService.Rekordfund f : ergebnisse.rekordfunde(t.getId())) {
            for (Markierung m : f.treffer().markierungen()) {
                kandidaten.add(new Kandidat(f.inhaber(), f.verein(), f.ringe(), m));
            }
        }
        List<Rekord> schonDa = rekorde.ausTurnier(t.getId());
        return Rekorduebernahme.vorschlaege(kandidaten, t.getDatum(), t.getOrt()).stream()
                .map(v -> new Stand(v, schonDa.stream().anyMatch(r -> RekordService.derselbe(r, v.neu()))))
                .toList();
    }

    private static Neu neu(Vorschlag v, boolean uebernommen) {
        Rekord r = v.neu();
        Rekord b = v.kandidat().markierung().bisher();
        RekordService.Zeile z = RekordService.anzeige(r);
        return new Neu(kennung(r), r.ebene().bezeichnung(), r.ebene().kuerzel(), r.gebiet(), z.klasseName(),
                r.mannschaft(), r.inhaber(), r.inhaberVerein(), r.ringe(), b.ringe(), b.inhaber(), b.datum(),
                v.kandidat().markierung().gleichstand(), v.vorgeschlagen(), v.hinweis(), uebernommen);
    }

    /** Fester Text aus Schlüssel, Ringen und Inhaber. */
    static String kennung(Rekord r) {
        Rekord.Schluessel s = r.schluessel();
        return String.join("|", s.regelwerk().name(), s.runde(), String.valueOf(s.distanzen()),
                s.klasse().bogenklasse(), s.klasse().altersgruppe(), s.klasse().geschlecht().name(),
                String.valueOf(s.mannschaft()), s.ebene().name(), String.valueOf(s.gebiet()),
                String.valueOf(r.ringe()), Rekordliste.normal(r.inhaber()));
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
