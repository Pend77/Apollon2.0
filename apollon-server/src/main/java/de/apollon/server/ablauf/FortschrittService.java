package de.apollon.server.ablauf;

import de.apollon.domain.ablauf.Ablaufleiste.Fortschritt;
import de.apollon.domain.ablauf.Station;
import de.apollon.server.druck.DruckService;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.ergebnis.ZettelService;
import de.apollon.server.finale.FinaleService;
import de.apollon.server.gleichstand.GleichstandService;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.turnier.Turnier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Sammelt den Stand jeder Station für die Ablaufleiste. Jeder Wizard meldet hier, wann er fertig ist. */
@Service
@Transactional(readOnly = true)
public class FortschrittService {

    private final Auswertung auswertung;
    private final GleichstandService gleichstaende;
    private final FinaleService finale;
    private final DruckService druck;
    private final ZettelService zettelService;
    private final de.apollon.server.teilnehmer.TeilnehmerService teilnehmerService;

    public FortschrittService(Auswertung auswertung, GleichstandService gleichstaende, FinaleService finale, DruckService druck,
                              ZettelService zettelService, de.apollon.server.teilnehmer.TeilnehmerService teilnehmerService) {
        this.teilnehmerService = teilnehmerService;
        this.zettelService = zettelService;
        this.auswertung = auswertung;
        this.gleichstaende = gleichstaende;
        this.finale = finale;
        this.druck = druck;
    }

    public Map<Station, Fortschritt> fortschritt(Turnier t) {
        Map<Station, Fortschritt> f = new EnumMap<>(Station.class);
        f.put(Station.TURNIER_ANLEGEN, t.getWizardSchritt() >= 8 ? Fortschritt.ERLEDIGT : Fortschritt.BEGONNEN);

        Collection<Auswertung.Stand> staende = auswertung.staende(t.getId()).values();
        List<Teilnehmer> aktive = staende.stream().map(Auswertung.Stand::teilnehmer).toList();
        f.put(Station.TEILNEHMER, aktive.isEmpty() ? Fortschritt.OFFEN
                // Im reinen Mannschaftsturnier zählt nur, wer in einer Mannschaft steht (07 H2)
                : teilnehmerService.ohneMannschaft(t).isEmpty() ? Fortschritt.ERLEDIGT : Fortschritt.WARNUNG);

        long mitPlatz = aktive.stream().filter(x -> x.startplatz() != null).count();
        f.put(Station.SCHEIBENPLAN, aktive.isEmpty() || mitPlatz == 0 ? Fortschritt.OFFEN
                : mitPlatz == aktive.size() ? Fortschritt.ERLEDIGT : Fortschritt.WARNUNG);

        boolean begonnen = staende.stream().anyMatch(Auswertung.Stand::begonnen);
        // Wer einen beanstandeten Zettel hat, bekommt kein vollständiges Ergebnis mehr (07 D1)
        boolean alle = !staende.isEmpty() && staende.stream().allMatch(s -> s.vollstaendig() || s.beanstandet());
        ZettelService.Uebersicht zettel = zettelService.uebersicht(t.getId());
        // Grün erst, wenn alle Ergebnisse amtlich sind (07 D1 Punkt 6)
        boolean zettelFertig = zettel.offen() == 0 && zettel.unterschrift() == 0 && zettel.beanstandet() == 0;
        f.put(Station.TURNIERTAG, zettel.beanstandet() > 0 ? Fortschritt.WARNUNG
                : alle && zettelFertig ? Fortschritt.ERLEDIGT : begonnen ? Fortschritt.BEGONNEN : Fortschritt.OFFEN);

        List<GleichstandService.KlassenStand> finalklassen = gleichstaende.uebersicht(t.getId()).klassen();
        boolean offeneFaelle = finalklassen.stream().anyMatch(k -> k.vollstaendig() && k.offen());
        f.put(Station.GLEICHSTAENDE, offeneFaelle ? Fortschritt.WARNUNG : alle ? Fortschritt.ERLEDIGT : Fortschritt.OFFEN);

        List<FinaleService.KlassenFinale> finals = finale.uebersicht(t.getId());
        // Dieselbe Regel wie bei der Rückfrage vor dem Abschluss: Eine Klasse ohne Schützen hält nichts auf
        // Gibt es nach der fertigen Qualifikation gar kein Finale, z. B. ohne Mixed-Team (04 Nr. 89), bleibt nichts offen
        boolean finaleFertig = (alle && zettelFertig || finals.stream().anyMatch(FinaleService.KlassenFinale::fertig))
                && FinaleService.offene(finals, finalklassen).isEmpty();
        boolean finaleBegonnen = finals.stream().anyMatch(FinaleService.KlassenFinale::erstellt);
        f.put(Station.FINALE, finaleFertig ? Fortschritt.ERLEDIGT : finaleBegonnen ? Fortschritt.BEGONNEN : Fortschritt.OFFEN);

        DruckService.Stand druckStand = druck.stand(t.getId());
        f.put(Station.DRUCKEN, druckStand.pflichtErledigt() ? Fortschritt.ERLEDIGT
                : druckStand.begonnen() ? Fortschritt.BEGONNEN : Fortschritt.OFFEN);

        f.put(Station.ABSCHLUSS, t.isAbgeschlossen() ? Fortschritt.ERLEDIGT : Fortschritt.OFFEN);
        return f;
    }
}
