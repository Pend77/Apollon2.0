package de.apollon.server.stamm;

import de.apollon.domain.model.Altersklasse;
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

/** Höhermeldung eines Schützen für ein Sportjahr (SpO 0.7.1.1). Gehört zum Schützenstamm. */
@Entity
public class Hoehermeldung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "schuetze_id")
    private Schuetze schuetze;

    @Column(nullable = false)
    private int sportjahr;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Altersklasse altersklasse;

    protected Hoehermeldung() {
    }

    public Hoehermeldung(Schuetze schuetze, int sportjahr, Altersklasse altersklasse) {
        this.schuetze = schuetze;
        this.sportjahr = sportjahr;
        this.altersklasse = altersklasse;
    }

    public Long getId() { return id; }
    public Schuetze getSchuetze() { return schuetze; }
    public int getSportjahr() { return sportjahr; }
    public Altersklasse getAltersklasse() { return altersklasse; }
    public void setAltersklasse(Altersklasse altersklasse) { this.altersklasse = altersklasse; }
}
