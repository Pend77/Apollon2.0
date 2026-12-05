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

    /** true, wenn beim Aushang alle Ergebnisse der Liste amtlich waren (07 D1). Nur dann beginnt die Einspruchsfrist. */
    @Column(nullable = false)
    private boolean amtlich;

    protected Aushang() {
    }

    Aushang(long turnierId, Integer durchgang, LocalDateTime zeitpunkt, String geraet, boolean amtlich) {
        this.amtlich = amtlich;
        this.turnierId = turnierId;
        this.durchgang = durchgang;
        this.zeitpunkt = zeitpunkt;
        this.geraet = geraet;
    }

    public Integer getDurchgang() { return durchgang; }
    public LocalDateTime getZeitpunkt() { return zeitpunkt; }
    public String getGeraet() { return geraet; }
    public boolean isAmtlich() { return amtlich; }
}
