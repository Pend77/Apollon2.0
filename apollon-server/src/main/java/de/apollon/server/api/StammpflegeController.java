package de.apollon.server.api;

import de.apollon.server.stamm.SchuetzeService;
import de.apollon.server.stamm.VereinService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** Seiten /schuetzen und /vereine (14 M4). Nur am Laptop. */
@RestController
@RequestMapping("/api/stammpflege")
class StammpflegeController {

    record VereinAnfrage(String name, String vereinsnummer, String landesverband) {
    }

    record Paar(long bleibt, long weg) {
    }

    /** @param sicherung Dateiname der Sicherung von vorher */
    record Zusammengefuehrt(String sicherung) {
    }

    private final VereinService vereine;
    private final SchuetzeService schuetzen;

    StammpflegeController(VereinService vereine, SchuetzeService schuetzen) {
        this.vereine = vereine;
        this.schuetzen = schuetzen;
    }

    @GetMapping("/vereine")
    VereinService.Liste vereine() {
        return vereine.liste();
    }

    @PutMapping("/vereine/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void vereinAendern(@PathVariable long id, @RequestBody VereinAnfrage a) {
        vereine.aendern(id, a.name(), a.vereinsnummer(), a.landesverband());
    }

    @GetMapping("/vereine/zusammenfuehren")
    VereinService.Vorschau vereinVorschau(@RequestParam long bleibt, @RequestParam long weg) {
        return vereine.vorschau(bleibt, weg);
    }

    @PostMapping("/vereine/zusammenfuehren")
    Zusammengefuehrt vereineZusammen(@RequestBody Paar p) {
        return new Zusammengefuehrt(vereine.zusammenfuehren(p.bleibt(), p.weg()));
    }

    @DeleteMapping("/vereine/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void vereinLoeschen(@PathVariable long id) {
        vereine.loeschen(id);
    }

    @GetMapping("/schuetzen")
    SchuetzeService.Liste schuetzen(@RequestParam(defaultValue = "") String suche, @RequestParam(required = false) Long verein,
                                    @RequestParam(required = false) Integer seitJahren, @RequestParam(defaultValue = "false") boolean ausgeblendete) {
        return schuetzen.liste(suche, verein, seitJahren, ausgeblendete);
    }

    @GetMapping("/schuetzen/vorschlaege")
    List<SchuetzeService.Paar> vorschlaege() {
        return schuetzen.vorschlaege();
    }

    @PutMapping("/schuetzen/{id}")
    SchuetzeService.Zeile schuetzeAendern(@PathVariable long id, @RequestBody SchuetzeService.Angaben a) {
        return schuetzen.aendern(id, a);
    }

    @PutMapping("/schuetzen/{id}/ausgeblendet")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void ausblenden(@PathVariable long id, @RequestParam boolean wert) {
        schuetzen.ausblenden(id, wert);
    }

    @GetMapping("/schuetzen/zusammenfuehren")
    SchuetzeService.Vorschau schuetzeVorschau(@RequestParam long bleibt, @RequestParam long weg) {
        return schuetzen.vorschau(bleibt, weg);
    }

    @PostMapping("/schuetzen/zusammenfuehren")
    Zusammengefuehrt schuetzenZusammen(@RequestBody Paar p) {
        return new Zusammengefuehrt(schuetzen.zusammenfuehren(p.bleibt(), p.weg()));
    }

    @GetMapping("/schuetzen/{id}/loeschen")
    SchuetzeService.LoeschVorschau loeschVorschau(@PathVariable long id) {
        return schuetzen.loeschVorschau(id);
    }

    @DeleteMapping("/schuetzen/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void schuetzeLoeschen(@PathVariable long id, @RequestParam(defaultValue = "false") boolean rekorde) {
        schuetzen.loeschen(id, rekorde);
    }

    /** Auskunft zu einem Schützen (Art. 15 DSGVO). Der Dateiname enthält keinen Namen. */
    @GetMapping("/schuetzen/{id}/auskunft.txt")
    ResponseEntity<byte[]> auskunft(@PathVariable long id) {
        return ResponseEntity.ok().contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"auskunft-" + id + ".txt\"")
                .body(schuetzen.auskunft(id).getBytes(StandardCharsets.UTF_8));
    }
}
