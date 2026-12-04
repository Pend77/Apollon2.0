package de.apollon.server.protokoll;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Eine ausgehängte Ergebnisliste (04_Offene_Fragen Nr. 33). Die Druckansicht fragt beim Drucken
 * "Wird diese Liste ausgehängt?". Ab dann brauchen Korrekturen der Startgruppe eine Begründung.
 */
@Entity
@Table(name = "aushang")
public class Aushang {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "turnier_id", nullable = false)
    private long turnierId;

    /** null = Gesamtliste */
    private Integer durchgang;

    @Column(nullable = false)
    private LocalDateTime zeitpunkt;

    private String geraet;

    protected Aushang() {
    }

    Aushang(long turnierId, Integer durchgang, LocalDateTime zeitpunkt, String geraet) {
        this.turnierId = turnierId;
        this.durchgang = durchgang;
        this.zeitpunkt = zeitpunkt;
        this.geraet = geraet;
    }

    public Integer getDurchgang() { return durchgang; }
    public LocalDateTime getZeitpunkt() { return zeitpunkt; }
    public String getGeraet() { return geraet; }
}
