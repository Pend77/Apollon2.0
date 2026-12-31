package de.apollon.server.api;

import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.server.finale.FinaleService;
import de.apollon.server.finale.FinaleService.KlassenFinale;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Wizard 7 "Finale". */
@RestController
@RequestMapping("/api/turnier/{turnierId}/finale")
class FinaleController {

    private final FinaleService service;
    private final de.apollon.server.finale.FinalpfeilService pfeile;

    FinaleController(FinaleService service, de.apollon.server.finale.FinalpfeilService pfeile) {
        this.service = service;
        this.pfeile = pfeile;
    }

    /**
     * @param stechenSieger Einzel: Sieger des Stechens. Teams: wessen Pfeil näher am Zentrum liegt, nur bei gleicher Summe
     * @param stechenA      Teams: Pfeile im Stechen je Mitglied (SpO 6.5.3.3.8)
     */
    record PassenAnfrage(List<Integer> passenA, List<Integer> passenB, Seite stechenSieger, List<Integer> stechenA,
                         List<Integer> stechenB, int version) {
    }

    @GetMapping
    List<KlassenFinale> uebersicht(@PathVariable long turnierId) {
        return service.uebersicht(turnierId);
    }

    @PostMapping("/{klasse}/erstellen")
    List<KlassenFinale> erstellen(@PathVariable long turnierId, @PathVariable int klasse,
                                  @org.springframework.web.bind.annotation.RequestParam(defaultValue = "EINZEL")
                                  de.apollon.domain.finale.Wettbewerb wettbewerb) {
        return service.erstellen(turnierId, klasse, wettbewerb);
    }

    /** @param uhrzeit „14:30“ oder null */
    record UhrzeitAnfrage(de.apollon.domain.finale.Wettbewerb wettbewerb, int runde, java.time.LocalTime uhrzeit) {
    }

    @GetMapping("/uhrzeiten")
    List<FinaleService.Finalzeit> uhrzeiten(@PathVariable long turnierId) {
        return service.uhrzeiten(turnierId);
    }

    /** Geplante Uhrzeit einer Finalrunde (13 B5). */
    @PutMapping("/{klasse}/uhrzeit")
    List<FinaleService.Finalzeit> uhrzeit(@PathVariable long turnierId, @PathVariable int klasse, @RequestBody UhrzeitAnfrage a) {
        return service.uhrzeit(turnierId, klasse, a.wettbewerb() == null ? de.apollon.domain.finale.Wettbewerb.EINZEL : a.wettbewerb(),
                a.runde(), a.uhrzeit());
    }

    @PutMapping("/match/{matchId}")
    List<KlassenFinale> passen(@PathVariable long turnierId, @PathVariable long matchId, @RequestBody PassenAnfrage a) {
        return service.passen(turnierId, matchId, a.passenA() == null ? List.of() : a.passenA(),
                a.passenB() == null ? List.of() : a.passenB(), a.stechenSieger(), a.stechenA(), a.stechenB(), a.version());
    }

    // ---- Finalzettel im Büro (07 D3), nur am Laptop

    @GetMapping("/match/{matchId}/zettel")
    de.apollon.server.finale.FinalpfeilService.ZettelDaten zettel(@PathVariable long turnierId, @PathVariable long matchId) {
        return pfeile.zettel(turnierId, matchId);
    }

    @PutMapping("/match/{matchId}/zettel")
    de.apollon.server.finale.FinalpfeilService.ZettelDaten zettelSpeichern(@PathVariable long turnierId, @PathVariable long matchId,
                                                                          @RequestBody de.apollon.server.finale.FinalpfeilService.Eingabe e) {
        return pfeile.zettelSpeichern(turnierId, matchId, e);
    }

    record UnterschriftAnfrage(boolean a, boolean b, boolean schreiber) {
    }

    @PutMapping("/match/{matchId}/unterschriften")
    de.apollon.server.finale.FinalpfeilService.ZettelDaten unterschriften(@PathVariable long turnierId, @PathVariable long matchId,
                                                                         @RequestBody UnterschriftAnfrage a) {
        return pfeile.unterschriften(turnierId, matchId, a.a(), a.b(), a.schreiber());
    }

    @PostMapping("/match/{matchId}/beanstanden")
    de.apollon.server.finale.FinalpfeilService.ZettelDaten beanstanden(@PathVariable long turnierId, @PathVariable long matchId,
                                                                      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "true") boolean ja) {
        return pfeile.beanstanden(turnierId, matchId, ja);
    }

    @PostMapping("/match/{matchId}/zettel/neu")
    de.apollon.server.finale.FinalpfeilService.ZettelDaten neuErfassen(@PathVariable long turnierId, @PathVariable long matchId) {
        return pfeile.neuErfassen(turnierId, matchId);
    }

    /** @param abwesend wer nicht angetreten ist */
    record NichtAngetretenAnfrage(Seite abwesend, int version) {
    }

    /** „Gegner nicht angetreten“: Der Anwesende gewinnt ohne Zettel (World Archery Book 3, 11.4.2). */
    @PostMapping("/match/{matchId}/nicht-angetreten")
    List<KlassenFinale> nichtAngetreten(@PathVariable long turnierId, @PathVariable long matchId, @RequestBody NichtAngetretenAnfrage a) {
        return service.nichtAngetreten(turnierId, matchId, a.abwesend(), a.version());
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/match/{matchId}/nicht-angetreten")
    List<KlassenFinale> nichtAngetretenZuruecknehmen(@PathVariable long turnierId, @PathVariable long matchId,
                                                     @org.springframework.web.bind.annotation.RequestParam int version) {
        return service.nichtAngetretenZuruecknehmen(turnierId, matchId, version);
    }

    record SiegerAnfrage(Seite sieger) {
    }

    /** Strittiges Match: Wer kommt weiter? Immer mit Begründung (04_Offene_Fragen Nr. 38). */
    @PostMapping("/match/{matchId}/sieger")
    List<KlassenFinale> sieger(@PathVariable long turnierId, @PathVariable long matchId, @RequestBody SiegerAnfrage a) {
        return service.siegerEntscheiden(turnierId, matchId, a.sieger());
    }
}
