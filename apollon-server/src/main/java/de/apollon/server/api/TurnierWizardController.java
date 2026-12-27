package de.apollon.server.api;

import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.mannschaft.Klassengruppen;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.meldung.Platzverteilung;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.regelwerk.Wettkampfklasse;
import de.apollon.domain.regelwerk.dsb.DsbRegelwerk;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Wizard 1 "Turnier anlegen" (docs/02_Wizards.md).
 * Die Oberfläche sammelt alle 8 Schritte und speichert erst in Schritt 8 mit einem Aufruf.
 * Die Vorschläge liefert der Server, damit die Regeln nur im Fachkern stehen.
 */
@RestController
@RequestMapping("/api/wizard/turnier")
class TurnierWizardController {

    private final TurnierRepository turniere;
    private final de.apollon.server.rekord.RekordpruefungService rekordpruefung;
    private final de.apollon.server.vorlage.VorlageService vorlagen;
    private final de.apollon.server.logo.LogoService logos;

    TurnierWizardController(TurnierRepository turniere, de.apollon.server.rekord.RekordpruefungService rekordpruefung,
                            de.apollon.server.vorlage.VorlageService vorlagen,
                            de.apollon.server.logo.LogoService logos) {
        this.logos = logos;
        this.vorlagen = vorlagen;
        this.rekordpruefung = rekordpruefung;
        this.turniere = turniere;
    }

    record TypVorschlag(Turniertyp typ, String bezeichnung, int standardDistanzen, int maxDistanzen,
                        int pfeileProDistanz, int maxScheiben, String zaehler1, String zaehler2,
                        boolean finaleMoeglich, int maxDurchgaenge, Regelwerk regelwerk, String runde,
                        String hinweis, String entfernungEinheit, boolean parcours,
                        List<SchiessleitungWahl> schiessleitung, String scheibenwort, boolean mannschaftsfinale) {
    }

    /** „Wo steht die Schießleitung?“ (09 K6). Leer, wenn W1 nicht fragt (Feld, Wald, 3D). */
    record SchiessleitungWahl(de.apollon.domain.planung.Schiessleitung wert, String text, boolean vorgeschlagen) {
    }

    static List<SchiessleitungWahl> schiessleitung(Runde r) {
        var vorschlag = de.apollon.domain.planung.Schiessleitung.vorschlag(r);
        return de.apollon.domain.planung.Schiessleitung.wahl(r).stream()
                .map(s -> new SchiessleitungWahl(s, s.bezeichnung(), s == vorschlag)).toList();
    }

    /** Schritt 1: ein Regelwerk zur Auswahl (07 Aufgabe B7). */
    record RegelwerkWahl(Regelwerk schluessel, String bezeichnung, String beschreibung, boolean vorgeschlagen) {
    }

    /**
     * Eine Klasse des Katalogs. bogenart und altersklasse sind dieselben Schlüssel wie bogenklasse und altersgruppe,
     * für ältere Aufrufer.
     *
     * @param altersgruppeBezeichnung Name der Altersgruppe für beide Geschlechter, z. B. "Damen und Herren"
     * @param hinweis                 Hinweis des Regelwerks zu dieser Bogenklasse in der Runde oder null
     * @param finalgroesse            Vorauswahl der Finalgröße, 0 heißt kein Finale (11 L2)
     */
    record KlassenVorschlag(String bogenklasse, String altersgruppe, String bogenart, String bogenartBezeichnung,
                            String altersklasse, Geschlecht geschlecht, String bezeichnung, String spoZiffer,
                            String altersgruppeBezeichnung, String hinweis, int finalgroesse) {
    }

    /** @param hinweise Hinweise des Regelwerks zu Bogenklassen der Runde, z. B. WA Langbogen im Feld nur Freizeitrunde */
    record KlassenAuswahl(List<KlassenVorschlag> klassen, List<Integer> finalgroessen, int finalgroesseVorschlag,
                          List<String> hinweise) {
        KlassenAuswahl(List<KlassenVorschlag> klassen, List<Integer> finalgroessen, int finalgroesseVorschlag) {
            this(klassen, finalgroessen, finalgroesseVorschlag, List.of());
        }
    }

    record RegelVorschlag(String schluessel, String bezeichnung, int minSchuetzen, int maxSchuetzen, int gewertet,
                          boolean vorgeschlagen) {
    }

    record MeisterschaftsVorschlag(boolean vorhanden, String ausTurnier, BigDecimal startgeld, Integer qualiRinge,
                                   Integer qualiAnzahl, String einladung, String bankverbindung, String startkarte,
                                   BigDecimal startgeldMannschaft) {
    }

    /** Eine gewählte Klasse über die Schlüssel des Katalogs. Ältere Aufrufer schicken bogenart und altersklasse. */
    record KlassenAngabe(String bogenklasse, String altersgruppe, String bogenart, String altersklasse,
                         @NotNull Geschlecht geschlecht, Integer finalgroesse, Integer durchgang, Integer plaetze,
                         String mannschaftIn) {
        Klassenkennung kennung() {
            String b = bogenklasse != null ? bogenklasse : bogenart;
            String a = altersgruppe != null ? altersgruppe : altersklasse;
            if (b == null || a == null) throw new IllegalArgumentException("Welche Klasse ist gemeint?");
            return new Klassenkennung(b, a, geschlecht);
        }
    }

    /** Tag und Uhrzeit eines Durchgangs, beides freiwillig. */
    record TerminAngabe(LocalDate datum, java.time.LocalTime uhrzeit) {
    }

    record Meisterschaftsdaten(BigDecimal startgeld, Integer qualiRinge, Integer qualiAnzahl,
                               String einladung, String bankverbindung, String startkarte,
                               BigDecimal startgeldMannschaft) {
    }

    record AnlageAnfrage(@NotBlank(message = "Wie soll das Turnier heißen?") String name,
                         @NotNull(message = "Welche Turnierart wird geschossen?") Turniertyp typ,
                         Regelwerk regelwerk, String runde,
                         @NotNull(message = "An welchem Tag findet das Turnier statt?") LocalDate datum,
                         String ort, String veranstalter, Integer durchgaenge, Integer distanzen,
                         List<LocalDateTime> startzeiten, List<TerminAngabe> termine,
                         boolean meisterschaft, boolean finale, boolean rekorde, Boolean mannschaften,
                         List<@Valid KlassenAngabe> klassen,
                         String mannschaftsregel, boolean vereinsmannschaften,
                         Meisterschaftsdaten meisterschaftsdaten, Boolean folgendesSportjahr,
                         Ebene ebene, Boolean international, de.apollon.domain.planung.Schiessleitung schiessleitung,
                         List<de.apollon.server.rekord.RekordpruefungService.Angabe> rekordebenen,
                         de.apollon.server.vorlage.Turniervorlage vorlage, Long vorjahr,
                         Integer scheiben, Integer schuetzenJeScheibe, Boolean plaetzeJeKlasse, Integer mindestzahlKlasse,
                         boolean nurMannschaften, Long logo) {
    }

    /** @param begruendung warum das folgende Sportjahr hier erlaubt ist, für Schritt 4 */
    record SportjahrVorschlag(int sportjahr, boolean folgendesSportjahr, int folgendes, String begruendung) {
    }

    /** Schritt 1: die Regelwerke, DSB vorgeschlagen (07 Aufgabe B7). */
    @GetMapping("/regelwerke")
    List<RegelwerkWahl> regelwerke() {
        return Arrays.stream(Regelwerk.values()).filter(Regelwerk::verfuegbar)
                .map(r -> new RegelwerkWahl(r, r.bezeichnung(), r.beschreibung(), r == Regelwerk.DSB)).toList();
    }

    /** Schritt 1: Kacheln für die Runden des Regelwerks, ohne Angabe die des DSB. */
    @GetMapping("/typen")
    List<TypVorschlag> typen(@RequestParam(required = false) Regelwerk regelwerk) {
        Regelwerk rw = regelwerk == null ? Regelwerk.DSB : regelwerk;
        var regeln = rw.definition();
        return regeln.runden().stream().map(r -> new TypVorschlag(r.grundform(), r.name(),
                r.standardDistanzen(), r.maxDistanzen(), r.pfeileProDistanz(), r.maxScheiben(),
                regeln.gleichstand(r).bezeichnung(1), regeln.gleichstand(r).bezeichnung(2), r.finaleMoeglich(),
                Turniertyp.MAX_DURCHGAENGE, rw, r.schluessel(), r.hinweis(), r.einheit().kurz(), r.parcours(), schiessleitung(r),
                Turnier.scheibenwort(r), regeln.finale(r, de.apollon.domain.finale.Wettbewerb.MANNSCHAFT).isPresent())).toList();
    }

    record EbeneWahl(Ebene wert, String text) {
    }

    /** Schritt 4 bei Meisterschaft: "Auf welcher Ebene wird die Meisterschaft geschossen?" */
    @GetMapping("/ebenen")
    List<EbeneWahl> ebenen() {
        return Arrays.stream(Ebene.values()).map(e -> new EbeneWahl(e, e.bezeichnung())).toList();
    }

    /**
     * Schritt 4: "Gelten schon die Klassen des folgenden Sportjahres?" Wann das erlaubt ist, sagt das Regelwerk
     * (DSB SpO 0.1.5: unterhalb der Landesmeisterschaft von Oktober bis Dezember, DBSV WKO 1.9, WA und IFAA nie).
     */
    @GetMapping("/vorschlag/sportjahr")
    SportjahrVorschlag sportjahrvorschlag(@RequestParam LocalDate datum, @RequestParam(required = false) Ebene ebene,
                                          @RequestParam(required = false) Regelwerk regelwerk,
                                          @RequestParam(required = false) String runde) {
        Regelwerk rw = regelwerk == null ? Regelwerk.DSB : regelwerk;
        var regeln = rw.definition();
        Runde r = runde == null || runde.isBlank() ? (rw == Regelwerk.DSB ? null : regeln.runden().get(0)) : regeln.runde(runde);
        int sj = regeln.sportjahr(datum, false);
        String begruendung = switch (rw) {
            case DSB -> "Das Sportjahr ist das Kalenderjahr. Meisterschaften unterhalb der Landesmeisterschaft dürfen ab "
                    + "Oktober schon für das nächste Jahr geschossen werden (SpO 0.1.5). Dann zählt das Alter im nächsten Jahr.";
            case DBSV -> "Vorgeschaltete Meisterschaften schießen in der Halle ab Oktober, im Gelände nach der letzten "
                    + "Deutschen Meisterschaft schon im neuen Sportjahr (WKO 1.9). Dann zählt das Alter im nächsten Jahr.";
            default -> null;
        };
        return new SportjahrVorschlag(sj, regeln.folgendesSportjahrVorschlagen(r, ebene, datum), sj + 1, begruendung);
    }

    /** Schritt 5: alle Klassen nach SpO vorausgewählt. Bei Meisterschaften ohne Schüler C. */
    @GetMapping("/klassen/{typ}")
    List<KlassenVorschlag> klassen(@PathVariable Turniertyp typ,
                                   @RequestParam(defaultValue = "false") boolean meisterschaft) {
        var dsb = Regelwerk.DSB.definition();
        Runde r = DsbRegelwerk.runde(typ);
        return dsb.katalog(r, meisterschaft ? Ebene.VEREIN : null).stream().map(k -> vorschlag(dsb, r, k)).toList();
    }

    /**
     * Schritt 5 mit erlaubten Finalgrößen. Mit Regelwerk und Runde deren Katalog und Finalgrößen (07 Aufgabe B7),
     * sonst der DSB nach Turnierart.
     */
    @GetMapping("/klassenauswahl/{typ}")
    KlassenAuswahl klassenauswahl(@PathVariable Turniertyp typ,
                                  @RequestParam(defaultValue = "false") boolean meisterschaft,
                                  @RequestParam(required = false) Regelwerk regelwerk,
                                  @RequestParam(required = false) String runde,
                                  @RequestParam(required = false) Ebene ebene) {
        if (regelwerk == null && (runde == null || runde.isBlank())) {
            return new KlassenAuswahl(klassen(typ, meisterschaft), Finaltabelle.GROESSEN, Finaltabelle.GROESSE_VORSCHLAG);
        }
        Regelwerk rw = regelwerk == null ? Regelwerk.DSB : regelwerk;
        var regeln = rw.definition();
        Runde r = runde == null || runde.isBlank() ? runde(rw, typ) : regeln.runde(runde);
        Ebene e = meisterschaft ? (ebene == null ? Ebene.VEREIN : ebene) : null;
        var finale = regeln.finale(r, de.apollon.domain.finale.Wettbewerb.EINZEL);
        return new KlassenAuswahl(regeln.katalog(r, e).stream().map(k -> vorschlag(regeln, r, k)).toList(),
                finale.map(de.apollon.domain.regelwerk.Finalregel::groessen).orElse(Finaltabelle.GROESSEN),
                finale.map(de.apollon.domain.regelwerk.Finalregel::vorschlag).orElse(Finaltabelle.GROESSE_VORSCHLAG),
                regeln.bogenklassen(r).stream().map(b -> regeln.hinweis(r, b.schluessel())).filter(java.util.Objects::nonNull).toList());
    }

    /**
     * Eine Klasse für die Platzrechnung.
     *
     * @param schluessel  frei gewählte Kennung der Oberfläche, kommt in der Antwort zurück
     * @param gewicht     Anteil für den Vorschlag, z. B. Meldungen des Vorjahres
     * @param startgruppe feste Startgruppe oder null
     * @param plaetze     eingetragene Plätze, für den Stand
     */
    record PlatzKlasse(String schluessel, Integer gewicht, Integer startgruppe, Integer plaetze) {
    }

    record PlatzAnfrage(Integer scheiben, Integer schuetzenJeScheibe, Integer durchgaenge, List<PlatzKlasse> klassen) {
    }

    /**
     * @param gesamt    Plätze im Turnier, null ohne Scheiben
     * @param verteilt  Summe der eingetragenen Plätze
     * @param zuViel    mehr verteilt als vorhanden, nur eine Warnung
     * @param vorschlag Plätze je Klasse nach Gewicht, leer wenn kein Gewicht da ist
     */
    record PlatzAntwort(Integer gesamt, List<Integer> jeStartgruppe, int verteilt, boolean zuViel,
                        Map<String, Integer> vorschlag) {
    }

    /** Schritt 3 und 5: Plätze aus Scheiben und Startgruppen und ihr Vorschlag je Klasse (11 L1). */
    @PostMapping("/plaetze")
    PlatzAntwort plaetze(@RequestBody PlatzAnfrage a) {
        List<PlatzKlasse> klassen = a.klassen() == null ? List.of() : a.klassen();
        List<Integer> je = a.scheiben() == null ? List.of() : Platzverteilung.plaetzeJeStartgruppe(a.scheiben(),
                a.durchgaenge() == null ? 1 : a.durchgaenge(),
                a.schuetzenJeScheibe() == null ? Platzverteilung.SCHUETZEN_JE_SCHEIBE : a.schuetzenJeScheibe());
        Integer gesamt = je.isEmpty() ? null : Platzverteilung.summe(je);
        Map<String, Integer> eingetragen = new java.util.LinkedHashMap<>();
        klassen.forEach(k -> eingetragen.put(k.schluessel(), k.plaetze()));
        var stand = Platzverteilung.stand(gesamt == null ? 0 : gesamt, eingetragen);
        Map<String, Integer> vorschlag = gesamt == null ? Map.of() : Platzverteilung.vorschlag(klassen.stream()
                .map(k -> new Platzverteilung.Klasse<>(k.schluessel(), k.gewicht() == null ? 0 : Math.max(0, k.gewicht()),
                        k.startgruppe())).toList(), je);
        if (vorschlag.values().stream().allMatch(v -> v == 0)) vorschlag = Map.of();
        return new PlatzAntwort(gesamt, je, stand.verteilt(), gesamt != null && stand.zuViel(), vorschlag);
    }

    /** Schritt 6: die wählbaren Mannschaftsregeln, vorgeschlagen ist die des Regelwerks. */
    @GetMapping("/mannschaftsregeln")
    List<RegelVorschlag> mannschaftsregeln(@RequestParam(defaultValue = "false") boolean meisterschaft,
                                           @RequestParam(required = false) Regelwerk regelwerk,
                                           @RequestParam(required = false) String runde) {
        Regelwerk rw = regelwerk == null ? Regelwerk.DSB : regelwerk;
        var regeln = rw.definition();
        Runde r = runde == null || runde.isBlank() ? regeln.runden().get(0) : regeln.runde(runde);
        String vorschlag = Mannschaftsregel.schluessel(regeln.mannschaft(r, meisterschaft));
        return Mannschaftsregel.ALLE.entrySet().stream().map(e -> {
            Mannschaftsregel m = regeln.mannschaftsregel(r, e.getValue());
            return new RegelVorschlag(e.getKey(), m.bezeichnung(), m.minSchuetzen(), m.maxSchuetzen(), m.gewertet(), e.getKey().equals(vorschlag));
        }).toList();
    }

    record GruppenAnfrage(Regelwerk regelwerk, String runde, boolean meisterschaft, String mannschaftsregel, List<KlassenAngabe> klassen) {
    }

    /** @param wahl Klassen, in deren Mannschaft diese schießen darf, die eigene zuerst */
    record GruppenKlasse(String bogenklasse, String altersgruppe, Geschlecht geschlecht, String name, String mannschaftIn,
                         List<GruppenWahl> wahl, String hinweis) {
    }

    record GruppenWahl(String schluessel, String name) {
    }

    /** Schritt 6: Welche Klassen schießen zusammen in einer Mannschaft (14 M11)? Leer, wenn das Regelwerk es festlegt. */
    @PostMapping("/mannschaftsgruppen")
    List<GruppenKlasse> mannschaftsgruppen(@RequestBody GruppenAnfrage a) {
        Regelwerk rw = a.regelwerk() == null ? Regelwerk.DSB : a.regelwerk();
        if (!Klassengruppen.waehlbar(rw) || a.klassen() == null) return List.of();
        var regeln = rw.definition();
        Runde r = a.runde() == null || a.runde().isBlank() ? regeln.runden().get(0) : regeln.runde(a.runde());
        boolean nachSpo = a.mannschaftsregel() == null || Mannschaftsregel.vonSchluessel(a.mannschaftsregel()).gleicheKlasse();
        List<Klassenkennung> alle = a.klassen().stream().map(KlassenAngabe::kennung).toList();
        Map<Klassenkennung, Klassenkennung> gewaehlt = new java.util.HashMap<>();
        a.klassen().forEach(k -> Klassengruppen.vonSchluessel(k.kennung().bogenklasse(), k.mannschaftIn())
                .ifPresent(z -> gewaehlt.put(k.kennung(), z)));
        var gruppen = Klassengruppen.ergaenze(rw, r, gewaehlt, alle, nachSpo, a.meisterschaft());
        return alle.stream().map(k -> {
            Klassenkennung ziel = gruppen.get(k);
            List<GruppenWahl> wahl = java.util.stream.Stream.concat(java.util.stream.Stream.of(k), alle.stream().filter(z -> !z.equals(k)
                            && Klassengruppen.pruefe(regeln, r, k, z, nachSpo, a.meisterschaft()).fehler() == null))
                    .map(z -> new GruppenWahl(Klassengruppen.schluessel(z), regeln.klasse(r, z).name())).toList();
            return new GruppenKlasse(k.bogenklasse(), k.altersgruppe(), k.geschlecht(), regeln.klasse(r, k).name(),
                    Klassengruppen.schluessel(ziel), wahl, Klassengruppen.pruefe(regeln, r, k, ziel, nachSpo, a.meisterschaft()).hinweis());
        }).toList();
    }

    /** Schritt 7: Werte aus der letzten Meisterschaft übernehmen. */
    @GetMapping("/vorschlag/meisterschaft")
    @Transactional(readOnly = true)
    MeisterschaftsVorschlag meisterschaftsvorschlag() {
        return turniere.findFirstByMeisterschaftTrueOrderByErstelltAmDesc().map(t -> {
            Klasse k = t.getKlassen().isEmpty() ? null : t.getKlassen().get(0);
            return new MeisterschaftsVorschlag(true, t.getName(), k == null ? null : k.getStartgeld(),
                    k == null ? null : k.getQualiRinge(), k == null ? null : k.getQualiAnzahl(),
                    t.getEinladungText(), t.getBankverbindung(), t.getStartkartenText(), t.getStartgeldMannschaft());
        }).orElse(new MeisterschaftsVorschlag(false, null, null, null, null, null, null, null, null));
    }

    /** Schritt 8: "Turnier anlegen". Was nicht angegeben ist, wird mit dem Vorschlag gefüllt. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    TurnierDaten anlegen(@Valid @RequestBody AnlageAnfrage a) {
        Regelwerk rw = regelwerk(a);
        Turnier t = new Turnier(a.name().trim(), rw, runde(rw, a), a.datum());
        t.setOrt(leerZuNull(a.ort()));
        t.setVeranstalter(leerZuNull(a.veranstalter()));
        t.setLogoId(logos.geprueft(a.logo()));
        t.setOptionen(a.meisterschaft(), a.finale(), a.rekorde(), a.mannschaften() == null || a.mannschaften());
        if (a.meisterschaft() && a.ebene() == null) {
            throw new IllegalArgumentException("Auf welcher Ebene wird die Meisterschaft geschossen?");
        }
        t.setEbene(a.meisterschaft() ? a.ebene() : null);
        t.setInternational(Boolean.TRUE.equals(a.international()));
        t.setSchiessleitung(de.apollon.domain.planung.Schiessleitung.fuer(t.runde(), a.schiessleitung()));
        // Standard aus. Den Vorschlag macht Schritt 4 über /vorschlag/sportjahr.
        boolean folgendes = Boolean.TRUE.equals(a.folgendesSportjahr());
        if (folgendes && !t.regeln().folgendesSportjahrErlaubt(t.runde(), t.getEbene(), a.datum())) {
            throw new IllegalArgumentException(rw == Regelwerk.DSB
                    ? "Klassen des folgenden Sportjahres sind nur bei Meisterschaften unterhalb "
                    + "der Landesmeisterschaft von Oktober bis Dezember erlaubt (SpO 0.1.5)."
                    : "Klassen des folgenden Sportjahres sind hier nach " + rw.bezeichnung() + " nicht erlaubt.");
        }
        t.setFolgendesSportjahr(folgendes);
        t.setAblauf(a.durchgaenge() == null ? 1 : a.durchgaenge(),
                a.distanzen() == null ? t.runde().standardDistanzen() : a.distanzen(), termine(a));

        var regeln = t.regeln();
        Map<Klassenkennung, Wettkampfklasse> erlaubt = regeln.katalog(t.runde(), null).stream()
                .collect(Collectors.toMap(Wettkampfklasse::kennung, w -> w));
        if (a.klassen() == null) {
            regeln.katalog(t.runde(), a.meisterschaft() ? t.getEbene() : null)
                    .forEach(k -> t.klasseHinzufuegen(k, a.finale() ? t.finalVorschlag(k.kennung()) : 0));
        } else {
            if (a.klassen().isEmpty()) throw new IllegalArgumentException("Bitte mindestens eine Klasse auswählen.");
            for (KlassenAngabe ka : a.klassen()) {
                Wettkampfklasse k = erlaubt.get(ka.kennung());
                if (k == null) {
                    throw new IllegalArgumentException("Die Klasse " + bezeichnung(regeln, ka.kennung()) + " gibt es bei "
                            + t.runde().name() + " nicht.");
                }
                t.klasseHinzufuegen(k, ka.finalgroesse() == null ? t.finalVorschlag(k.kennung()) : ka.finalgroesse(), ka.durchgang());
            }
        }
        // 11 L1: Scheiben für das ganze Turnier und Plätze je Klasse
        t.setPlatzplanung(a.scheiben(), a.schuetzenJeScheibe() == null ? Platzverteilung.SCHUETZEN_JE_SCHEIBE : a.schuetzenJeScheibe(),
                Boolean.TRUE.equals(a.plaetzeJeKlasse()), a.mindestzahlKlasse());
        if (t.isPlaetzeJeKlasse() && a.klassen() != null) {
            for (KlassenAngabe ka : a.klassen()) t.klasse(ka.kennung()).ifPresent(k -> k.setPlaetze(ka.plaetze()));
        }

        t.setMannschaftsbildung(a.mannschaftsregel(), a.vereinsmannschaften());
        t.setNurMannschaften(a.nurMannschaften());
        if (a.klassen() != null) {
            Map<Klassenkennung, String> in = new java.util.HashMap<>();
            a.klassen().forEach(k -> in.put(k.kennung(), k.mannschaftIn()));
            t.setMannschaftsgruppen(in);
        }
        Meisterschaftsdaten m = a.meisterschaftsdaten();
        if (m != null) {
            t.setMeisterschaftsdaten(m.startgeld(), m.qualiRinge(), m.qualiAnzahl(),
                    leerZuNull(m.einladung()), leerZuNull(m.bankverbindung()), leerZuNull(m.startkarte()));
            t.setStartgeldMannschaft(m.startgeldMannschaft());
        }
        // 07 G1: was W1 nicht fragt, kommt aus der Vorlage. Das Vorjahr merkt sich das Turnier für W2.
        vorlagen.anwenden(t, a.vorlage(), a.vorjahr());
        t.setWizardSchritt(8);
        Turnier gespeichert = turniere.save(t);
        // 07 F2: Welche Rekorde zählen hier? Ohne Angabe bei eingeschalteten Rekorden fragt der Server nach.
        rekordpruefung.speichern(gespeichert, a.rekordebenen());
        vorlagen.ausschreibungAnwenden(gespeichert, a.vorlage());
        return TurnierDaten.von(gespeichert);
    }

    @GetMapping("/liste")
    @Transactional(readOnly = true)
    List<TurnierDaten> liste() {
        return turniere.findAllByOrderByDatumDesc().stream().map(TurnierDaten::von).toList();
    }

    static KlassenVorschlag vorschlag(Regelwerksdefinition regeln, Runde runde, Wettkampfklasse w) {
        Klassenkennung k = w.kennung();
        var a = regeln.altersgruppe(k.altersgruppe());
        String alter = a.nameM().equals(a.nameW()) ? a.nameM() : a.nameW() + " und " + a.nameM();
        return new KlassenVorschlag(k.bogenklasse(), k.altersgruppe(), k.bogenklasse(),
                regeln.bogenklasse(k.bogenklasse()).name(), k.altersgruppe(), k.geschlecht(), w.name(), w.nummer(),
                alter, regeln.hinweis(runde, k.bogenklasse()), regeln.finalgroesseVorschlag(runde, k));
    }

    /** Erste Runde des Regelwerks mit dieser Turnierart als Grundform, beim DSB die passende. */
    private static Runde runde(Regelwerk rw, Turniertyp typ) {
        if (rw == Regelwerk.DSB) return DsbRegelwerk.runde(typ);
        return rw.definition().runden().stream().filter(r -> r.grundform() == typ).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Welche Runde wird geschossen?"));
    }

    /** Regelwerk der Anfrage, ohne Angabe DSB. */
    private static Regelwerk regelwerk(AnlageAnfrage a) {
        Regelwerk rw = a.regelwerk() == null ? Regelwerk.DSB : a.regelwerk();
        if (!rw.verfuegbar()) {
            throw new IllegalArgumentException("Das Regelwerk " + rw.bezeichnung() + " ist noch nicht verfügbar.");
        }
        return rw;
    }

    /** Runde der Anfrage. Ohne Angabe die erste Runde des Regelwerks mit dem Turniertyp als Grundform. */
    private static Runde runde(Regelwerk rw, AnlageAnfrage a) {
        var regeln = rw.definition();
        if (a.runde() == null || a.runde().isBlank()) {
            return runde(rw, a.typ());
        }
        return regeln.runden().stream().filter(r -> r.schluessel().equals(a.runde())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Die Runde " + a.runde() + " gibt es bei "
                        + rw.bezeichnung() + " nicht."));
    }

    /** Lesbarer Name einer Kennung für Fehlermeldungen, auch bei unbekannten Schlüsseln. */
    private static String bezeichnung(Regelwerksdefinition regeln, Klassenkennung k) {
        String bogen = regeln.bogenklassen().stream().filter(b -> b.schluessel().equals(k.bogenklasse()))
                .map(b -> b.name()).findFirst().orElse(k.bogenklasse());
        String alter = regeln.altersgruppen().stream().filter(g -> g.schluessel().equals(k.altersgruppe()))
                .map(g -> g.name(k.geschlecht())).findFirst().orElse(k.altersgruppe());
        return alter + " " + bogen;
    }

    /** Termine aus der Anfrage. Ältere Aufrufer schicken nur Startzeiten. */
    private static List<Turnier.Termin> termine(AnlageAnfrage a) {
        if (a.termine() != null) {
            return a.termine().stream().map(x -> x == null ? null : new Turnier.Termin(x.datum(), x.uhrzeit())).toList();
        }
        if (a.startzeiten() == null) return List.of();
        return a.startzeiten().stream().map(z -> z == null ? null : new Turnier.Termin(z.toLocalDate(), z.toLocalTime())).toList();
    }

    private static String leerZuNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
