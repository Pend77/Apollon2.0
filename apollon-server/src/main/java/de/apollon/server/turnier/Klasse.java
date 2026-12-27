package de.apollon.server.turnier;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Pflock;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Wettkampfklasse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.math.BigDecimal;

/**
 * Eine im Turnier angebotene Wettkampfklasse (Wizard 1 Schritt 5 und 7).
 * Die Klasse ist über Regelwerk, Runde, Bogenklasse und Altersgruppe als Schlüssel beschrieben (07 Aufgabe B2).
 * Die Spalten bogenart und altersklasse sind nur noch beim DSB gefüllt und werden später entfernt.
 */
@Entity
public class Klasse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "turnier_id")
    private Turnier turnier;

    /** Laufende Nummer im Turnier, bestimmt die Reihenfolge in Listen. */
    @Column(nullable = false)
    private int nummer;

    @Column(nullable = false)
    private String name;

    @Column(name = "name_mannschaft")
    private String nameMannschaft;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Regelwerk regelwerk;

    @Column(nullable = false, length = 20)
    private String runde;

    @Column(nullable = false, length = 20)
    private String bogenklasse;

    @Column(nullable = false, length = 20)
    private String altersgruppe;

    /** Nur beim DSB gefüllt, veraltet. Gilt {@link #bogenklasse}. */
    @Enumerated(EnumType.STRING)
    private Bogenart bogenart;

    /** Nur beim DSB gefüllt, veraltet. Gilt {@link #altersgruppe}. */
    @Enumerated(EnumType.STRING)
    private Altersklasse altersklasse;

    @Enumerated(EnumType.STRING)
    private Geschlecht geschlecht;

    /** Klassennummer des Regelwerks: beim DSB die SpO-Ziffer, sonst das Kürzel (04_Offene_Fragen Nr. 24). */
    @Column(name = "spo_ziffer")
    private String spoZiffer;

    /** Obergrenze des Finalfelds im Einzel aus Wizard 1, 0 = kein Finale. Tatsächliche Größe siehe Finaltabelle.effektiv. */
    @Column(name = "final_einzel", nullable = false)
    private int finalEinzel;

    /** Vom Büro in Wizard 6 gewählte Größe. null = Vorschlag nach Teilnehmerzahl, 0 = kein Finale. */
    @Column(name = "final_festgelegt")
    private Integer finalFestgelegt;

    @Column(name = "final_mannschaft", nullable = false)
    private int finalMannschaft;

    /** Bei Meisterschaften schießt jede Klasse in einem festen Durchgang. Leer = frei wählbar. */
    private Integer durchgang;

    private BigDecimal startgeld;

    @Column(name = "quali_ringe")
    private Integer qualiRinge;

    @Column(name = "titel_limit")
    private Integer titelLimit;

    @Column(name = "quali_anzahl")
    private Integer qualiAnzahl;

    /** Scheiben der Klasse im Limitrechner, null = Vorschlag nach Anteil (04_Offene_Fragen Nr. 42). */
    @Column(name = "limit_scheiben")
    private Integer limitScheiben;

    /** Bestätigtes Limit für den Start bei dieser Meisterschaft, null = alle starten. */
    @Column(name = "zulassung_ringe")
    private Integer zulassungRinge;

    /** Vom Büro festgelegter Pflock, nur für Klassen ohne Pflock im Regelwerk (04 Nr. 68). */
    @Enumerated(EnumType.STRING)
    @Column(name = "pflock", length = 10)
    private Pflock pflockFestgelegt;

    /** Altersgruppe, in der diese Klasse an die nächste Meisterschaft gemeldet wird (14 M9), null = dieselbe. */
    @Column(name = "weitermeldung_als", length = 20)
    private String weitermeldungAls;

    @Column(name = "mannschaft_in")
    private Integer mannschaftIn;

    /** Plätze der Klasse aus Wizard 1 (11 L1), null = keine Angabe. Nicht das Limit in Ringen. */
    private Integer plaetze;

    protected Klasse() {
    }

    Klasse(Turnier turnier, int nummer, Wettkampfklasse w, int finalEinzel, Integer durchgang) {
        Klassenkennung k = w.kennung();
        this.durchgang = durchgang;
        this.turnier = turnier;
        this.nummer = nummer;
        this.name = w.name();
        this.nameMannschaft = w.name();
        this.regelwerk = turnier.getRegelwerk();
        this.runde = turnier.runde().schluessel();
        this.bogenklasse = k.bogenklasse();
        this.altersgruppe = k.altersgruppe();
        this.geschlecht = k.geschlecht();
        if (regelwerk == Regelwerk.DSB) {
            this.bogenart = Bogenart.valueOf(k.bogenklasse());
            this.altersklasse = Altersklasse.valueOf(k.altersgruppe());
        }
        this.spoZiffer = w.nummer();
        this.finalEinzel = finalEinzel;
    }

    /** Festlegungen des Büros aus der ersten Runde (14 M20), ohne Startgeld. */
    void uebernehmen(Klasse k) {
        this.nameMannschaft = k.nameMannschaft;
        this.finalMannschaft = k.finalMannschaft;
        this.qualiRinge = k.qualiRinge;
        this.titelLimit = k.titelLimit;
        this.qualiAnzahl = k.qualiAnzahl;
        this.pflockFestgelegt = k.pflockFestgelegt;
        this.weitermeldungAls = k.weitermeldungAls;
        this.mannschaftIn = k.mannschaftIn;
    }

    void setMeisterschaftsdaten(BigDecimal startgeld, Integer qualiRinge, Integer qualiAnzahl) {
        this.startgeld = startgeld;
        this.qualiRinge = qualiRinge;
        this.qualiAnzahl = qualiAnzahl;
    }

    /** Regelwerksneutrale Kennung (07 Aufgabe B1). */
    public Klassenkennung kennung() {
        return new Klassenkennung(bogenklasse, altersgruppe, geschlecht);
    }

    public Turnier getTurnier() { return turnier; }

    /** Gleiche Bogenklasse und Altersgruppe, Geschlecht egal (Mixed-Teams). */
    public boolean gleicheGruppe(Klasse o) {
        return bogenklasse.equals(o.bogenklasse) && altersgruppe.equals(o.altersgruppe);
    }

    public Long getId() { return id; }
    public int getNummer() { return nummer; }
    public String getName() { return name; }
    public Regelwerk getRegelwerk() { return regelwerk; }
    public String getRunde() { return runde; }
    public String getBogenklasse() { return bogenklasse; }
    public String getAltersgruppe() { return altersgruppe; }
    public Geschlecht getGeschlecht() { return geschlecht; }
    public String getSpoZiffer() { return spoZiffer; }
    /** Obergrenze des Einzelfinales aus W1. Im reinen Mannschaftsturnier gibt es keins (07 H2). */
    public int getFinalEinzel() { return turnier.isNurMannschaften() ? 0 : finalEinzel; }
    /** Obergrenze des Finales nachträglich ändern (14 M3). Eine in W6 festgelegte Größe gilt dann nicht mehr. */
    public void setFinalEinzel(int groesse) {
        turnier.pruefeFinalgroesse(groesse);
        this.finalEinzel = groesse;
        this.finalFestgelegt = null;
    }

    /** Feste Startgruppe der Klasse, null = frei (14 M3). */
    public void setDurchgang(Integer durchgang) {
        if (durchgang != null && (durchgang < 1 || durchgang > turnier.getDurchgaenge())) {
            throw new IllegalArgumentException(name + ": Diese Startgruppe gibt es nicht.");
        }
        this.durchgang = durchgang;
    }

    public Integer getFinalFestgelegt() { return finalFestgelegt; }

    public void setFinalFestgelegt(Integer groesse) {
        turnier.pruefeFinalgroesse(groesse == null ? 0 : groesse);
        this.finalFestgelegt = groesse;
    }
    public Integer getDurchgang() { return durchgang; }
    public BigDecimal getStartgeld() { return startgeld; }
    public Integer getQualiRinge() { return qualiRinge; }
    public Integer getQualiAnzahl() { return qualiAnzahl; }

    /** Limitzahl der nächsten Meisterschaft (07 E2), null = noch nicht bekannt. */
    public void setQualiRinge(Integer qualiRinge) {
        if (qualiRinge != null && qualiRinge < 0) throw new IllegalArgumentException("Die Limitzahl darf nicht negativ sein.");
        this.qualiRinge = qualiRinge;
    }

    /** Verfügbare Plätze der nächsten Meisterschaft, nur zur Information (04_Offene_Fragen Nr. 43). */
    public void setQualiAnzahl(Integer qualiAnzahl) {
        if (qualiAnzahl != null && qualiAnzahl < 0) throw new IllegalArgumentException("Die Zahl der Plätze darf nicht negativ sein.");
        this.qualiAnzahl = qualiAnzahl;
    }

    public Integer getLimitScheiben() { return limitScheiben; }
    public void setLimitScheiben(Integer limitScheiben) {
        if (limitScheiben != null && limitScheiben < 0) throw new IllegalArgumentException("Die Zahl der Scheiben darf nicht negativ sein.");
        this.limitScheiben = limitScheiben;
    }
    /** Startgeld der Klasse, aus einer Vorlage (07 G1). */
    public void setStartgeld(BigDecimal startgeld) {
        if (startgeld != null && startgeld.signum() < 0) throw new IllegalArgumentException("Das Startgeld darf nicht negativ sein.");
        this.startgeld = startgeld;
    }
    /** Pflock im Parcours: nach Regelwerk, sonst der vom Büro festgelegte, null = keiner. */
    public Pflock pflock() {
        return turnier.regeln().pflock(turnier.runde(), kennung()).orElse(pflockWaehlbar() ? pflockFestgelegt : null);
    }

    /** Das Regelwerk nennt für diese Klasse keinen Pflock, das Büro legt ihn fest (04 Nr. 68). */
    public boolean pflockWaehlbar() {
        return !turnier.regeln().pflockWahl(turnier.runde()).isEmpty()
                && turnier.regeln().pflock(turnier.runde(), kennung()).isEmpty();
    }

    public Pflock getPflockFestgelegt() { return pflockFestgelegt; }

    public void setPflockFestgelegt(Pflock p) {
        if (p != null && !turnier.regeln().pflockWahl(turnier.runde()).contains(p)) {
            throw new IllegalArgumentException("Den Pflock " + p.bezeichnung() + " gibt es in dieser Runde nicht.");
        }
        this.pflockFestgelegt = p;
    }

    /** Nummer der Klasse, in deren Mannschaft diese schießt (14 M11). Null = Vorschlag, lesen über {@link Turnier#mannschaftsklasse}. */
    public Integer getMannschaftIn() { return mannschaftIn; }
    void setMannschaftIn(Integer nummer) { this.mannschaftIn = nummer; }

    public String getWeitermeldungAls() { return weitermeldungAls; }
    public void setWeitermeldungAls(String altersgruppe) {
        this.weitermeldungAls = altersgruppe == null || altersgruppe.equals(this.altersgruppe) ? null : altersgruppe;
    }

    public Integer getPlaetze() { return plaetze; }
    public void setPlaetze(Integer plaetze) {
        if (plaetze != null && plaetze < 0) throw new IllegalArgumentException("Die Zahl der Plätze darf nicht negativ sein.");
        this.plaetze = plaetze;
    }

    /** Limit für den Meistertitel (14 M19, DFBV 8.1.2), null = nicht eingetragen. */
    public Integer getTitelLimit() { return titelLimit; }
    public void setTitelLimit(Integer titelLimit) {
        if (titelLimit != null && titelLimit < 0) throw new IllegalArgumentException("Das Limit darf nicht negativ sein.");
        this.titelLimit = titelLimit;
    }

    public Integer getZulassungRinge() { return zulassungRinge; }
    public void setZulassungRinge(Integer zulassungRinge) { this.zulassungRinge = zulassungRinge; }
}
