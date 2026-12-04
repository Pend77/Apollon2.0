package de.apollon.server.teilnehmer;

import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.mannschaft.Mannschaftswertung;
import de.apollon.server.turnier.Turnier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Wizard 2 Unterschritt "Mannschaften". */
@Service
@Transactional
public class MannschaftService {

    private final TeilnehmerService teilnehmerService;
    private final MannschaftRepository mannschaften;
    private final de.apollon.server.protokoll.AenderungService protokoll;

    public MannschaftService(TeilnehmerService teilnehmerService, MannschaftRepository mannschaften,
                             de.apollon.server.protokoll.AenderungService protokoll) {
        this.teilnehmerService = teilnehmerService;
        this.mannschaften = mannschaften;
        this.protokoll = protokoll;
    }

    /** Nach dem ersten Ergebnis protokolliert (07 A2). */
    public Mannschaft anlegen(long turnierId, String name, List<Long> teilnehmerIds) {
        var vorher = protokoll.bild(turnierId);
        Mannschaft m = anlegenOhneProtokoll(turnierId, name, teilnehmerIds);
        mannschaften.flush();
        protokoll.vergleiche(teilnehmerService.turnier(turnierId), vorher);
        return m;
    }

    private Mannschaft anlegenOhneProtokoll(long turnierId, String name, List<Long> teilnehmerIds) {
        Turnier t = teilnehmerService.turnier(turnierId);
        if (!t.isMannschaften()) throw new IllegalArgumentException("In diesem Turnier gibt es keine Mannschaftswertung.");
        if (teilnehmerIds == null || teilnehmerIds.isEmpty()) {
            throw new IllegalArgumentException("Wer gehört zur Mannschaft?");
        }
        List<Teilnehmer> mitglieder = teilnehmerIds.stream().distinct().map(id -> teilnehmerService.laden(turnierId, id)).toList();
        Mannschaftsregel regel = Mannschaftsregel.vonSchluessel(t.getMannschaftsregel());
        List<String> fehler = new java.util.ArrayList<>(Mannschaftswertung.pruefeZusammensetzung(regel,
                mitglieder.stream().map(m -> m.getSchuetze().vereinsname()).toList(),
                mitglieder.stream().map(m -> m.getKlasse().getName()).toList()));
        for (Teilnehmer m : mitglieder) {
            if (m.isAbmeldungMannschaft()) fehler.add(m.anzeigename() + " ist für die Mannschaft abgemeldet.");
            mannschaften.mitMitglied(m.getId()).stream().filter(x -> !x.isAutomatisch()).findFirst()
                    .ifPresent(x -> fehler.add(m.anzeigename() + " schießt schon in der Mannschaft " + x.getName() + "."));
        }
        if (!fehler.isEmpty()) throw new IllegalArgumentException(String.join(" ", fehler));
        Teilnehmer erster = mitglieder.get(0);
        return mannschaften.save(new Mannschaft(t, erster.getKlasse(), name, erster.getSchuetze().getVerein(), false, mitglieder));
    }

    public void loeschen(long turnierId, long id) {
        var vorher = protokoll.bild(turnierId);
        mannschaften.delete(mannschaften.findByIdAndTurnierId(id, turnierId)
                .orElseThrow(() -> new IllegalArgumentException("Diese Mannschaft gibt es nicht.")));
        mannschaften.flush();
        protokoll.vergleiche(teilnehmerService.turnier(turnierId), vorher);
    }
}
