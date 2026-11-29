package de.apollon.server.api;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.wertung.Plausibilitaet;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Prüfung einer Eingabe am Tablet beim Tippen, bevor gespeichert wird (Wizard 5). */
@RestController
@RequestMapping("/api/plausibilitaet")
class PlausibilitaetController {

    record Anfrage(Turniertyp typ, Integer pfeile, int ringe, int zaehler1, int zaehler2, boolean nurRinge) {
    }

    record Antwort(boolean gueltig, List<String> meldungen) {
    }

    @PostMapping
    Antwort pruefe(@RequestBody Anfrage a) {
        int pfeile = a.pfeile() == null ? a.typ().pfeileProDistanz() : a.pfeile();
        List<String> m = a.nurRinge()
                ? Plausibilitaet.pruefeNurRinge(a.ringe(), pfeile, a.typ().schema())
                : Plausibilitaet.pruefe(new Ergebnis(a.ringe(), a.zaehler1(), a.zaehler2()), pfeile, a.typ().schema());
        return new Antwort(m.isEmpty(), m);
    }
}
