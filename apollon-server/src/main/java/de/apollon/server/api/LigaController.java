package de.apollon.server.api;

import de.apollon.server.liga.LigaDaten;
import de.apollon.server.liga.LigaMatchService;
import de.apollon.server.liga.LigaPdf;
import de.apollon.server.liga.LigaService;
import de.apollon.server.stamm.StammProtokoll;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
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
import java.util.Map;

/** Liga (14 M21, docs/19_Liga.md). Tablets dürfen Anzeige und Eingabe eines Matches (Zugriffsschutz). */
@RestController
@RequestMapping("/api/liga")
class LigaController {

    record Neu(long id) {
    }

    record Abzug(long mannschaft, int punkte) {
    }

    record Streichung(String grund) {
    }

    record Stechen(List<Long> reihenfolge) {
    }

    private final LigaService ligen;
    private final LigaMatchService matches;
    private final LigaPdf pdf;
    private final StammProtokoll protokoll;
    private final int port;

    LigaController(LigaService ligen, LigaMatchService matches, LigaPdf pdf, StammProtokoll protokoll, @Value("${server.port:8080}") int port) {
        this.ligen = ligen;
        this.matches = matches;
        this.pdf = pdf;
        this.protokoll = protokoll;
        this.port = port;
    }

    @GetMapping
    List<LigaDaten.Kopf> alle() {
        return ligen.alle();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Neu anlegen(@RequestBody LigaDaten.Angaben a) {
        return new Neu(ligen.anlegen(a));
    }

    @GetMapping("/{id}")
    LigaDaten.Uebersicht uebersicht(@PathVariable long id) {
        return ligen.uebersicht(id);
    }

    @PutMapping("/{id}")
    LigaDaten.Uebersicht aendern(@PathVariable long id, @RequestBody LigaDaten.Angaben a) {
        return ligen.aendern(id, a);
    }

    @DeleteMapping("/{id}")
    Map<String, String> loeschen(@PathVariable long id) {
        String datei = ligen.loeschen(id);
        return Map.of("sicherung", datei == null ? "" : datei);
    }

    @GetMapping("/{id}/neue-saison")
    LigaDaten.Angaben neueSaison(@PathVariable long id) {
        return ligen.neueSaison(id);
    }

    @PostMapping("/{id}/mannschaften/{mannschaft}/meldungen")
    LigaDaten.Uebersicht melden(@PathVariable long id, @PathVariable long mannschaft, @RequestBody LigaDaten.MeldungAngabe a) {
        return ligen.melden(id, mannschaft, a);
    }

    @PutMapping("/{id}/meldungen/{meldung}")
    LigaDaten.Uebersicht meldungAendern(@PathVariable long id, @PathVariable long meldung, @RequestBody LigaDaten.MeldungAngabe a) {
        return ligen.meldungAendern(id, meldung, a);
    }

    @PostMapping("/{id}/startnummern")
    LigaDaten.Uebersicht neuNummerieren(@PathVariable long id) {
        return ligen.neuNummerieren(id);
    }

    @DeleteMapping("/{id}/meldungen/{meldung}")
    LigaDaten.Uebersicht meldungLoeschen(@PathVariable long id, @PathVariable long meldung) {
        return ligen.meldungLoeschen(id, meldung);
    }

    /** Ohne Grund wird die Streichung zurückgenommen. */
    @PostMapping("/{id}/mannschaften/{mannschaft}/streichen")
    LigaDaten.Uebersicht streichen(@PathVariable long id, @PathVariable long mannschaft, @RequestBody Streichung s) {
        return ligen.streichen(id, mannschaft, s.grund());
    }

    @GetMapping("/{id}/tage/{nummer}")
    LigaDaten.Wettkampftag tag(@PathVariable long id, @PathVariable int nummer) {
        return ligen.tag(id, nummer);
    }

    @PostMapping("/{id}/tage/{nummer}/spielplan")
    LigaDaten.Wettkampftag spielplan(@PathVariable long id, @PathVariable int nummer) {
        return ligen.spielplan(id, nummer);
    }

    @DeleteMapping("/{id}/tage/{nummer}/spielplan")
    LigaDaten.Wettkampftag spielplanVerwerfen(@PathVariable long id, @PathVariable int nummer) {
        return ligen.spielplanVerwerfen(id, nummer);
    }

    @PostMapping("/{id}/tage/{nummer}/abzug")
    LigaDaten.Uebersicht abzug(@PathVariable long id, @PathVariable int nummer, @RequestBody Abzug a) {
        return ligen.abzug(id, nummer, a.mannschaft(), a.punkte());
    }

    @PostMapping("/{id}/stechen")
    LigaDaten.Uebersicht stechen(@PathVariable long id, @RequestBody Stechen s) {
        return ligen.stechen(id, s.reihenfolge());
    }

    @PostMapping("/{id}/abschliessen")
    LigaDaten.Uebersicht abschliessen(@PathVariable long id, @RequestParam(defaultValue = "false") boolean abbruch) {
        return ligen.abschliessen(id, abbruch);
    }

    @PostMapping("/{id}/oeffnen")
    LigaDaten.Uebersicht oeffnen(@PathVariable long id) {
        return ligen.oeffnen(id);
    }

    @GetMapping("/{id}/match/{match}")
    LigaDaten.Match match(@PathVariable long id, @PathVariable long match) {
        return matches.lesen(id, match);
    }

    @PutMapping("/{id}/match/{match}")
    LigaDaten.Match matchSpeichern(@PathVariable long id, @PathVariable long match, @RequestBody LigaDaten.MatchAngabe a) {
        return matches.speichern(id, match, a);
    }

    /** Tablet und Monitor: laufender Wettkampftag und Tabelle, ohne Meldelisten. */
    @GetMapping("/{id}/anzeige")
    LigaDaten.Anzeige anzeige(@PathVariable long id) {
        return ligen.anzeige(id);
    }

    @GetMapping("/{id}/eingabe/{match}")
    LigaDaten.Tabletmatch tablet(@PathVariable long id, @PathVariable long match) {
        return matches.tablet(id, match);
    }

    @PutMapping("/{id}/eingabe/{match}")
    LigaDaten.Tabletmatch tabletSpeichern(@PathVariable long id, @PathVariable long match, @RequestBody LigaDaten.TabletAngabe a) {
        return matches.tabletSpeichern(id, match, a);
    }

    @GetMapping("/{id}/protokoll")
    List<StammProtokoll.Eintrag> protokoll(@PathVariable long id) {
        return protokoll.lies(StammProtokoll.Art.LIGA, id);
    }

    @GetMapping("/{id}/pdf/{dokument}")
    ResponseEntity<byte[]> pdf(@PathVariable long id, @PathVariable LigaPdf.Dokument dokument, @RequestParam(required = false) Integer tag,
                               @RequestParam(required = false) Integer match, @RequestParam(required = false) Long mannschaft,
                               @RequestParam(required = false) Long meldung, @RequestParam(required = false) String adresse) {
        byte[] b = pdf.erzeuge(id, dokument, new LigaPdf.Auswahl(tag, match, mannschaft, meldung), de.apollon.server.web.Netzadressen.basis(adresse, port));
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(pdf.dateiname(id, dokument, tag), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_PDF).body(b);
    }

    @GetMapping("/{id}/tabelle.html")
    ResponseEntity<byte[]> html(@PathVariable long id) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"liga.html\"")
                .contentType(MediaType.parseMediaType("text/html;charset=UTF-8")).body(pdf.html(id).getBytes(StandardCharsets.UTF_8));
    }
}
