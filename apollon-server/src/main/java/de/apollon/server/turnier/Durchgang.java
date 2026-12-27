package de.apollon.server.turnier;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;

/** Ein Durchgang eines Turniers (Wizard 1 Schritt 3). */
@Entity
public class Durchgang {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "turnier_id")
    private Turnier turnier;

    @Column(nullable = false)
    private int nummer;

    private String titel;

    /** Titel auf dem Schießzettel. */
    @Column(name = "titel_zettel")
    private String titelZettel;

    /** Tag des Durchgangs. Meisterschaften verteilen Durchgänge auf mehrere Tage. */
    private java.time.LocalDate datum;

    private LocalDateTime startzeit;

    protected Durchgang() {
    }

    Durchgang(Turnier turnier, int nummer, String titel, java.time.LocalDate datum, java.time.LocalTime uhrzeit) {
        this.turnier = turnier;
        this.nummer = nummer;
        this.titel = titel;
        this.titelZettel = titel;
        this.datum = datum;
        this.startzeit = uhrzeit == null ? null : datum.atTime(uhrzeit);
    }

    public int getNummer() { return nummer; }
    public String getTitel() { return titel; }
    public String getTitelZettel() { return titelZettel; }
    public LocalDateTime getStartzeit() { return startzeit; }
    public java.time.LocalDate getDatum() { return datum; }

    void setTitel(String titel) {
        this.titel = titel;
        this.titelZettel = titel;
    }

    void setStartzeit(java.time.LocalDate datum, java.time.LocalTime uhrzeit) {
        this.datum = datum;
        this.startzeit = uhrzeit == null ? null : datum.atTime(uhrzeit);
    }
}
