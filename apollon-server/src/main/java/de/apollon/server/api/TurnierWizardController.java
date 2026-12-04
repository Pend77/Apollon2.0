package de.apollon.server.api;

import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.mannschaft.Mannschaftsregel;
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

    TurnierWizardController(TurnierRepository turniere) {
        this.turniere = turniere;
    }

    record TypVorschlag(Turniertyp typ, String bezeichnung, int standardDistanzen, int maxDistanzen,
                        int pfeileProDistanz, int maxScheiben, String zaehler1, String zaehler2,
                        boolean finaleMoeglich, int maxDurchgaenge) {
    }

    /**
     * Eine Klasse des Katalogs. bogenart und altersklasse sind dieselben Schlüssel wie bogenklasse und altersgruppe.
     * Sie bleiben, bis W1 umgestellt ist (07 Aufgabe B7).
     */
    record KlassenVorschlag(String bogenklasse, String altersgruppe, String bogenart, String bogenartBezeichnung,
                            String altersklasse, Geschlecht geschlecht, String bezeichnung, String spoZiffer) {
    }

    record KlassenAuswahl(List<KlassenVorschlag> klassen, List<Integer> finalgroessen, int finalgroesseVorschlag) {
    }

    record RegelVorschlag(String schluessel, String bezeichnung, int minSchuetzen, int maxSchuetzen, int gewertet,
                          boolean vorgeschlagen) {
    }

    record MeisterschaftsVorschlag(boolean vorhanden, String ausTurnier, BigDecimal startgeld, Integer qualiRinge,
                                   Integer qualiAnzahl, String einladung, String bankverbindung, String startkarte) {
    }

    /** Eine gewählte Klasse über die Schlüssel des Katalogs. Ältere Aufrufer schicken bogenart und altersklasse. */
    record KlassenAngabe(String bogenklasse, String altersgruppe, String bogenart, String altersklasse,
                         @NotNull Geschlecht geschlecht, Integer finalgroesse, Integer durchgang) {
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
                               String einladung, String bankverbindung, String startkarte) {
    }

    record AnlageAnfrage(@NotBlank(message = "Wie soll das Turnier heißen?") String name,
                         @NotNull(message = "Welche Turnierart wird geschossen?") Turniertyp typ,
                         Regelwerk regelwerk, String runde,
                         @NotNull(message = "An welchem Tag findet das Turnier statt?") LocalDate datum,
                         String ort, String veranstalter, Integer durchgaenge, Integer distanzen,
                         List<LocalDateTime> startzeiten, List<TerminAngabe> termine,
                         boolean meisterschaft, boolean finale, boolean rekorde, Boolean mannschaften,
                         @Valid List<KlassenAngabe> klassen,
                         String mannschaftsregel, boolean vereinsmannschaften,
                         Meisterschaftsdaten meisterschaftsdaten, Boolean folgendesSportjahr,
                         Ebene ebene) {
    }

    record SportjahrVorschlag(int sportjahr, boolean folgendesSportjahr, int folgendes) {
    }

    /** Schritt 1: Kacheln für die Turnierart. */
    @GetMapping("/typen")
    List<TypVorschlag> typen() {
        var dsb = Regelwerk.DSB.definition();
        return dsb.runden().stream().map(r -> new TypVorschlag(r.grundform(), r.name(),
                r.standardDistanzen(), r.maxDistanzen(), r.pfeileProDistanz(), r.maxScheiben(),
                dsb.gleichstand(r).bezeichnung(1), dsb.gleichstand(r).bezeichnung(2), r.finaleMoeglich(),
                Turniertyp.MAX_DURCHGAENGE)).toList();
    }

    record EbeneWahl(Ebene wert, String text) {
    }

    /** Schritt 4 bei Meisterschaft: "Auf welcher Ebene wird die Meisterschaft geschossen?" */
    @GetMapping("/ebenen")
    List<EbeneWahl> ebenen() {
        return Arrays.stream(Ebene.values()).map(e -> new EbeneWahl(e, e.bezeichnung())).toList();
    }

    /**
     * Schritt 4: "Gelten schon die Klassen des folgenden Sportjahres?" SpO 0.1.5: Das Sportjahr ist das Kalenderjahr.
     * Vorgeschlagen wird das folgende nur unterhalb der Landesmeisterschaft von Oktober bis Dezember.
     */
    @GetMapping("/vorschlag/sportjahr")
    SportjahrVorschlag sportjahrvorschlag(@RequestParam LocalDate datum, @RequestParam(required = false) Ebene ebene) {
        var dsb = Regelwerk.DSB.definition();
        int sj = dsb.sportjahr(datum, false);
        return new SportjahrVorschlag(sj, dsb.folgendesSportjahrVorschlagen(null, ebene, datum), sj + 1);
    }

    /** Schritt 5: alle Klassen nach SpO vorausgewählt. Bei Meisterschaften ohne Schüler C. */
    @GetMapping("/klassen/{typ}")
    List<KlassenVorschlag> klassen(@PathVariable Turniertyp typ,
                                   @RequestParam(defaultValue = "false") boolean meisterschaft) {
        var dsb = Regelwerk.DSB.definition();
        Runde r = DsbRegelwerk.runde(typ);
        return dsb.katalog(r, meisterschaft ? Ebene.VEREIN : null).stream().map(k -> vorschlag(dsb, k)).toList();
    }

    /** Schritt 5 mit erlaubten Finalgrößen. */
    @GetMapping("/klassenauswahl/{typ}")
    KlassenAuswahl klassenauswahl(@PathVariable Turniertyp typ,
                                  @RequestParam(defaultValue = "false") boolean meisterschaft) {
        return new KlassenAuswahl(klassen(typ, meisterschaft), Finaltabelle.GROESSEN, Finaltabelle.GROESSE_VORSCHLAG);
    }

    /** Schritt 6: die wählbaren Mannschaftsregeln, eine davon vorgeschlagen. */
    @GetMapping("/mannschaftsregeln")
    List<RegelVorschlag> mannschaftsregeln(@RequestParam(defaultValue = "false") boolean meisterschaft) {
        String vorschlag = Mannschaftsregel.vorschlag(meisterschaft);
        return Mannschaftsregel.ALLE.entrySet().stream().map(e -> new RegelVorschlag(e.getKey(),
                e.getValue().bezeichnung(), e.getValue().minSchuetzen(), e.getValue().maxSchuetzen(),
                e.getValue().gewertet(), e.getKey().equals(vorschlag))).toList();
    }

    /** Schritt 7: Werte aus der letzten Meisterschaft übernehmen. */
    @GetMapping("/vorschlag/meisterschaft")
    @Transactional(readOnly = true)
    MeisterschaftsVorschlag meisterschaftsvorschlag() {
        return turniere.findFirstByMeisterschaftTrueOrderByErstelltAmDesc().map(t -> {
            Klasse k = t.getKlassen().isEmpty() ? null : t.getKlassen().get(0);
            return new MeisterschaftsVorschlag(true, t.getName(), k == null ? null : k.getStartgeld(),
                    k == null ? null : k.getQualiRinge(), k == null ? null : k.getQualiAnzahl(),
                    t.getEinladungText(), t.getBankverbindung(), t.getStartkartenText());
        }).orElse(new MeisterschaftsVorschlag(false, null, null, null, null, null, null, null));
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
        t.setOptionen(a.meisterschaft(), a.finale(), a.rekorde(), a.mannschaften() == null || a.mannschaften());
        if (a.meisterschaft() && a.ebene() == null) {
            throw new IllegalArgumentException("Auf welcher Ebene wird die Meisterschaft geschossen?");
        }
        t.setEbene(a.meisterschaft() ? a.ebene() : null);
        // Standard aus. Den Vorschlag macht Schritt 4 über /vorschlag/sportjahr.
        boolean folgendes = Boolean.TRUE.equals(a.folgendesSportjahr());
        if (folgendes && !t.regeln().folgendesSportjahrErlaubt(t.runde(), t.getEbene(), a.datum())) {
            throw new IllegalArgumentException("Klassen des folgenden Sportjahres sind nur bei Meisterschaften unterhalb "
                    + "der Landesmeisterschaft von Oktober bis Dezember erlaubt (SpO 0.1.5).");
        }
        t.setFolgendesSportjahr(folgendes);
        t.setAblauf(a.durchgaenge() == null ? 1 : a.durchgaenge(),
                a.distanzen() == null ? t.runde().standardDistanzen() : a.distanzen(), termine(a));

        var regeln = t.regeln();
        Map<Klassenkennung, Wettkampfklasse> erlaubt = regeln.katalog(t.runde(), null).stream()
                .collect(Collectors.toMap(Wettkampfklasse::kennung, w -> w));
        if (a.klassen() == null) {
            regeln.katalog(t.runde(), a.meisterschaft() ? t.getEbene() : null)
                    .forEach(k -> t.klasseHinzufuegen(k, a.finale() ? Finaltabelle.GROESSE_VORSCHLAG : 0));
        } else {
            if (a.klassen().isEmpty()) throw new IllegalArgumentException("Bitte mindestens eine Klasse auswählen.");
            for (KlassenAngabe ka : a.klassen()) {
                Wettkampfklasse k = erlaubt.get(ka.kennung());
                if (k == null) {
                    throw new IllegalArgumentException("Die Klasse " + bezeichnung(regeln, ka.kennung()) + " gibt es bei "
                            + t.runde().name() + " nicht.");
                }
                t.klasseHinzufuegen(k, ka.finalgroesse() == null ? Finaltabelle.GROESSE_VORSCHLAG : ka.finalgroesse(), ka.durchgang());
            }
        }

        t.setMannschaftsbildung(a.mannschaftsregel(), a.vereinsmannschaften());
        Meisterschaftsdaten m = a.meisterschaftsdaten();
        if (m != null) {
            t.setMeisterschaftsdaten(m.startgeld(), m.qualiRinge(), m.qualiAnzahl(),
                    leerZuNull(m.einladung()), leerZuNull(m.bankverbindung()), leerZuNull(m.startkarte()));
        }
        t.setWizardSchritt(8);
        return TurnierDaten.von(turniere.save(t));
    }

    @GetMapping("/liste")
    @Transactional(readOnly = true)
    List<TurnierDaten> liste() {
        return turniere.findAllByOrderByDatumDesc().stream().map(TurnierDaten::von).toList();
    }

    static KlassenVorschlag vorschlag(Regelwerksdefinition regeln, Wettkampfklasse w) {
        Klassenkennung k = w.kennung();
        return new KlassenVorschlag(k.bogenklasse(), k.altersgruppe(), k.bogenklasse(),
                regeln.bogenklasse(k.bogenklasse()).name(), k.altersgruppe(), k.geschlecht(), w.name(), w.nummer());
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
            if (rw == Regelwerk.DSB) return DsbRegelwerk.runde(a.typ());
            return regeln.runden().stream().filter(r -> r.grundform() == a.typ()).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Welche Runde wird geschossen?"));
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
