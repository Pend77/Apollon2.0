package de.apollon.server.api;

import de.apollon.domain.model.Nationen;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Länder für die Auswahl in W2 (07 C5): Kürzel nach IOC, Dateiname der Flagge, deutscher Name. */
@RestController
class NationenController {

    @GetMapping("/api/nationen")
    List<Nationen.Nation> nationen() {
        return Nationen.alle();
    }
}
