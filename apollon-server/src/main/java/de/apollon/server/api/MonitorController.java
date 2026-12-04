package de.apollon.server.api;

import de.apollon.domain.model.Ergebnis;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Live-Anzeige für Beamer oder Fernseher (ersetzt Apollon Monitor). Zwischenstand nach den erfassten Distanzen. */
@RestController
@RequestMapping("/api/turnier/{turnierId}/monitor")
class MonitorController {

    private final TurnierRepository turniere;
    private final Auswertung auswertung;

    MonitorController(TurnierRepository turniere, Auswertung auswertung) {
        this.turniere = turniere;
        this.auswertung = auswertung;
    }

    record Zeile(Integer platz, String name, String verein, int ringe, int zaehler1, int zaehler2,
                 List<Integer> distanzen, boolean vollstaendig, int zaehler3) {
    }

    record KlassenTabelle(String klasse, List<Zeile> zeilen) {
    }

    record Monitor(String turnier, Integer durchgang, int durchgaenge, String zaehler1, String zaehler2, long erfasst, long gesamt, List<KlassenTabelle> klassen,
                   String zaehler3) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    Monitor monitor(@PathVariable long turnierId, @RequestParam(required = false) Integer durchgang) {
        Turnier t = turniere.findById(turnierId).orElseThrow(() -> new NichtGefunden("Dieses Turnier gibt es nicht."));
        Map<Long, Auswertung.Stand> staende = new java.util.HashMap<>(auswertung.staende(turnierId));
        if (durchgang != null) staende.values().removeIf(s -> s.teilnehmer().getDurchgang() != durchgang);
        List<KlassenTabelle> klassen = new ArrayList<>();
        for (Klasse k : t.getKlassen()) {
            List<Zeile> zeilen = auswertung.rangliste(t, k, staende, false).stream().map(r -> {
                Ergebnis s = r.stand().summe();
                return new Zeile(r.platzierung().platz(), r.stand().teilnehmer().anzeigename(),
                        r.stand().teilnehmer().getSchuetze().vereinsname(), s.ringe(), s.zaehler1(), s.zaehler2(),
                        r.stand().distanzen().values().stream().map(Ergebnis::ringe).toList(), r.stand().vollstaendig(), s.zaehler3());
            }).toList();
            // Klassen ohne jedes Ergebnis (z. B. die erst am nächsten Tag schießen) nicht anzeigen
            if (zeilen.stream().anyMatch(z -> !z.distanzen().isEmpty())) klassen.add(new KlassenTabelle(k.getName(), zeilen));
        }
        long gesamt = staende.values().stream().mapToLong(Auswertung.Stand::soll).sum();
        long erfasst = staende.values().stream().mapToLong(s -> s.distanzen().size()).sum();
        return new Monitor(t.getName(), durchgang, t.getDurchgaenge(), t.gleichstand().bezeichnung(1), t.gleichstand().bezeichnung(2), erfasst, gesamt, klassen,
                t.gleichstand().bezeichnung(3));
    }
}
