package de.apollon.server.teilnehmer;

import de.apollon.server.stamm.Verein;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;

import java.util.ArrayList;
import java.util.List;

/** Mannschaft eines Turniers. Mitglieder dürfen aus allen Durchgängen kommen (Funktionslandkarte 8.5). */
@Entity
public class Mannschaft {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "turnier_id")
    private Turnier turnier;

    @ManyToOne(optional = false)
    @JoinColumn(name = "klasse_id")
    private Klasse klasse;

    @Column(nullable = false)
    private String name;

    @ManyToOne
    @JoinColumn(name = "verein_id")
    private Verein verein;

    /** true, wenn in Wizard 6 als Vereinsmannschaft gebildet. */
    @Column(nullable = false)
    private boolean automatisch;

    @ManyToMany
    @JoinTable(name = "mannschaft_mitglied",
            joinColumns = @JoinColumn(name = "mannschaft_id"),
            inverseJoinColumns = @JoinColumn(name = "teilnehmer_id"))
    private List<Teilnehmer> mitglieder = new ArrayList<>();

    protected Mannschaft() {
    }

    public Mannschaft(Turnier turnier, Klasse klasse, String name, Verein verein, boolean automatisch,
                      List<Teilnehmer> mitglieder) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Wie heißt die Mannschaft?");
        this.turnier = turnier;
        this.klasse = klasse;
        this.name = name.trim();
        this.verein = verein;
        this.automatisch = automatisch;
        this.mitglieder = new ArrayList<>(mitglieder);
    }

    public void mitgliedEntfernen(Teilnehmer t) {
        mitglieder.removeIf(m -> m.getId().equals(t.getId()));
    }

    public Long getId() { return id; }
    public Klasse getKlasse() { return klasse; }
    public String getName() { return name; }
    public Verein getVerein() { return verein; }
    public boolean isAutomatisch() { return automatisch; }
    public List<Teilnehmer> getMitglieder() { return List.copyOf(mitglieder); }
}
