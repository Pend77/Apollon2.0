package de.apollon.server.gleichstand;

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

import java.time.LocalDateTime;

/** Protokoll einer Auslosung bei völlig gleichen Werten (Wizard 6). */
@Entity
public class Auslosung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "turnier_id")
    private Turnier turnier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "klasse_id")
    private Klasse klasse;

    @Column(name = "ausgelost_am", nullable = false)
    private LocalDateTime ausgelostAm;

    /** Lesbares Ergebnis, z. B. "1. Anna Ast, 2. Berta Busch". */
    @Column(nullable = false)
    private String ergebnis;

    @Column(nullable = false)
    private boolean wiederholung;

    protected Auslosung() {
    }

    public Auslosung(Turnier turnier, Klasse klasse, String ergebnis, boolean wiederholung) {
        this.turnier = turnier;
        this.klasse = klasse;
        this.ergebnis = ergebnis;
        this.wiederholung = wiederholung;
        this.ausgelostAm = LocalDateTime.now();
    }

    public LocalDateTime getAusgelostAm() { return ausgelostAm; }
    public String getErgebnis() { return ergebnis; }
    public boolean isWiederholung() { return wiederholung; }
}
