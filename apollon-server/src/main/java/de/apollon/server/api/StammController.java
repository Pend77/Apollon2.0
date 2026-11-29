package de.apollon.server.api;

import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Geschlecht;
import de.apollon.server.stamm.Schuetze;
import de.apollon.server.stamm.SchuetzeRepository;
import de.apollon.server.stamm.Verein;
import de.apollon.server.stamm.VereinRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Schützenstamm und Vereine, für "Aus früheren Turnieren übernehmen" und die Vereinsvorschläge. */
@RestController
@RequestMapping("/api/stamm")
class StammController {

    private final SchuetzeRepository schuetzen;
    private final VereinRepository vereine;

    StammController(SchuetzeRepository schuetzen, VereinRepository vereine) {
        this.schuetzen = schuetzen;
        this.vereine = vereine;
    }

    record SchuetzeTreffer(long id, String vorname, String nachname, String verein, Geschlecht geschlecht,
                           LocalDate geburtsdatum, Bogenart bogen, LocalDate zuletztAm) {
    }

    /** Alle Wörter müssen in Vorname, Nachname oder Verein vorkommen. */
    @GetMapping("/schuetzen")
    @Transactional(readOnly = true)
    List<SchuetzeTreffer> schuetzen(@RequestParam(defaultValue = "") String suche) {
        String[] woerter = suche.trim().toLowerCase(Locale.GERMAN).split("\\s+");
        return schuetzen.kandidaten(woerter[0], PageRequest.of(0, 200)).stream()
                .filter(s -> Arrays.stream(woerter).allMatch(w -> text(s).contains(w)))
                .limit(50)
                .map(s -> new SchuetzeTreffer(s.getId(), s.getVorname(), s.getNachname(), s.vereinsname(),
                        s.getGeschlecht(), s.getGeburtsdatum(), s.getBogenart(), s.getZuletztAm()))
                .toList();
    }

    @GetMapping("/vereine")
    List<String> vereine(@RequestParam(defaultValue = "") String suche) {
        return vereine.findTop20ByNameContainingIgnoreCaseOrderByName(suche.trim()).stream().map(Verein::getName).toList();
    }

    private static String text(Schuetze s) {
        return (s.getVorname() + " " + s.getNachname() + " " + (s.vereinsname() == null ? "" : s.vereinsname()))
                .toLowerCase(Locale.GERMAN);
    }
}
