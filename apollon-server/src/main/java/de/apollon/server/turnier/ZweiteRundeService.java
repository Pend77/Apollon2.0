package de.apollon.server.turnier;

import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.finale.FinalmatchRepository;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.rekord.RekordpruefungService;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Zweite Runde an einem weiteren Tag (14 M20, 04 Nr. 48 bis 53 und 81): Feld an zwei Tagen und beim DBSV die Jagdrunde
 * nach der Waldrunde. Sie ist ein eigenes Turnier mit denselben Schützen und Mannschaften. {@link Auswertung} rechnet die
 * erste Runde dazu, deshalb gelten Ergebnisliste, Finale, Urkunden und Meldung dort für beide Runden zusammen.
 */
@Service
@Transactional
public class ZweiteRundeService {

    public record Verweis(long id, String name) {
    }

    /**
     * @param moeglich ob hier eine zweite Runde angelegt werden kann
     * @param runde    Name der Runde, die dann geschossen wird
     * @param zweite   schon angelegte zweite Runde
     * @param erste    wenn dieses Turnier selbst die zweite Runde ist
     */
    public record Lage(boolean moeglich, String runde, String name, LocalDate datum, boolean mitFinale, Verweis zweite, Verweis erste) {
    }

    /** @param ohneErgebnis Schützen ohne vollständiges Ergebnis, sie sind nicht dabei */
    public record Angelegt(long id, int schuetzen, int mannschaften, List<String> ohneErgebnis) {
    }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final MannschaftRepository mannschaften;
    private final FinalmatchRepository finalmatches;
    private final Auswertung auswertung;
    private final RekordpruefungService rekorde;
    private final AenderungService protokoll;

    public ZweiteRundeService(TurnierRepository turniere, TeilnehmerRepository teilnehmer, MannschaftRepository mannschaften,
                              FinalmatchRepository finalmatches, Auswertung auswertung, RekordpruefungService rekorde, AenderungService protokoll) {
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.mannschaften = mannschaften;
        this.finalmatches = finalmatches;
        this.auswertung = auswertung;
        this.rekorde = rekorde;
        this.protokoll = protokoll;
    }

    @Transactional(readOnly = true)
    public Lage lage(long turnierId) {
        Turnier t = turnier(turnierId);
        Verweis erste = t.getErsteRunde() == null ? null : new Verweis(t.getErsteRunde().getId(), t.getErsteRunde().getName());
        Verweis zweite = turniere.findByErsteRundeId(turnierId).map(x -> new Verweis(x.getId(), x.getName())).orElse(null);
        var runde = t.regeln().zweiteRunde(t.runde());
        boolean moeglich = runde.isPresent() && erste == null && zweite == null;
        return new Lage(moeglich, runde.map(de.apollon.domain.regelwerk.Runde::name).orElse(null), t.getName() + ", 2. Runde",
                letzterTag(t).plusDays(1), t.isFinale(), zweite, erste);
    }

    public Angelegt anlegen(long turnierId, String name, LocalDate datum) {
        Turnier t = turnier(turnierId);
        if (t.getErsteRunde() != null) throw new IllegalArgumentException("Das ist schon die zweite Runde. Eine dritte gibt es nicht.");
        if (turniere.findByErsteRundeId(turnierId).isPresent()) throw new IllegalArgumentException("Die zweite Runde gibt es schon.");
        var runde = t.regeln().zweiteRunde(t.runde()).orElseThrow(() ->
                new IllegalArgumentException("Bei " + t.runde().name() + " gibt es keine zweite Runde an einem weiteren Tag."));
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Wie soll die zweite Runde heißen?");
        if (datum == null || datum.isBefore(t.getDatum())) throw new IllegalArgumentException("An welchem Tag wird die zweite Runde geschossen?");
        if (!finalmatches.imTurnier(turnierId).isEmpty()) {
            throw new IllegalArgumentException("Das Finale ist schon erstellt. Die zweite Runde gehört davor, das Finale kommt nach beiden Runden.");
        }
        List<Auswertung.Stand> staende = auswertung.staende(turnierId).values().stream()
                .sorted(Comparator.comparing(s -> s.teilnehmer().getId())).toList();
        List<Auswertung.Stand> dabei = staende.stream().filter(s -> s.vollstaendig() && !s.beanstandet() && !s.teilnehmer().getSchuetze().isGeloescht()).toList();
        if (dabei.isEmpty()) throw new IllegalArgumentException("Die zweite Runde geht erst, wenn die Ergebnisse der ersten erfasst sind.");

        Turnier z = turniere.save(Turnier.zweiteRunde(t, runde, name.trim(), datum));
        rekorde.speichern(z, rekorde.angaben(turnierId));
        Map<Long, Teilnehmer> neu = new HashMap<>();
        for (Auswertung.Stand s : dabei) {
            Teilnehmer x = s.teilnehmer();
            neu.put(x.getId(), teilnehmer.save(x.fuerZweiteRunde(z, z.klasse(x.getKlasse().getNummer()))));
        }
        int teams = 0;
        for (Mannschaft m : mannschaften.jedeArtImTurnier(turnierId)) {
            // Vereinsmannschaften entstehen in Station 6 neu, dann aus beiden Runden. Mixed-Teams bildet niemand neu
            if (m.isAutomatisch() && m.getArt() == Mannschaft.Art.TEAM) continue;
            List<Teilnehmer> mitglieder = m.getMitglieder().stream().map(x -> neu.get(x.getId())).filter(java.util.Objects::nonNull).toList();
            if (mitglieder.isEmpty()) continue;
            mannschaften.save(m.fuerZweiteRunde(z, z.klasse(m.getKlasse().getNummer()), mitglieder));
            teams++;
        }
        if (t.isFinale()) {
            // Das Finale kommt nach beiden Runden
            t.setOptionen(t.isMeisterschaft(), false, t.isRekorde(), t.isMannschaften());
            protokoll.protokolliere(t, Aenderungsart.TURNIER, null, null, null, "Finale", "ja", "nach der zweiten Runde");
        }
        List<String> ohne = new ArrayList<>();
        staende.stream().filter(s -> !dabei.contains(s)).forEach(s -> ohne.add(s.teilnehmer().vorname() + " " + s.teilnehmer().nachname()));
        return new Angelegt(z.getId(), dabei.size(), teams, ohne);
    }

    private static LocalDate letzterTag(Turnier t) {
        return t.getDurchgangsplan().stream().map(Durchgang::getDatum).filter(java.util.Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(t.getDatum());
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
