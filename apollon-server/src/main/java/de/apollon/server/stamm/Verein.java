package de.apollon.server.stamm;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Verein als dauerhafte Stammdaten über alle Turniere. */
@Entity
public class Verein {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String vereinsnummer;

    private String landesverband;

    protected Verein() {
    }

    public Verein(String name) {
        this.name = name.trim();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getVereinsnummer() { return vereinsnummer; }
    public String getLandesverband() { return landesverband; }
}
