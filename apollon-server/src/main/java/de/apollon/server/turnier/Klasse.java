package de.apollon.server.turnier;

import de.apollon.domain.klassen.Klassenschluessel;
import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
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

import java.math.BigDecimal;

/** Eine im Turnier angebotene Wettkampfklasse (Wizard 1 Schritt 5 und 7). */
@Entity
public class Klasse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "turnier_id")
    private Turnier turnier;

    /** Laufende Nummer im Turnier, bestimmt die Reihenfolge in Listen. */
    @Column(nullable = false)
    private int nummer;

    @Column(nullable = false)
    private String name;

    @Column(name = "name_mannschaft")
    private String nameMannschaft;

    @Enumerated(EnumType.STRING)
    private Bogenart bogenart;

    @Enumerated(EnumType.STRING)
    private Altersklasse altersklasse;

    @Enumerated(EnumType.STRING)
    private Geschlecht geschlecht;

    @Column(name = "spo_ziffer")
    private String spoZiffer;

    /** Obergrenze des Finalfelds im Einzel aus Wizard 1, 0 = kein Finale. Tatsächliche Größe siehe Finaltabelle.effektiv. */
    @Column(name = "final_einzel", nullable = false)
    private int finalEinzel;

    /** Vom Büro in Wizard 6 gewählte Größe. null = Vorschlag nach Teilnehmerzahl, 0 = kein Finale. */
    @Column(name = "final_festgelegt")
    private Integer finalFestgelegt;

    @Column(name = "final_mannschaft", nullable = false)
    private int finalMannschaft;

    /** Bei Meisterschaften schießt jede Klasse in einem festen Durchgang. Leer = frei wählbar. */
    private Integer durchgang;

    private BigDecimal startgeld;

    @Column(name = "quali_ringe")
    private Integer qualiRinge;

    @Column(name = "quali_anzahl")
    private Integer qualiAnzahl;

    protected Klasse() {
    }

    Klasse(Turnier turnier, int nummer, Klassenschluessel k, String spoZiffer, int finalEinzel, Integer durchgang) {
        this.durchgang = durchgang;
        this.turnier = turnier;
        this.nummer = nummer;
        this.name = k.bezeichnung();
        this.nameMannschaft = k.bezeichnung();
        this.bogenart = k.bogen();
        this.altersklasse = k.altersklasse();
        this.geschlecht = k.geschlecht();
        this.spoZiffer = spoZiffer;
        this.finalEinzel = finalEinzel;
    }

    void setMeisterschaftsdaten(BigDecimal startgeld, Integer qualiRinge, Integer qualiAnzahl) {
        this.startgeld = startgeld;
        this.qualiRinge = qualiRinge;
        this.qualiAnzahl = qualiAnzahl;
    }

    public Klassenschluessel schluessel() {
        return new Klassenschluessel(bogenart, altersklasse, geschlecht);
    }

    /** Regelwerksneutrale Kennung (07 Aufgabe B1). */
    public de.apollon.domain.regelwerk.Klassenkennung kennung() {
        return new de.apollon.domain.regelwerk.Klassenkennung(bogenart.name(), altersklasse.name(), geschlecht);
    }

    public Turnier getTurnier() { return turnier; }

    /** Gleiche Bogenklasse und Altersgruppe, Geschlecht egal (Mixed-Teams). */
    public boolean gleicheGruppe(Klasse o) {
        var a = kennung();
        var b = o.kennung();
        return a.bogenklasse().equals(b.bogenklasse()) && a.altersgruppe().equals(b.altersgruppe());
    }

    public Long getId() { return id; }
    public int getNummer() { return nummer; }
    public String getName() { return name; }
    public Bogenart getBogenart() { return bogenart; }
    public Altersklasse getAltersklasse() { return altersklasse; }
    public Geschlecht getGeschlecht() { return geschlecht; }
    public String getSpoZiffer() { return spoZiffer; }
    public int getFinalEinzel() { return finalEinzel; }
    public Integer getFinalFestgelegt() { return finalFestgelegt; }

    public void setFinalFestgelegt(Integer groesse) {
        de.apollon.domain.finale.Finaltabelle.pruefeGroesse(groesse == null ? 0 : groesse);
        this.finalFestgelegt = groesse;
    }
    public Integer getDurchgang() { return durchgang; }
    public BigDecimal getStartgeld() { return startgeld; }
    public Integer getQualiRinge() { return qualiRinge; }
    public Integer getQualiAnzahl() { return qualiAnzahl; }
}
