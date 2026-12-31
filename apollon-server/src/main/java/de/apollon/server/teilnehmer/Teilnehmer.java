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

    /** Weitermeldung zur nächsten Meisterschaft (07 E1). null = nicht gefragt, zählt wie JA. */
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(length = 10)
    private de.apollon.domain.meldung.Weitermeldung.Wunsch weitermeldung;

    /** Ringe, mit denen die untere Meisterschaft gemeldet hat (Limitrechner, 04_Offene_Fragen Nr. 42). */
    private Integer vorleistung;

    /** Abgemeldet, weil die Vorleistung unter dem Limit liegt. Sinkt das Limit, wird wieder angemeldet (Nr. 45). */
    @Column(name = "unter_limit", nullable = false)
    private boolean unterLimit;

    /** Startet mit einer Wildcard, Nummer der nicht eröffneten Klasse (DBSV WKO 1.11.2, 13 B4), sonst null. */
    @Column(name = "wildcard_aus")
    private Integer wildcardAus;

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

    /**
     * Name und Verein, wie sie beim Abschluss des Turniers waren (14 M4). null = noch nicht festgehalten, dann gilt der
     * Schützenstamm. So ändern spätere Korrekturen am Stamm keine alten Ergebnislisten.
     */
    @Column(name = "fest_vorname")
    private String festVorname;

    @Column(name = "fest_nachname")
    private String festNachname;

    @Column(name = "fest_verein")
    private String festVerein;

    /** Der Verein von damals, für Vereinsnummer, Landesverband und Vereinsmannschaften. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fest_verein_id")
    private de.apollon.server.stamm.Verein festVereinId;

    @Column(name = "fest_nation", length = 3, columnDefinition = "CHAR(3)")
    private String festNation;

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

    /** Derselbe Start in der zweiten Runde (14 M20), noch ohne Startplatz. Die Startnummer bleibt. */
    public Teilnehmer fuerZweiteRunde(Turnier zweite, Klasse k) {
        Teilnehmer x = new Teilnehmer(zweite, schuetze, k, durchgang);
        x.startnummer = startnummer;
        x.auflage = auflage;
        x.abmeldungMannschaft = abmeldungMannschaft;
        x.gaststarter = gaststarter;
        x.weitermeldung = weitermeldung;
        x.vorleistung = vorleistung;
        return x;
    }

    public void setKlasse(Klasse klasse) {
        if (klasse == null) throw new IllegalArgumentException("In welcher Klasse startet der Schütze?");
        // Wechselt er danach noch einmal, ist die Wildcard wieder frei
        if (this.klasse != null && this.klasse.getNummer() != klasse.getNummer()) this.wildcardAus = null;
        this.klasse = klasse;
    }

    public Integer getWildcardAus() { return wildcardAus; }
    public void setWildcardAus(Integer klassennummer) { this.wildcardAus = klassennummer; }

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
        // Von Hand wieder angemeldet: das Limit gilt für diesen Schützen nicht mehr als Grund
        if (!einzel) this.unterLimit = false;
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
    public de.apollon.domain.meldung.Weitermeldung.Wunsch getWeitermeldung() { return weitermeldung; }
    public void setWeitermeldung(de.apollon.domain.meldung.Weitermeldung.Wunsch w) { this.weitermeldung = w; }
    public Integer getVorleistung() { return vorleistung; }
    public void setVorleistung(Integer vorleistung) {
        if (vorleistung != null && vorleistung < 0) throw new IllegalArgumentException("Die Vorleistung darf nicht negativ sein.");
        this.vorleistung = vorleistung;
    }
    public boolean isUnterLimit() { return unterLimit; }

    /** Limit bestätigt: unter dem Limit abmelden, über dem Limit wieder anmelden, wenn nur das Limit abgemeldet hatte. */
    public void limitAnwenden(Integer ringe) {
        boolean darunter = ringe != null && vorleistung != null && vorleistung < ringe;
        if (darunter && !abmeldungEinzel) {
            abmeldungEinzel = true;
            unterLimit = true;
            startplatzLoeschen();
        } else if (!darunter && unterLimit) {
            abmeldungEinzel = false;
            unterLimit = false;
        }
    }
    public int getStechen() { return stechen; }
    public int getLos() { return los; }
    public int getVersion() { return version; }

    public String anzeigename() {
        return vorname() + " " + nachname();
    }

    /** Name und Verein für Listen, Ergebnisse und Export: festgehalten oder aus dem Stamm (14 M4). */
    public String vorname() { return isFestgehalten() ? festVorname : schuetze.getVorname(); }
    public String nachname() { return isFestgehalten() ? festNachname : schuetze.getNachname(); }
    public String vereinsname() { return isFestgehalten() ? festVerein : schuetze.vereinsname(); }
    public de.apollon.server.stamm.Verein verein() { return isFestgehalten() ? festVereinId : schuetze.getVerein(); }
    public String nation() { return isFestgehalten() ? festNation : schuetze.getNation(); }
    public boolean isFestgehalten() { return festNachname != null; }

    /** Hält den heutigen Stand des Stamms fest, beim Abschluss und nach einer Korrektur in W2. */
    public void festhalten() {
        festVorname = schuetze.getVorname();
        festNachname = schuetze.getNachname();
        festVerein = schuetze.vereinsname();
        festVereinId = schuetze.getVerein();
        festNation = schuetze.getNation();
    }

    /** Der Schütze wird aus dem Stamm gelöscht (04 Nr. 67). Der Verein bleibt, sonst änderten sich Mannschaften von damals. */
    public void namenLoeschen() {
        if (!isFestgehalten()) festhalten();
        festVorname = Schuetze.geloeschtVorname(schuetze.getGeschlecht());
        festNachname = Schuetze.geloeschtNachname(schuetze.getGeschlecht());
    }
}
