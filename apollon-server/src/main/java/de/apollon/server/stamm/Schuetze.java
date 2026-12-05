package de.apollon.server.stamm;

import de.apollon.domain.klassen.Dubletten;
import de.apollon.domain.model.Geschlecht;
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

import java.time.LocalDate;

/** Schütze im Schützenstamm. Ein Turnier verweist über Teilnehmer darauf. */
@Entity
public class Schuetze {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String vorname;

    @Column(nullable = false)
    private String nachname;

    /** Nur MAENNLICH oder WEIBLICH. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Geschlecht geschlecht;

    private LocalDate geburtsdatum;

    private String passnummer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verein_id")
    private Verein verein;

    /** Schlüssel der zuletzt geschossenen Bogenklasse, Vorschlag bei der Übernahme (07 Aufgabe B2). */
    private String bogenart;

    /** Land nach IOC (GER, AUT, SUI), nur bei internationalen Turnieren angezeigt (07 C5). */
    @Column(length = 3, columnDefinition = "CHAR(3)")
    private String nation;

    @Column(name = "zuletzt_am")
    private LocalDate zuletztAm;

    protected Schuetze() {
    }

    public Schuetze(String vorname, String nachname, Geschlecht geschlecht) {
        aendern(vorname, nachname, geschlecht);
    }

    public final void aendern(String vorname, String nachname, Geschlecht geschlecht) {
        if (vorname == null || vorname.isBlank()) throw new IllegalArgumentException("Wie heißt der Schütze mit Vornamen?");
        if (nachname == null || nachname.isBlank()) throw new IllegalArgumentException("Wie heißt der Schütze mit Nachnamen?");
        if (geschlecht == null || geschlecht == Geschlecht.GEMISCHT) {
            throw new IllegalArgumentException("Bitte männlich oder weiblich angeben.");
        }
        this.vorname = vorname.trim();
        this.nachname = nachname.trim();
        this.geschlecht = geschlecht;
    }

    public void setGeburtsdatum(LocalDate geburtsdatum) { this.geburtsdatum = geburtsdatum; }
    public void setPassnummer(String passnummer) { this.passnummer = passnummer == null || passnummer.isBlank() ? null : passnummer.trim(); }

    public String getNation() { return nation; }

    /** Nimmt das Kürzel nach IOC oder ISO (GER oder DE) und speichert das nach IOC. Leer löscht. */
    public void setNation(String kuerzel) {
        if (kuerzel == null || kuerzel.isBlank()) {
            this.nation = null;
            return;
        }
        this.nation = de.apollon.domain.model.Nationen.zu(kuerzel).map(de.apollon.domain.model.Nationen.Nation::ioc)
                .orElseThrow(() -> new IllegalArgumentException("Welches Land ist mit „" + kuerzel.trim()
                        + "“ gemeint? Bitte das Kürzel nach IOC angeben, zum Beispiel GER, AUT oder SUI."));
    }
    public void setVerein(Verein verein) { this.verein = verein; }

    public void gestartet(String bogen, LocalDate am) {
        this.bogenart = bogen;
        if (zuletztAm == null || am.isAfter(zuletztAm)) this.zuletztAm = am;
    }

    public Dubletten.Person person() {
        return new Dubletten.Person(vorname, nachname, geburtsdatum, passnummer);
    }

    public Long getId() { return id; }
    public String getVorname() { return vorname; }
    public String getNachname() { return nachname; }
    public Geschlecht getGeschlecht() { return geschlecht; }
    public LocalDate getGeburtsdatum() { return geburtsdatum; }
    public String getPassnummer() { return passnummer; }
    public Verein getVerein() { return verein; }
    public String getBogenart() { return bogenart; }
    public LocalDate getZuletztAm() { return zuletztAm; }
    public String vereinsname() { return verein == null ? null : verein.getName(); }
}
