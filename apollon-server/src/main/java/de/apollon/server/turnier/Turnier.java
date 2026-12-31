package de.apollon.server.turnier;

import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.mannschaft.Klassengruppen;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.regelwerk.Wettkampfklasse;
import de.apollon.domain.regelwerk.dsb.DsbRegelwerk;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
public class Turnier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** Regelwerk des Turniers (07 Aufgabe B1). */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Regelwerk regelwerk = Regelwerk.DSB;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Turniertyp typ;

    /** Schlüssel der Runde im Regelwerk (07 Aufgabe B2). Der Typ ist ihre Grundform. */
    @Column(nullable = false, length = 20)
    private String runde;

    @Column(nullable = false)
    private LocalDate datum;

    private String ort;
    private String veranstalter;

    /** Logo auf Listen und Monitor (14 M13), null = keins. */
    @Column(name = "logo_id")
    private Long logoId;
    private String gesamttitel;
    private int durchgaenge;
    private int distanzen;
    private boolean meisterschaft;
    private boolean finale;
    private boolean rekorde;

    /** Sportjahr der nächsten Meisterschaft (14 M9), null = Vorschlag nach dem Datum. */
    @Column(name = "weitermeldung_sportjahr")
    private Integer weitermeldungSportjahr;

    /** SpO 0.1.5: Klassen des folgenden Sportjahres (Meisterschaften bis drei Monate vor Beginn). */
    @Column(name = "folgendes_sportjahr")
    private boolean folgendesSportjahr;

    /** Ebene der Meisterschaft, null ohne Meisterschaft oder bei älteren Turnieren (SpO 0.1.5). */
    @Enumerated(EnumType.STRING)
    private Ebene ebene;

    /** Schützen starten für verschiedene Länder, dann zeigen Listen und Monitor die Flaggen (07 C5). */
    private boolean international;

    /** Wo die Schießleitung steht, die Entfernungen liegen zu ihr hin sortiert (09 K6). null = nicht sortieren. */
    @Enumerated(EnumType.STRING)
    private de.apollon.domain.planung.Schiessleitung schiessleitung;

    /** Einspruchsfrist vor Stechen und Finale in Minuten (04_Offene_Fragen Nr. 39). null = Vorgabe des Regelwerks. */
    private Integer aushangfrist;
    private boolean mannschaften;

    /** Schlüssel aus {@link Mannschaftsregel#ALLE}, nur gesetzt wenn Mannschaften geschossen werden. */
    private String mannschaftsregel;
    private boolean vereinsmannschaften;
    /** Reines Mannschaftsturnier (07 H2): keine Einzelwertung, eine Mannschaft je Scheibe. */
    private boolean nurMannschaften;

    /** Mindestzahl Meldungen für die Klasseneröffnung, null = Vorgabe des Regelwerks (07 Aufgabe B5). */
    @Column(name = "eroeffnung_mindestens")
    private Integer eroeffnungMindestens;
    @Column(name = "eroeffnung_mindestens_jugend")
    private Integer eroeffnungMindestensJugend;

    /** Scheiben für das ganze Turnier und Schützen je Scheibe aus Wizard 1 (11 L1, 04 Nr. 61), null = nicht angegeben. */
    private Integer scheiben;
    @Column(name = "schuetzen_je_scheibe")
    private Integer schuetzenJeScheibe;
    /** Plätze auf die Klassen verteilen (11 L1, 04 Nr. 63). */
    @Column(name = "plaetze_je_klasse")
    private boolean plaetzeJeKlasse;
    /** So viele Schützen braucht eine Klasse, damit sie angeboten wird, null = keine Prüfung (04 Nr. 63). */
    @Column(name = "mindestzahl_klasse")
    private Integer mindestzahlKlasse;

    /** Limitrechner (04_Offene_Fragen Nr. 42): Scheiben für die Meldungen und Schützen je Scheibe, null = nicht eingegeben. */
    @Column(name = "limit_scheiben")
    private Integer limitScheiben;
    @Column(name = "limit_je_scheibe")
    private Integer limitJeScheibe;

    @Column(name = "einladung_text")
    private String einladungText;
    private String bankverbindung;
    @Column(name = "startkarten_text")
    private String startkartenText;
    /** Startgeld je Mannschaft (14 M10), null = keins. */
    private BigDecimal startgeldMannschaft;

    /** Wizard 4: abgehakte Drucksachen, kommagetrennt. */
    @Column(nullable = false)
    private String gedruckt = "";

    /** Wizard 8: Turnier ist abgeschlossen und archiviert. */
    @Column(nullable = false)
    private boolean abgeschlossen;

    /** Erster Abschluss. Ab dann bekommt die Ergebnisliste bei Änderungen einen Vermerk (07 A2). */
    @Column(name = "abgeschlossen_am")
    private java.time.LocalDateTime abgeschlossenAm;

    /** Letzte Änderung nach dem ersten Abschluss, für den Vermerk "geändert am" auf der Ergebnisliste. */
    @Column(name = "geaendert_nach_abschluss")
    private java.time.LocalDateTime geaendertNachAbschluss;

    /** Letzter erreichter Schritt in Wizard 1, damit ein Abbruch fortgesetzt werden kann. */
    /** Vom Büro festgelegte Ansicht des Monitors, null = selbst wechseln (07 C1). */
    @Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "monitor_ansicht")
    private de.apollon.domain.monitor.Monitoransicht monitorAnsicht;

    @Column(name = "monitor_meldung")
    private String monitorMeldung;

    /** Laufgeschwindigkeit des Monitors in Pixel je Sekunde (07 C3). */
    @Column(name = "monitor_tempo", nullable = false)
    private int monitorTempo = 40;

    /** Laufleiste zeigt die nächste Startgruppe (07 C4). */
    @Column(name = "monitor_naechste", nullable = false)
    private boolean monitorNaechste;

    /** Aus welchem Turnier dieses angelegt wurde (07 G1), für die Teilnehmer des Vorjahres. */
    @Column(name = "vorjahr_id")
    private Long vorjahrId;

    /** Erste Runde, wenn dieses Turnier die zweite ist (14 M20). Gewertet wird die Summe beider. */
    @jakarta.persistence.ManyToOne(fetch = jakarta.persistence.FetchType.LAZY)
    @jakarta.persistence.JoinColumn(name = "erste_runde_id")
    private Turnier ersteRunde;

    @Column(name = "wizard_schritt")
    private int wizardSchritt = 1;

    @Version
    private int version;

    @Column(name = "erstellt_am", nullable = false)
    private Instant erstelltAm = Instant.now();

    @OneToMany(mappedBy = "turnier", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("nummer")
    private List<Durchgang> durchgangsplan = new ArrayList<>();

    @OneToMany(mappedBy = "turnier", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("nummer")
    private List<Klasse> klassen = new ArrayList<>();

    protected Turnier() {
    }

    /** Turnier nach DSB-Sportordnung. */
    public Turnier(String name, Turniertyp typ, LocalDate datum) {
        this(name, Regelwerk.DSB, DsbRegelwerk.runde(typ), datum);
    }

    /** Turnier nach einem Regelwerk und einer seiner Runden (07 Aufgabe B2). */
    public Turnier(String name, Regelwerk regelwerk, Runde runde, LocalDate datum) {
        regelwerk.definition().runde(runde.schluessel());
        this.name = name;
        this.regelwerk = regelwerk;
        this.runde = runde.schluessel();
        this.typ = runde.grundform();
        this.datum = datum;
        this.durchgaenge = 1;
        this.distanzen = runde.standardDistanzen();
        this.mannschaften = true;
        this.gesamttitel = name;
    }

    /**
     * Zweite Runde mit denselben Einstellungen, Klassen und Startgruppen (14 M20). Nicht übernommen wird, was es nur
     * einmal gibt: Startgeld und die Texte für Einladung und Startkarte.
     */
    static Turnier zweiteRunde(Turnier e, Runde runde, String name, LocalDate datum) {
        Turnier t = new Turnier(name, e.regelwerk, runde, datum);
        t.ersteRunde = e;
        t.ort = e.ort;
        t.veranstalter = e.veranstalter;
        t.logoId = e.logoId;
        t.meisterschaft = e.meisterschaft;
        t.finale = e.finale;
        t.rekorde = e.rekorde;
        t.weitermeldungSportjahr = e.weitermeldungSportjahr;
        t.folgendesSportjahr = e.folgendesSportjahr;
        t.ebene = e.ebene;
        t.international = e.international;
        t.schiessleitung = e.schiessleitung;
        t.aushangfrist = e.aushangfrist;
        t.mannschaften = e.mannschaften;
        t.mannschaftsregel = e.mannschaftsregel;
        t.vereinsmannschaften = e.vereinsmannschaften;
        t.nurMannschaften = e.nurMannschaften;
        t.eroeffnungMindestens = e.eroeffnungMindestens;
        t.eroeffnungMindestensJugend = e.eroeffnungMindestensJugend;
        t.scheiben = e.scheiben;
        t.schuetzenJeScheibe = e.schuetzenJeScheibe;
        t.monitorTempo = e.monitorTempo;
        t.monitorNaechste = e.monitorNaechste;
        t.wizardSchritt = 8;
        t.setAblauf(e.durchgaenge, Math.min(e.distanzen, runde.maxDistanzen()));
        for (Klasse k : e.klassen) {
            Klasse neu = new Klasse(t, k.getNummer(), t.regeln().klasse(runde, k.kennung()), e.finale ? k.getFinalEinzel() : 0, k.getDurchgang());
            neu.uebernehmen(k);
            t.klassen.add(neu);
        }
        return t;
    }

    public Turnier getErsteRunde() { return ersteRunde; }

    public Long getId() { return id; }
    public String getName() { return name; }
    public Turniertyp getTyp() { return typ; }
    public Regelwerk getRegelwerk() { return regelwerk; }

    /** Die Regeln des Regelwerks. Server und Oberfläche fragen nur diese (07 Aufgabe B1). */
    public Regelwerksdefinition regeln() { return regelwerk.definition(); }

    /** Die Runde des Turniers im Regelwerk. */
    public Runde runde() { return regeln().runde(runde); }

    /** Gleichstandsregel der Runde. */
    public Gleichstandsregel gleichstand() { return regeln().gleichstand(runde()); }

    /**
     * Mindestzahlen für die Klasseneröffnung. Nur bei Meisterschaften (DBSV WKO 1.11.2), eigene Werte des Turniers
     * gehen der Vorgabe des Regelwerks vor.
     */
    public de.apollon.domain.regelwerk.Klasseneroeffnung eroeffnung() {
        if (!meisterschaft) return de.apollon.domain.regelwerk.Klasseneroeffnung.KEINE;
        var v = regeln().eroeffnung();
        if (!v.aktiv()) return v;
        return new de.apollon.domain.regelwerk.Klasseneroeffnung(
                eroeffnungMindestens != null ? eroeffnungMindestens : v.mindestens(),
                eroeffnungMindestensJugend != null ? eroeffnungMindestensJugend : v.mindestensJugend(), v.mannschaften());
    }

    public Integer getEroeffnungMindestens() { return eroeffnungMindestens; }
    public Integer getEroeffnungMindestensJugend() { return eroeffnungMindestensJugend; }

    public Integer getScheiben() { return scheiben; }
    public Integer getSchuetzenJeScheibe() { return schuetzenJeScheibe; }
    public boolean isPlaetzeJeKlasse() { return plaetzeJeKlasse; }
    public Integer getMindestzahlKlasse() { return mindestzahlKlasse; }

    /**
     * Scheiben und Plätze aus Wizard 1 (11 L1). Die Scheibenzahl gilt für jede Startgruppe (04 Nr. 61), höchstens
     * {@code Runde.maxScheiben}.
     */
    public void setPlatzplanung(Integer scheiben, Integer jeScheibe, boolean plaetzeJeKlasse, Integer mindestzahl) {
        String wort = scheibenwort();
        if (scheiben != null && scheiben < 1) throw new IllegalArgumentException("Wie viele " + wort + " stehen zur Verfügung?");
        if (scheiben != null && scheiben > runde().maxScheiben()) {
            throw new IllegalArgumentException("Bei " + runde().name() + " sind höchstens " + runde().maxScheiben() + " " + wort + " möglich.");
        }
        if (jeScheibe != null && (jeScheibe < 1 || jeScheibe > 6)) {
            throw new IllegalArgumentException("Wie viele Schützen schießen auf " + (wort.equals("Ziele") ? "ein Ziel" : "eine Scheibe")
                    + "? Möglich sind 1 bis 6.");
        }
        if (mindestzahl != null && (mindestzahl < 1 || mindestzahl > 20)) {
            throw new IllegalArgumentException("Wie viele Schützen braucht eine Klasse mindestens? Möglich sind 1 bis 20.");
        }
        this.scheiben = scheiben;
        this.schuetzenJeScheibe = scheiben == null ? null : jeScheibe;
        this.plaetzeJeKlasse = scheiben != null && plaetzeJeKlasse;
        this.mindestzahlKlasse = mindestzahl;
    }

    /** „Scheiben“ oder bei Feld und 3D „Ziele“ (11 L1 Punkt 3). */
    public String scheibenwort() {
        return scheibenwort(runde());
    }

    public static String scheibenwort(de.apollon.domain.regelwerk.Runde r) {
        return r.grundform() == Turniertyp.FELD || r.grundform() == Turniertyp.DREI_D ? "Ziele" : "Scheiben";
    }

    /** Plätze je Startgruppe, leer ohne Angabe in Wizard 1. */
    public java.util.List<Integer> plaetzeJeStartgruppe() {
        if (scheiben == null || schuetzenJeScheibe == null) return java.util.List.of();
        return de.apollon.domain.meldung.Platzverteilung.plaetzeJeStartgruppe(scheiben, durchgaenge, schuetzenJeScheibe);
    }

    /** Plätze im ganzen Turnier, null ohne Angabe in Wizard 1. */
    public Integer plaetzeGesamt() {
        var l = plaetzeJeStartgruppe();
        return l.isEmpty() ? null : de.apollon.domain.meldung.Platzverteilung.summe(l);
    }

    public Integer getLimitScheiben() { return limitScheiben; }
    public Integer getLimitJeScheibe() { return limitJeScheibe; }

    public void setLimitPlanung(Integer scheiben, Integer jeScheibe) {
        if (scheiben != null && scheiben < 0) throw new IllegalArgumentException("Die Zahl der Scheiben darf nicht negativ sein.");
        if (jeScheibe != null && (jeScheibe < 1 || jeScheibe > 6)) {
            throw new IllegalArgumentException("Wie viele Schützen schießen auf eine Scheibe? Möglich sind 1 bis 6.");
        }
        this.limitScheiben = scheiben;
        this.limitJeScheibe = jeScheibe;
    }

    public void setEroeffnung(Integer mindestens, Integer mindestensJugend) {
        if ((mindestens != null && mindestens < 1) || (mindestensJugend != null && mindestensJugend < 1)) {
            throw new IllegalArgumentException("Ab wie vielen Meldungen wird eine Klasse eröffnet? Bitte mindestens 1 angeben.");
        }
        this.eroeffnungMindestens = mindestens;
        this.eroeffnungMindestensJugend = mindestensJugend;
    }

    /** true, wenn statt eines Finales je Klasse eines über alle Bogenklassen geschossen wird (DBSV Parcours, 07 B5). */
    public boolean gesamtfinale() {
        return finale && !nurMannschaften && regeln().finale(runde(), de.apollon.domain.finale.Wettbewerb.EINZEL)
                .map(f -> f.art() == de.apollon.domain.regelwerk.Finalregel.Art.DBSV_PARCOURS).orElse(false);
    }

    /** Erlaubte Größen des Einzelfinales nach dem Regelwerk (07 Aufgabe B4, WA bis 104 mit Freilosen). */
    public java.util.List<Integer> finalgroessen() {
        return regeln().finale(runde(), de.apollon.domain.finale.Wettbewerb.EINZEL)
                .map(de.apollon.domain.regelwerk.Finalregel::groessen).orElse(Finaltabelle.GROESSEN);
    }

    /** Obergrenze, die Wizard 1 vorschlägt ("so viele wie passen"). */
    public int finalVorschlag() {
        return regeln().finale(runde(), de.apollon.domain.finale.Wettbewerb.EINZEL)
                .map(de.apollon.domain.regelwerk.Finalregel::vorschlag).orElse(Finaltabelle.GROESSE_VORSCHLAG);
    }

    /** Vorauswahl der Finalgröße einer Klasse, 0 heißt kein Finale (11 L2, Vorgabe des Anwenders). */
    public int finalVorschlag(de.apollon.domain.regelwerk.Klassenkennung k) {
        return regeln().finalgroesseVorschlag(runde(), k);
    }

    /** 0 heißt kein Finale. Beim DSB mit der Meldung nach SpO 6.1. */
    public void pruefeFinalgroesse(int groesse) {
        if (regelwerk == Regelwerk.DSB) Finaltabelle.pruefeGroesse(groesse);
        else Finaltabelle.pruefeGroesse(groesse, finalgroessen());
    }
    public LocalDate getDatum() { return datum; }
    public String getOrt() { return ort; }
    public String getVeranstalter() { return veranstalter; }
    public Long getLogoId() { return logoId; }
    public String getGesamttitel() { return gesamttitel; }
    public int getDurchgaenge() { return durchgaenge; }
    public int getDistanzen() { return distanzen; }
    public boolean isMeisterschaft() { return meisterschaft; }
    public boolean isFinale() { return finale; }
    public boolean isRekorde() { return rekorde; }
    public Integer getWeitermeldungSportjahr() { return weitermeldungSportjahr; }
    public void setWeitermeldungSportjahr(Integer jahr) {
        if (jahr != null && jahr != getSportjahr() && jahr != getSportjahr() + 1) {
            throw new IllegalArgumentException("Die nächste Meisterschaft liegt in diesem oder im nächsten Sportjahr.");
        }
        this.weitermeldungSportjahr = jahr;
    }

    public boolean isFolgendesSportjahr() { return folgendesSportjahr; }
    public void setFolgendesSportjahr(boolean folgendesSportjahr) { this.folgendesSportjahr = folgendesSportjahr; }
    public Ebene getEbene() { return ebene; }
    public void setEbene(Ebene ebene) { this.ebene = ebene; }
    public boolean isInternational() { return international; }
    public void setInternational(boolean international) { this.international = international; }
    public de.apollon.domain.planung.Schiessleitung getSchiessleitung() { return schiessleitung; }
    public void setSchiessleitung(de.apollon.domain.planung.Schiessleitung s) { this.schiessleitung = s; }
    /** Wie sortiert wird, {@code KEINE} auch bei älteren Turnieren und Parcours (09 K6). */
    public de.apollon.domain.planung.Schiessleitung schiessleitung() {
        return schiessleitung == null ? de.apollon.domain.planung.Schiessleitung.KEINE : schiessleitung;
    }

    /** Frist des Turniers, sonst die des Regelwerks (07 D1). */
    public java.time.Duration aushangfrist() {
        return aushangfrist != null ? java.time.Duration.ofMinutes(aushangfrist) : regeln().aushangfrist();
    }
    public Integer getAushangfrist() { return aushangfrist; }
    public void setAushangfrist(Integer minuten) { this.aushangfrist = minuten; }
    /** Land des Schützen nach IOC, nur bei internationalen Turnieren, sonst null (07 C5). */
    public String nation(de.apollon.server.teilnehmer.Teilnehmer x) { return international ? x.nation() : null; }

    /** Sportjahr, nach dem die Altersklassen ermittelt werden (SpO 0.1.5 und 0.7.1). */
    public int getSportjahr() {
        return de.apollon.domain.klassen.Klassenermittlung.sportjahr(datum, folgendesSportjahr);
    }
    public boolean isMannschaften() { return mannschaften; }
    public String getMannschaftsregel() { return mannschaftsregel; }
    public boolean isVereinsmannschaften() { return vereinsmannschaften; }
    public boolean isNurMannschaften() { return nurMannschaften; }

    /** Regel für die gemeldeten Mannschaften, im reinen Mannschaftsturnier mindestens 3 Schützen (04 Nr. 69). */
    public Mannschaftsregel mannschaftsregel() {
        Mannschaftsregel r = mannschaftsregel == null ? Mannschaftsregel.SPO : Mannschaftsregel.vonSchluessel(mannschaftsregel);
        r = regeln().mannschaftsregel(runde(), r);
        return nurMannschaften ? r.fuerMannschaftsturnier() : r;
    }
    public String getEinladungText() { return einladungText; }
    public String getBankverbindung() { return bankverbindung; }
    public BigDecimal getStartgeldMannschaft() { return startgeldMannschaft; }
    public String getStartkartenText() { return startkartenText; }
    public int getVersion() { return version; }
    public int getWizardSchritt() { return wizardSchritt; }
    public List<Durchgang> getDurchgangsplan() { return List.copyOf(durchgangsplan); }
    public de.apollon.domain.monitor.Monitoransicht getMonitorAnsicht() { return monitorAnsicht; }
    public String getMonitorMeldung() { return monitorMeldung; }
    public int getMonitorTempo() { return monitorTempo; }
    public boolean isMonitorNaechste() { return monitorNaechste; }

    /** Einstellungen des Monitors aus Station 5 (07 Phase C). */
    public void setMonitor(de.apollon.domain.monitor.Monitoransicht ansicht, String meldung, int tempo, boolean naechste) {
        if (tempo < 5 || tempo > 400) throw new IllegalArgumentException("Wie schnell soll die Liste laufen? Bitte 5 bis 400 Pixel je Sekunde.");
        if (meldung != null && meldung.length() > 300) throw new IllegalArgumentException("Die Meldung ist zu lang, höchstens 300 Zeichen.");
        this.monitorAnsicht = ansicht == de.apollon.domain.monitor.Monitoransicht.AUTOMATISCH ? null : ansicht;
        this.monitorMeldung = meldung == null || meldung.isBlank() ? null : meldung.trim();
        this.monitorTempo = tempo;
        this.monitorNaechste = naechste;
    }

    /** „Wann geht es los?“ Neue Startzeit einer Startgruppe (07 C1, W3). */
    public void startzeitSetzen(int startgruppe, java.time.LocalDate datum, java.time.LocalTime uhrzeit) {
        Durchgang d = durchgangsplan.stream().filter(x -> x.getNummer() == startgruppe).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Diese Startgruppe gibt es nicht."));
        d.setStartzeit(datum == null ? (d.getDatum() == null ? this.datum : d.getDatum()) : datum, uhrzeit);
    }
    public List<Klasse> getKlassen() { return List.copyOf(klassen); }

    public Klasse klasse(int nummer) {
        return klassen.stream().filter(k -> k.getNummer() == nummer).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Diese Klasse gibt es im Turnier nicht."));
    }

    public java.util.Optional<Klasse> klasse(de.apollon.domain.regelwerk.Klassenkennung k) {
        return klassen.stream().filter(x -> x.kennung().equals(k)).findFirst();
    }

    public void setOrt(String ort) { this.ort = ort; }
    public void setVeranstalter(String veranstalter) { this.veranstalter = veranstalter; }
    public void setLogoId(Long logoId) { this.logoId = logoId; }
    public void setGesamttitel(String gesamttitel) { this.gesamttitel = gesamttitel; }

    /** Tag und Uhrzeit eines Durchgangs. Beides darf fehlen: Tag = Turniertag, Uhrzeit offen. */
    public record Termin(java.time.LocalDate datum, java.time.LocalTime uhrzeit) {
    }

    /**
     * Wizard 1 Schritt 3. Je Durchgang Tag und Uhrzeit. Meisterschaften laufen oft über mehrere Tage
     * (z. B. Freitag Senioren, Samstag Junioren, Sonntag Damen und Herren).
     * Die Titel für Liste und Schießzettel werden aus dem Turniernamen erzeugt.
     */
    public void setAblauf(int durchgaenge, int distanzen, List<Termin> termine) {
        if (durchgaenge < 1 || durchgaenge > Turniertyp.MAX_DURCHGAENGE) {
            throw new IllegalArgumentException("Startgruppen 1 bis " + Turniertyp.MAX_DURCHGAENGE);
        }
        Runde r = runde();
        if (distanzen < 1 || distanzen > r.maxDistanzen()) {
            throw new IllegalArgumentException("Durchgänge je Startgruppe 1 bis " + r.maxDistanzen() + " bei " + r.name());
        }
        if (termine.size() > durchgaenge) {
            throw new IllegalArgumentException("Es gibt mehr Termine als Startgruppen.");
        }
        this.durchgaenge = durchgaenge;
        this.distanzen = distanzen;
        durchgangsplan.clear();
        for (int n = 1; n <= durchgaenge; n++) {
            Termin termin = n <= termine.size() && termine.get(n - 1) != null ? termine.get(n - 1) : new Termin(null, null);
            java.time.LocalDate tag = termin.datum() == null ? datum : termin.datum();
            if (tag.isBefore(datum)) {
                throw new IllegalArgumentException("Die " + n + ". Startgruppe liegt vor dem ersten Turniertag.");
            }
            String titel = durchgaenge == 1 ? gesamttitel : gesamttitel + ", " + n + ". Startgruppe";
            durchgangsplan.add(new Durchgang(this, n, titel, tag, termin.uhrzeit()));
        }
    }

    public void setAblauf(int durchgaenge, int distanzen) {
        setAblauf(durchgaenge, distanzen, List.of());
    }

    public void setOptionen(boolean meisterschaft, boolean finale, boolean rekorde, boolean mannschaften) {
        if (finale && !runde().finaleMoeglich()) {
            throw new IllegalArgumentException("Bei " + runde().name() + " gibt es kein Finale.");
        }
        this.meisterschaft = meisterschaft;
        this.finale = finale;
        this.rekorde = rekorde;
        this.mannschaften = mannschaften;
    }

    public void klasseHinzufuegen(Wettkampfklasse k, int finalgroesse) {
        klasseHinzufuegen(k, finalgroesse, null);
    }

    /**
     * Wizard 1 Schritt 5. Die Finalgröße zählt nur, wenn ein Finale geschossen wird.
     * Die Klasse muss im Katalog des Regelwerks für die Runde stehen (07 Aufgabe B2).
     *
     * @param durchgang in welchem Durchgang die Klasse schießt, null = frei
     */
    public void klasseHinzufuegen(Wettkampfklasse k, int finalgroesse, Integer durchgang) {
        pruefeFinalgroesse(finalgroesse);
        if (durchgang != null && (durchgang < 1 || durchgang > durchgaenge)) {
            throw new IllegalArgumentException(k.name() + ": Das Turnier hat nur " + durchgaenge
                    + (durchgaenge == 1 ? " Startgruppe." : " Startgruppen."));
        }
        if (klassen.stream().anyMatch(v -> v.kennung().equals(k.kennung()))) {
            throw new IllegalArgumentException("Die Klasse " + k.name() + " ist doppelt gewählt.");
        }
        // Nicht die Anzahl: Nach dem Entfernen einer Klasse (14 M3) gäbe es Nummern sonst doppelt
        int nummer = klassen.stream().mapToInt(Klasse::getNummer).max().orElse(0) + 1;
        klassen.add(new Klasse(this, nummer, k, finale ? finalgroesse : 0,
                durchgaenge > 1 ? durchgang : null));
    }

    /** „Zählt nur die Mannschaft?“ (07 H2). Geht nur mit Mannschaftswertung. */
    public void setNurMannschaften(boolean nur) {
        if (nur && !mannschaften) {
            throw new IllegalArgumentException("Ein reines Mannschaftsturnier braucht eine Mannschaftswertung.");
        }
        this.nurMannschaften = nur;
    }

    /** Wizard 1 Schritt 6. */
    public void setMannschaftsbildung(String regel, boolean vereinsmannschaften) {
        if (!mannschaften) {
            this.mannschaftsregel = null;
            this.vereinsmannschaften = false;
            this.nurMannschaften = false;
            return;
        }
        // Ohne Angabe die Regel des Regelwerks (07 Aufgabe B7, beim DSB SpO 0.7.2.2 bei Meisterschaft, sonst frei)
        String schluessel = regel == null ? Mannschaftsregel.schluessel(regeln().mannschaft(runde(), meisterschaft)) : regel;
        Mannschaftsregel.vonSchluessel(schluessel);
        this.mannschaftsregel = schluessel;
        this.vereinsmannschaften = vereinsmannschaften;
    }

    /** Wizard 1 Schritt 7. Startgeld und Quali-Werte gelten für alle Klassen und sind dort einzeln änderbar. */
    public void setMeisterschaftsdaten(BigDecimal startgeld, Integer qualiRinge, Integer qualiAnzahl,
                                       String einladung, String bank, String startkarte) {
        if (!meisterschaft) return;
        if (startgeld != null && startgeld.signum() < 0) throw new IllegalArgumentException("Das Startgeld darf nicht negativ sein.");
        if (qualiRinge != null && qualiRinge < 0) throw new IllegalArgumentException("Die Quali-Ringzahl darf nicht negativ sein.");
        if (qualiAnzahl != null && qualiAnzahl < 0) throw new IllegalArgumentException("Die Anzahl Quali-Plätze darf nicht negativ sein.");
        klassen.forEach(k -> k.setMeisterschaftsdaten(startgeld, qualiRinge, qualiAnzahl));
        this.einladungText = einladung;
        this.bankverbindung = bank;
        this.startkartenText = startkarte;
    }

    // ---- Nachträglich ändern (14 M3). Ob es erlaubt ist, prüft TurnierAenderungService über Aenderbarkeit.

    /** Neuer Name. Die Titel der Startgruppen und Schießzettel entstehen daraus neu. */
    public void umbenennen(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Wie soll das Turnier heißen?");
        this.name = name.trim();
        this.gesamttitel = this.name;
        titelSetzen();
    }

    private void titelSetzen() {
        for (Durchgang d : durchgangsplan) {
            d.setTitel(durchgaenge == 1 ? gesamttitel : gesamttitel + ", " + d.getNummer() + ". Startgruppe");
        }
    }

    public void setDatum(LocalDate datum) { this.datum = datum; }

    /** Anderes Regelwerk oder andere Runde. Die Klassen gehören zur Runde und werden geleert. */
    public void setRunde(Regelwerk regelwerk, Runde runde) {
        regelwerk.definition().runde(runde.schluessel());
        this.regelwerk = regelwerk;
        this.runde = runde.schluessel();
        this.typ = runde.grundform();
        klassen.clear();
    }

    /**
     * Zahl der Startgruppen und ihre Termine ändern. Anders als {@link #setAblauf} bleiben vorhandene Startgruppen
     * bestehen, neue kommen hinten dazu, weggenommen wird nur hinten.
     */
    public void setStartgruppen(int durchgaenge, int distanzen, List<Termin> termine) {
        if (durchgaenge < 1 || durchgaenge > Turniertyp.MAX_DURCHGAENGE) {
            throw new IllegalArgumentException("Startgruppen 1 bis " + Turniertyp.MAX_DURCHGAENGE);
        }
        Runde r = runde();
        if (distanzen < 1 || distanzen > r.maxDistanzen()) {
            throw new IllegalArgumentException("Durchgänge je Startgruppe 1 bis " + r.maxDistanzen() + " bei " + r.name());
        }
        this.durchgaenge = durchgaenge;
        this.distanzen = distanzen;
        durchgangsplan.removeIf(d -> d.getNummer() > durchgaenge);
        for (int n = 1; n <= durchgaenge; n++) {
            Termin termin = n <= termine.size() && termine.get(n - 1) != null ? termine.get(n - 1) : new Termin(null, null);
            LocalDate tag = termin.datum() == null ? datum : termin.datum();
            if (tag.isBefore(datum)) {
                throw new IllegalArgumentException("Die " + n + ". Startgruppe liegt vor dem ersten Turniertag.");
            }
            int nummer = n;
            Durchgang vorhanden = durchgangsplan.stream().filter(d -> d.getNummer() == nummer).findFirst().orElse(null);
            if (vorhanden == null) durchgangsplan.add(new Durchgang(this, n, null, tag, termin.uhrzeit()));
            else vorhanden.setStartzeit(tag, termin.uhrzeit());
        }
        titelSetzen();
    }

    /** Die übrigen Klassen behalten ihre Nummer, gedruckte QR-Codes bleiben gültig. */
    public void klasseEntfernen(Klasse k) { klassen.remove(k); }

    /**
     * Welche Klassen zusammen in einer Mannschaft schießen (14 M11). Ohne Festlegung gilt der Vorschlag des Fachkerns.
     *
     * @return je angebotener Klasse ihre Mannschaftsklasse
     */
    public java.util.Map<de.apollon.domain.regelwerk.Klassenkennung, de.apollon.domain.regelwerk.Klassenkennung> mannschaftsgruppen() {
        var alle = klassen.stream().map(Klasse::kennung).toList();
        if (klassen.stream().allMatch(k -> k.getMannschaftIn() == null) || !Klassengruppen.waehlbar(getRegelwerk())) {
            return Klassengruppen.vorschlag(getRegelwerk(), runde(), alle, meisterschaft);
        }
        var out = new java.util.LinkedHashMap<de.apollon.domain.regelwerk.Klassenkennung, de.apollon.domain.regelwerk.Klassenkennung>();
        for (Klasse k : klassen) {
            out.put(k.kennung(), klassen.stream().filter(x -> Integer.valueOf(x.getNummer()).equals(k.getMannschaftIn())).findFirst()
                    .orElse(k).kennung());
        }
        return out;
    }

    /** Nach einem Vergleich ohne Unterschied wieder wie gespeichert, in der Reihenfolge von {@link #getKlassen}. */
    void mannschaftInZuruecksetzen(List<Integer> nummern) {
        for (int i = 0; i < klassen.size(); i++) klassen.get(i).setMannschaftIn(nummern.get(i));
    }

    /** Klasse, in deren Mannschaftsliste die Mannschaften dieser Klasse stehen. */
    public Klasse mannschaftsklasse(Klasse k) {
        return klasse(mannschaftsgruppen().get(k.kennung())).orElse(k);
    }

    /** Name der Mannschaftswertung, in der die Mannschaften dieser Klasse stehen (13 B2). */
    public String mannschaftsname(Klasse k) {
        String gruppe = mannschaftsgruppe(k);
        return regeln().mannschaftsname(runde(), k.kennung(), k.getName(), klassen.stream()
                .filter(x -> mannschaftsgruppe(x).equals(gruppe)).map(Klasse::kennung).toList());
    }

    /** Wie {@link #mannschaftsname} für Mannschaften, die Apollon aus den Besten je Verein bildet. Sie mischen nie die Bögen. */
    public String vereinsmannschaftsname(Klasse k) {
        return regeln().pruefeMannschaft(runde(), java.util.List.of()).isEmpty() ? mannschaftsname(k) : k.getName();
    }

    /**
     * Schlüssel der Mannschaftsgruppe. Beim DSB die Gruppen aus W1, sonst die des Regelwerks. Im Parcours von World
     * Archery gehören dazu auch verschiedene Bögen.
     */
    public String mannschaftsgruppe(Klasse k) {
        return Klassengruppen.waehlbar(getRegelwerk()) ? String.valueOf(mannschaftsklasse(k).getNummer())
                : regeln().mannschaftsgruppe(runde(), k.kennung(), meisterschaft);
    }

    /**
     * Legt die Mannschaftsklassen aus W1 fest. Klassen ohne Angabe bleiben für sich. Ganz ohne Angabe gilt der Vorschlag.
     *
     * @param in je Klasse der Schlüssel aus {@link Klassengruppen#schluessel}
     */
    public void setMannschaftsgruppen(java.util.Map<de.apollon.domain.regelwerk.Klassenkennung, String> in) {
        if (!mannschaften || !Klassengruppen.waehlbar(getRegelwerk()) || in.values().stream().allMatch(java.util.Objects::isNull)) {
            klassen.forEach(k -> k.setMannschaftIn(null));
            return;
        }
        var gruppen = new java.util.LinkedHashMap<de.apollon.domain.regelwerk.Klassenkennung, de.apollon.domain.regelwerk.Klassenkennung>();
        for (Klasse k : klassen) {
            String s = in.get(k.kennung());
            gruppen.put(k.kennung(), s == null ? k.kennung() : Klassengruppen.vonSchluessel(k.getBogenklasse(), s)
                    .orElseThrow(() -> new IllegalArgumentException("In welcher Mannschaft schießt " + k.getName() + "?")));
        }
        Klassengruppen.pruefeAlle(regeln(), runde(), gruppen, mannschaftsregel().gleicheKlasse(), meisterschaft)
                .ifPresent(g -> { throw new IllegalArgumentException(g); });
        for (Klasse k : klassen) k.setMannschaftIn(klasse(gruppen.get(k.kennung())).orElseThrow().getNummer());
    }

    /** Nur bei Meisterschaften mit Mannschaften, sonst bleibt es leer (14 M10). */
    public void setStartgeldMannschaft(BigDecimal betrag) {
        if (betrag != null && betrag.signum() < 0) throw new IllegalArgumentException("Das Startgeld je Mannschaft darf nicht negativ sein.");
        this.startgeldMannschaft = meisterschaft && mannschaften ? betrag : null;
    }

    public void setTexte(String einladung, String bank, String startkarte) {
        this.einladungText = einladung;
        this.bankverbindung = bank;
        this.startkartenText = startkarte;
    }

    public java.util.Set<String> getGedruckt() {
        return gedruckt.isEmpty() ? java.util.Set.of() : new java.util.TreeSet<>(List.of(gedruckt.split(",")));
    }

    public void setGedruckt(String dokument, boolean erledigt) {
        java.util.Set<String> s = new java.util.TreeSet<>(getGedruckt());
        if (erledigt) s.add(dokument);
        else s.remove(dokument);
        this.gedruckt = String.join(",", s);
    }

    public boolean isAbgeschlossen() { return abgeschlossen; }
    public void setAbgeschlossen(boolean abgeschlossen) {
        this.abgeschlossen = abgeschlossen;
        if (abgeschlossen && abgeschlossenAm == null) abgeschlossenAm = java.time.LocalDateTime.now();
    }
    public java.time.LocalDateTime getAbgeschlossenAm() { return abgeschlossenAm; }
    public java.time.LocalDateTime getGeaendertNachAbschluss() { return geaendertNachAbschluss; }
    public void geaendertNachAbschluss(java.time.LocalDateTime wann) { this.geaendertNachAbschluss = wann; }

    public Long getVorjahrId() { return vorjahrId; }
    public void setVorjahrId(Long vorjahrId) { this.vorjahrId = vorjahrId; }

    public void setWizardSchritt(int schritt) { this.wizardSchritt = Math.max(this.wizardSchritt, schritt); }
}
