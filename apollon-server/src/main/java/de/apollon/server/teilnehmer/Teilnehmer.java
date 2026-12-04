package de.apollon.server.teilnehmer;

import de.apollon.domain.planung.Startplatz;
import de.apollon.server.stamm.Schuetze;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;

/** Ein Schütze in einem Turnier (Wizard 2), mit Startplatz (Wizard 3) und Stechen/Los (Wizard 6). */
@Entity
public class Teilnehmer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "turnier_id")
    private Turnier turnier;

    @ManyToOne(optional = false)
    @JoinColumn(name = "schuetze_id")
    private Schuetze schuetze;

    @ManyToOne(optional = false)
    @JoinColumn(name = "klasse_id")
    private Klasse klasse;

    private Integer startnummer;

    @Column(nullable = false)
    private int durchgang = 1;

    private Integer scheibe;

    @Column(columnDefinition = "CHAR(1)")
    private Character position;

    /** Gewählte Auflage (Halle 40er oder Spot). null = Vorschlag der Sportordnung, siehe {@link Auflagen}. */
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private de.apollon.domain.planung.Wettkampfvorgabe.Auflage auflage;

    @Column(name = "abmeldung_einzel", nullable = false)
    private boolean abmeldungEinzel;

    @Column(name = "abmeldung_mannschaft", nullable = false)
    private boolean abmeldungMannschaft;

    /** Gaststarter gehen nicht in Ligawertungen ein (DFBV 6.10.2). */
    @Column(nullable = false)
    private boolean gaststarter;

    /** Platz im Stechen, höher ist besser, 0 = kein Stechen. */
    @Column(nullable = false)
    private int stechen;

    /** Losergebnis, höher ist besser, 0 = kein Los. */
    @Column(nullable = false)
    private int los;

    /**
     * Summe, die beim Setzen von Stechen oder Los galt. Weicht die aktuelle Summe davon ab, ist die Entscheidung
     * überholt (06_Umsetzung_Review Aufgabe 4). null = keine Entscheidung.
     */
    @Column(name = "gleichstand_ringe")
    private Integer gleichstandRinge;

    @Column(name = "gleichstand_zaehler1")
    private Integer gleichstandZaehler1;

    @Column(name = "gleichstand_zaehler2")
    private Integer gleichstandZaehler2;

    @Column(name = "gleichstand_zaehler3")
    private Integer gleichstandZaehler3;

    @Version
    private int version;

    protected Teilnehmer() {
    }

    public Teilnehmer(Turnier turnier, Schuetze schuetze, Klasse klasse, int durchgang) {
        this.turnier = turnier;
        this.schuetze = schuetze;
        setKlasse(klasse);
        setDurchgang(durchgang);
    }

    public void setKlasse(Klasse klasse) {
        if (klasse == null) throw new IllegalArgumentException("In welcher Klasse startet der Schütze?");
        this.klasse = klasse;
    }

    public void setDurchgang(int durchgang) {
        if (durchgang < 1 || durchgang > turnier.getDurchgaenge()) {
            throw new IllegalArgumentException("Das Turnier hat " + turnier.getDurchgaenge()
                    + (turnier.getDurchgaenge() == 1 ? " Startgruppe." : " Startgruppen."));
        }
        if (this.durchgang != durchgang) startplatzLoeschen();
        this.durchgang = durchgang;
    }

    public void setStartplatz(Startplatz p) {
        this.scheibe = p.scheibe();
        this.position = p.position();
    }

    public void startplatzLoeschen() {
        this.scheibe = null;
        this.position = null;
    }

    public void setStartnummer(Integer startnummer) { this.startnummer = startnummer; }

    /** Wechselt die Auflage, muss der Schütze eventuell auf eine andere Scheibe: der Startplatz wird frei. */
    public void setAuflage(de.apollon.domain.planung.Wettkampfvorgabe.Auflage neu) {
        var vorher = Auflagen.effektiv(this);
        this.auflage = neu;
        if (scheibe != null && vorher != Auflagen.effektiv(this)) startplatzLoeschen();
    }

    public de.apollon.domain.planung.Wettkampfvorgabe.Auflage getAuflage() { return auflage; }
    public void setAbmeldung(boolean einzel, boolean mannschaft) {
        this.abmeldungEinzel = einzel;
        this.abmeldungMannschaft = mannschaft;
    }
    public void setStechen(int stechen) { this.stechen = stechen; }
    public void setLos(int los) { this.los = los; }

    /** Merkt die Summe, für die Stechen oder Los entschieden wurden. null löscht den Bezug. */
    public void gleichstandBezugSetzen(de.apollon.domain.model.Ergebnis summe) {
        this.gleichstandRinge = summe == null ? null : summe.ringe();
        this.gleichstandZaehler1 = summe == null ? null : summe.zaehler1();
        this.gleichstandZaehler2 = summe == null ? null : summe.zaehler2();
        this.gleichstandZaehler3 = summe == null ? null : summe.zaehler3();
    }

    /** true, wenn Stechen oder Los gesetzt sind, aber für eine andere Summe als die aktuelle. */
    public boolean gleichstandUeberholt(de.apollon.domain.model.Ergebnis aktuell) {
        if (stechen == 0 && los == 0) return false;
        if (gleichstandRinge == null) return false;
        return aktuell == null || aktuell.ringe() != gleichstandRinge || aktuell.zaehler1() != gleichstandZaehler1
                || aktuell.zaehler2() != gleichstandZaehler2
                || aktuell.zaehler3() != (gleichstandZaehler3 == null ? 0 : gleichstandZaehler3);
    }

    public Startplatz startplatz() {
        return scheibe == null || position == null ? null : new Startplatz(scheibe, position);
    }

    public Long getId() { return id; }
    public Turnier getTurnier() { return turnier; }
    public Schuetze getSchuetze() { return schuetze; }
    public Klasse getKlasse() { return klasse; }
    public Integer getStartnummer() { return startnummer; }
    public int getDurchgang() { return durchgang; }
    public Integer getScheibe() { return scheibe; }
    public Character getPosition() { return position; }
    public boolean isAbmeldungEinzel() { return abmeldungEinzel; }
    public boolean isAbmeldungMannschaft() { return abmeldungMannschaft; }
    public boolean isGaststarter() { return gaststarter; }
    public void setGaststarter(boolean gaststarter) { this.gaststarter = gaststarter; }
    public int getStechen() { return stechen; }
    public int getLos() { return los; }
    public int getVersion() { return version; }

    public String anzeigename() {
        return schuetze.getVorname() + " " + schuetze.getNachname();
    }
}
