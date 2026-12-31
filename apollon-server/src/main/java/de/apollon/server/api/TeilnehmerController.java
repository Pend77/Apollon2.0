package de.apollon.server.api;

import de.apollon.domain.meldung.Platzverteilung;
import de.apollon.domain.model.Geschlecht;
import de.apollon.server.teilnehmer.KlassenaufstiegService;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.MannschaftService;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.teilnehmer.TeilnehmerService;
import de.apollon.server.teilnehmer.TeilnehmerService.Angaben;
import de.apollon.server.turnier.Turnier;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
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
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Wizard 2 "Teilnehmer erfassen". */
@RestController
@RequestMapping("/api/turnier/{turnierId}")
class TeilnehmerController {

    private final TeilnehmerService service;
    private final MannschaftService mannschaftService;
    private final TeilnehmerRepository teilnehmer;
    private final MannschaftRepository mannschaften;

    TeilnehmerController(TeilnehmerService service, MannschaftService mannschaftService,
                         TeilnehmerRepository teilnehmer, MannschaftRepository mannschaften) {
        this.service = service;
        this.mannschaftService = mannschaftService;
        this.teilnehmer = teilnehmer;
        this.mannschaften = mannschaften;
    }

    record TeilnehmerZeile(long id, Integer startnummer, String vorname, String nachname, String verein,
                           Geschlecht geschlecht, LocalDate geburtsdatum, String passnummer, String bogen,
                           int klasseNummer, String klasse, int durchgang, String startplatz,
                           boolean abmeldungEinzel, boolean abmeldungMannschaft, String mannschaft, List<String> hinweise,
                           String auflage, List<AuflageWahl> auflagen,
                           de.apollon.domain.model.Altersklasse hoehergemeldet, List<KlassenWahl> hoehermeldungWahl, boolean gaststarter,
                           String nation, String flagge, de.apollon.domain.meldung.Weitermeldung.Wunsch weitermeldung,
                           Integer vorleistung, boolean unterLimit) {
    }

    /** Eine Altersklasse zur Auswahl: Wert für die Anfrage, Text für die Anzeige. */
    record KlassenWahl(de.apollon.domain.model.Altersklasse wert, String text) {
    }

    record HoehermeldungAnfrage(de.apollon.domain.model.Altersklasse altersklasse) {
    }

    record WeitermeldungAnfrage(de.apollon.domain.meldung.Weitermeldung.Wunsch weitermeldung) {
    }

    /** Eine wählbare Auflage: Wert für die Anfrage, Text für die Anzeige. */
    record AuflageWahl(de.apollon.domain.planung.Wettkampfvorgabe.Auflage wert, String text) {
    }

    /**
     * @param gemeldet  ohne Abmeldungen, zählt für die Plätze
     * @param plaetze   Plätze aus W1 (11 L1), null ohne Verteilung
     * @param voll      Plätze erreicht, nur eine Warnung (04 Nr. 64)
     * @param zuWenige  weniger Meldungen als die Mindestzahl (04 Nr. 63)
     * @param aufstiegHinweis bei zu wenigen Meldungen: warum es keinen Wechsel in die nächsthöhere Klasse gibt, null = es gibt ihn
     * @param gemischt  Frauen und Männer in einer Klasse, dann fragt die Anmeldung einer Mannschaft nach dem Geschlecht
     */
    record KlassenZaehler(int nummer, String name, long anzahl, long gemeldet, Integer plaetze, boolean voll,
                          boolean zuWenige, String aufstiegHinweis, boolean gemischt, String mannschaftsgruppe,
                          String mixedgruppe) {
    }

    record MannschaftZeile(long id, String name, String klasse, String verein, boolean automatisch,
                           List<Long> mitglieder, List<String> namen, String hinweis) {
    }

    record Liste(List<TeilnehmerZeile> teilnehmer, List<KlassenZaehler> klassen, long ohneStartplatz,
                 boolean mannschaftenAktiv, String mannschaftsregel, List<MannschaftZeile> mannschaften,
                 int durchgaenge, boolean meisterschaft, int sportjahr, boolean international, boolean weitermeldungFragen,
                 Integer plaetzeGesamt, long gemeldetGesamt, Integer mindestzahl, Mixed mixed,
                 boolean nurMannschaften, List<String> ohneMannschaft, Mixed fuenfer,
                 List<BogenWahl> boegen, String mannschaftsregelText, boolean jeBogenEiner) {
    }

    /** Bogen zur Auswahl in W2, je Regelwerk andere (DSB Recurve, DFBV Freestyle Unlimited). */
    record BogenWahl(String wert, String text) {
    }

    /** @param moeglich Mixed-Finale gibt es nur im Freien mit Finale und Mannschaften (SpO 6.5.3.3) */
    record Mixed(boolean moeglich, List<MannschaftZeile> teams) {
    }

    record AenderAnfrage(String vorname, String nachname, String verein, String bogen, Geschlecht geschlecht,
                         LocalDate geburtsdatum, String passnummer, Integer klasseNummer, Integer durchgang,
                         Boolean abmeldungEinzel, Boolean abmeldungMannschaft,
                         de.apollon.domain.planung.Wettkampfvorgabe.Auflage auflage, Boolean gaststarter, String nation,
                         de.apollon.domain.meldung.Weitermeldung.Wunsch weitermeldung, Integer vorleistung, boolean vorleistungLeeren) {
    }

    record MannschaftAnfrage(String name, List<Long> teilnehmer) {
    }

    /** @param schuetzen Name, Geburtsdatum, Passnummer, bei gemischten Klassen auch das Geschlecht */
    record MannschaftsMeldung(String name, String verein, Integer klasseNummer, Integer startgruppe, List<Angaben> schuetzen) {
    }

    @GetMapping("/teilnehmer")
    @Transactional(readOnly = true)
    Liste liste(@PathVariable long turnierId) {
        Turnier t = service.turnier(turnierId);
        List<Mannschaft> ms = mannschaften.alleImTurnier(turnierId);
        Map<Long, String> mannschaftVon = new HashMap<>();
        ms.forEach(m -> m.getMitglieder().forEach(tn -> mannschaftVon.merge(tn.getId(), m.getName(), (a, b) -> a + ", " + b)));
        List<Teilnehmer> alle = teilnehmer.alleImTurnier(turnierId);
        List<TeilnehmerZeile> zeilen = alle.stream().map(tn -> zeile(tn, mannschaftVon.get(tn.getId()))).toList();
        List<KlassenZaehler> klassen = t.getKlassen().stream().map(k -> {
            List<Teilnehmer> in = alle.stream().filter(tn -> tn.getKlasse().getId().equals(k.getId())).toList();
            long gemeldet = in.stream().filter(tn -> !tn.isAbmeldungEinzel()).count();
            Integer plaetze = t.isPlaetzeJeKlasse() ? k.getPlaetze() : null;
            boolean zuWenige = Platzverteilung.zuWenige(t.getMindestzahlKlasse(), (int) gemeldet);
            return new KlassenZaehler(k.getNummer(), k.getName(), in.size(), gemeldet, plaetze,
                    Platzverteilung.voll(plaetze, (int) gemeldet), zuWenige,
                    zuWenige ? KlassenaufstiegService.hinweis(t, k) : null,
                    k.getGeschlecht() == Geschlecht.GEMISCHT,
                    t.mannschaftsgruppe(k), k.getBogenklasse() + "|" + k.getAltersgruppe());
        }).toList();
        long ohne = alle.stream().filter(tn -> tn.startplatz() == null && !tn.isAbmeldungEinzel()).count();
        List<MannschaftZeile> mz = ms.stream().map(TeilnehmerController::mannschaftZeile).toList();
        return new Liste(zeilen, klassen, ohne, t.isMannschaften(), t.getMannschaftsregel(), mz,
                t.getDurchgaenge(), t.isMeisterschaft(), t.getSportjahr(), t.isInternational(),
                TeilnehmerService.weitermeldungFragen(t), t.plaetzeGesamt(),
                alle.stream().filter(tn -> !tn.isAbmeldungEinzel()).count(), t.getMindestzahlKlasse(),
                new Mixed(de.apollon.server.ergebnis.Teamauswertung.aktiv(t),
                        mannschaften.mixedImTurnier(turnierId).stream().map(TeilnehmerController::mannschaftZeile).toList()),
                t.isNurMannschaften(), service.ohneMannschaft(t).stream().map(Teilnehmer::anzeigename).toList(),
                // Mixed Mannschaft des DFBV zu fünft (14 M19)
                new Mixed(MannschaftService.fuenferMoeglich(t),
                        mannschaften.fuenferImTurnier(turnierId).stream().map(TeilnehmerController::mannschaftZeile).toList()),
                boegen(t), mannschaftsregelText(t), !t.regeln().pruefeMannschaft(t.runde(), List.of()).isEmpty());
    }

    /** Wie sich eine Mannschaft hier zusammensetzt, streng nach dem Regelwerk. Null bei der freien Regel. */
    private static String mannschaftsregelText(Turnier t) {
        if (!t.isMannschaften() || !t.mannschaftsregel().gleicheKlasse()) return null;
        String text = t.mannschaftsregel().minSchuetzen() + " Schützen aus demselben Verein, alle zählen. "
                + t.regeln().mannschaftsgruppeFehler(t.runde());
        List<String> boegen = t.regeln().pruefeMannschaft(t.runde(), List.of());
        return boegen.isEmpty() ? text : text + " " + boegen.get(0);
    }

    /** Bögen, für die das Turnier eine Klasse anbietet, in der Reihenfolge des Regelwerks. */
    private static List<BogenWahl> boegen(Turnier t) {
        java.util.Set<String> angeboten = t.getKlassen().stream().map(k -> k.getBogenklasse()).collect(java.util.stream.Collectors.toSet());
        return t.regeln().bogenklassen(t.runde()).stream().filter(b -> angeboten.contains(b.schluessel()))
                .map(b -> new BogenWahl(b.schluessel(), b.name())).toList();
    }

    @GetMapping("/klassenvorschlag")
    @Transactional(readOnly = true)
    TeilnehmerService.Klassenvorschlag klassenvorschlag(@PathVariable long turnierId, @RequestParam String bogen,
                                                       @RequestParam Geschlecht geschlecht,
                                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate geburtsdatum) {
        return service.klassenvorschlag(turnierId, bogen, geschlecht, geburtsdatum);
    }

    @PostMapping("/teilnehmer")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    TeilnehmerZeile anlegen(@PathVariable long turnierId, @RequestBody Angaben a,
                            @RequestParam(defaultValue = "false") boolean trotzDublette) {
        return zeile(service.anlegen(turnierId, a, trotzDublette), null);
    }

    @PutMapping("/teilnehmer/{id}")
    @Transactional
    TeilnehmerZeile aendern(@PathVariable long turnierId, @PathVariable long id, @RequestBody AenderAnfrage a) {
        Teilnehmer tn = service.aendern(turnierId, id, new Angaben(a.vorname(), a.nachname(), a.verein(), a.bogen(),
                a.geschlecht(), a.geburtsdatum(), a.passnummer(), a.klasseNummer(), a.durchgang(), null, a.auflage(), a.nation()),
                a.abmeldungEinzel(), a.abmeldungMannschaft(), a.gaststarter(), a.weitermeldung(), a.vorleistung(), a.vorleistungLeeren());
        return zeile(tn, null);
    }

    /** "Ist der Schütze für dieses Sportjahr höher gemeldet?" (SpO 0.7.1.1) */
    @PutMapping("/teilnehmer/{id}/hoehermeldung")
    @Transactional
    TeilnehmerZeile hoehermeldung(@PathVariable long turnierId, @PathVariable long id, @RequestBody HoehermeldungAnfrage a) {
        service.hoehermeldungSetzen(turnierId, id, a.altersklasse());
        return zeile(service.laden(turnierId, id), null);
    }

    /** W8: „Möchte die Person bei Qualifikation weitergemeldet werden?“ (07 E1), mit Protokoll. */
    @PutMapping("/teilnehmer/{id}/weitermeldung")
    @Transactional
    TeilnehmerZeile weitermeldung(@PathVariable long turnierId, @PathVariable long id, @RequestBody WeitermeldungAnfrage a) {
        return zeile(service.weitermeldungSetzen(turnierId, id, a.weitermeldung()), null);
    }

    @DeleteMapping("/teilnehmer/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void loeschen(@PathVariable long turnierId, @PathVariable long id) {
        service.loeschen(turnierId, id);
    }

    @PostMapping(path = "/teilnehmer/import", consumes = "text/plain")
    List<TeilnehmerService.ImportZeile> importieren(@PathVariable long turnierId, @RequestBody String text,
                                                    @RequestParam(defaultValue = "true") boolean nurPruefen) {
        return service.importieren(turnierId, text, nurPruefen);
    }

    /**
     * CSV oder Excel (14 M5). Spalten von Hand als Parameter mit dem Schlüssel der Spalte und ihrem Index
     * (z. B. {@code nachname=3}), ohne Angabe werden sie an der Kopfzeile erkannt.
     */
    @PostMapping("/teilnehmer/import/datei")
    TeilnehmerService.DateiImport importierenDatei(@PathVariable long turnierId, @RequestParam("datei") MultipartFile datei,
                                                   @RequestParam(defaultValue = "true") boolean nurPruefen,
                                                   @RequestParam(defaultValue = "false") boolean zweistellig,
                                                   @RequestParam Map<String, String> parameter) throws IOException {
        Map<String, Integer> spalten = new HashMap<>();
        for (String s : TeilnehmerService.importSpalten()) {
            String w = parameter.get(s);
            if (w != null && w.matches("\\d{1,4}")) spalten.put(s, Integer.parseInt(w));
        }
        return service.importieren(turnierId, datei.getBytes(), datei.getOriginalFilename(), spalten, zweistellig, nurPruefen);
    }

    /** Leere Meldeliste für Vereine (14 M5). */
    @GetMapping("/meldeliste.xlsx")
    ResponseEntity<byte[]> meldeliste(@PathVariable long turnierId) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("Meldeliste.xlsx").build().toString())
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(service.meldeliste(turnierId));
    }

    @PostMapping("/mannschaften")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Map<String, Object> mannschaftAnlegen(@PathVariable long turnierId, @RequestBody MannschaftAnfrage a) {
        Mannschaft m = mannschaftService.anlegen(turnierId, a.name(), a.teilnehmer());
        return Map.of("id", m.getId(), "name", m.getName());
    }

    @DeleteMapping("/mannschaften/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void mannschaftLoeschen(@PathVariable long turnierId, @PathVariable long id) {
        mannschaftService.loeschen(turnierId, id);
    }

    /** Mixed-Team von Hand (07 H1), ohne Namen schlägt Apollon einen vor. */
    @PostMapping("/mannschaften/mixed")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    MannschaftZeile mixedAnlegen(@PathVariable long turnierId, @RequestBody MannschaftAnfrage a) {
        return mannschaftZeile(mannschaftService.mixedAnlegen(turnierId, a.name(), a.teilnehmer()));
    }

    /** Mixed Mannschaft des DFBV aus 5 Schützen verschiedener Klassen (14 M19). */
    @PostMapping("/mannschaften/fuenfer")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    MannschaftZeile fuenferAnlegen(@PathVariable long turnierId, @RequestBody MannschaftAnfrage a) {
        return mannschaftZeile(mannschaftService.fuenferAnlegen(turnierId, a.name(), a.teilnehmer()));
    }

    /** Mannschaft mit neuen Schützen in einem Schritt (07 H2). */
    @PostMapping("/mannschaften/anmelden")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    MannschaftZeile anmelden(@PathVariable long turnierId, @RequestBody MannschaftsMeldung a,
                             @RequestParam(defaultValue = "false") boolean trotzDublette) {
        return mannschaftZeile(mannschaftService.anmelden(turnierId, a.name(), a.verein(), a.klasseNummer(), a.startgruppe(),
                a.schuetzen(), trotzDublette));
    }

    private static MannschaftZeile mannschaftZeile(Mannschaft m) {
        return new MannschaftZeile(m.getId(), m.getName(), m.klassenname(), m.vereinsname(), m.isAutomatisch(),
                m.getMitglieder().stream().map(Teilnehmer::getId).toList(),
                m.getMitglieder().stream().sorted(Comparator.comparing(Teilnehmer::anzeigename)).map(Teilnehmer::anzeigename).toList(), m.hinweis());
    }

    private TeilnehmerZeile zeile(Teilnehmer tn, String mannschaft) {
        var s = tn.getSchuetze();
        return new TeilnehmerZeile(tn.getId(), tn.getStartnummer(),
                // W2 zeigt den Stamm, denn hier wird er geändert. Von Gelöschten gibt es nur noch den Stand im Turnier (14 M4)
                s.getVorname(), s.getNachname(), s.isGeloescht() ? tn.vereinsname() : s.vereinsname(),
                s.getGeschlecht(), s.getGeburtsdatum(), s.getPassnummer(), tn.getKlasse().getBogenklasse(),
                tn.getKlasse().getNummer(), tn.getKlasse().getName(), tn.getDurchgang(),
                tn.startplatz() == null ? null : tn.startplatz().toString(),
                tn.isAbmeldungEinzel(), tn.isAbmeldungMannschaft(), mannschaft, service.hinweise(tn),
                de.apollon.server.teilnehmer.Auflagen.kurz(tn),
                de.apollon.server.teilnehmer.Auflagen.wahl(tn).stream().map(a -> new AuflageWahl(a, a.kurz())).toList(),
                service.hoehermeldung(s, tn.getTurnier()),
                TeilnehmerService.hoehermeldungWahl(s, tn.getTurnier()).stream()
                        .map(a -> new KlassenWahl(a, a.bezeichnung(s.getGeschlecht()))).toList(), tn.isGaststarter(), s.getNation(),
                de.apollon.domain.model.Nationen.flagge(s.getNation()), tn.getWeitermeldung(), tn.getVorleistung(),
                tn.isUnterLimit());
    }
}
