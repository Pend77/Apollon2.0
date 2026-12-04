package de.apollon.server.ergebnis;

import de.apollon.server.teilnehmer.Teilnehmer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

/** Ergebnis eines Teilnehmers in einer Distanz (Wizard 5). */
@Entity
public class Ergebnis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teilnehmer_id")
    private Teilnehmer teilnehmer;

    @Column(nullable = false)
    private int distanz;

    @Column(nullable = false)
    private int ringe;

    @Column(nullable = false)
    private int zaehler1;

    @Column(nullable = false)
    private int zaehler2;

    /** Dritter Zähler der Gleichstandsregel (07 B3), beim DSB 0. */
    @Column(nullable = false)
    private int zaehler3;

    /** Pfeile der Distanz, kommagetrennt. null = nur Summen eingegeben. */
    private String pfeile;

    /** Werte vom Kontroll-Zettel, am Laptop erfasst. Nur bei elektronischer Erfassung (Pfeile) nötig. */
    @Column(name = "zettel_ringe") private Integer zettelRinge;
    @Column(name = "zettel_zaehler1") private Integer zettelZaehler1;
    @Column(name = "zettel_zaehler2") private Integer zettelZaehler2;
    @Column(name = "zettel_zaehler3") private Integer zettelZaehler3;
    @Column(name = "zettel_von") private String zettelVon;
    @Column(name = "zettel_am") private LocalDateTime zettelAm;

    @Column(name = "erfasst_von")
    private String erfasstVon;

    @Column(name = "erfasst_am", nullable = false)
    private LocalDateTime erfasstAm;

    /** Zwei Tablets auf derselben Scheibe: wer zuletzt speichert, bekommt eine Meldung statt still zu überschreiben. */
    @Version
    private int version;

    protected Ergebnis() {
    }

    public Ergebnis(Teilnehmer teilnehmer, int distanz, de.apollon.domain.model.Ergebnis wert, String von) {
        this.teilnehmer = teilnehmer;
        this.distanz = distanz;
        setzen(wert, von);
    }

    public void setzen(de.apollon.domain.model.Ergebnis wert, String von) {
        this.ringe = wert.ringe();
        this.zaehler1 = wert.zaehler1();
        this.zaehler2 = wert.zaehler2();
        this.zaehler3 = wert.zaehler3();
        this.erfasstVon = von;
        this.erfasstAm = LocalDateTime.now();
    }

    public void setzePfeile(java.util.List<String> liste, de.apollon.domain.model.Ergebnis wert, String von) {
        setzen(wert, von);
        this.pfeile = String.join(",", liste);
    }

    /** Summen-Eingabe: Pfeile gibt es dann nicht. */
    public void ohnePfeile() {
        this.pfeile = null;
    }

    public java.util.List<String> pfeile() {
        if (pfeile == null) return null;
        return pfeile.isEmpty() ? java.util.List.of() : java.util.List.of(pfeile.split(","));
    }

    /** Fertig, wenn nur Summen erfasst wurden oder alle Pfeile der Distanz da sind. */
    public boolean fertig(int pfeileProDistanz) {
        return pfeile == null || pfeile().size() >= pfeileProDistanz;
    }

    public void zettelSetzen(de.apollon.domain.model.Ergebnis z, String von) {
        this.zettelRinge = z.ringe();
        this.zettelZaehler1 = z.zaehler1();
        this.zettelZaehler2 = z.zaehler2();
        this.zettelZaehler3 = z.zaehler3();
        this.zettelVon = von;
        this.zettelAm = LocalDateTime.now();
    }

    public de.apollon.domain.model.Ergebnis zettel() {
        return zettelRinge == null ? null : new de.apollon.domain.model.Ergebnis(zettelRinge, zettelZaehler1,
                zettelZaehler2, zettelZaehler3 == null ? 0 : zettelZaehler3);
    }

    /** Kontrolle nötig, wenn elektronisch Pfeil für Pfeil erfasst wurde. */
    public boolean braucheZettel() {
        return pfeile != null;
    }

    public de.apollon.domain.model.Ergebnis wert() {
        return new de.apollon.domain.model.Ergebnis(ringe, zaehler1, zaehler2, zaehler3);
    }

    public Long getId() { return id; }
    public Teilnehmer getTeilnehmer() { return teilnehmer; }
    public int getDistanz() { return distanz; }
    public int getVersion() { return version; }
    public LocalDateTime getErfasstAm() { return erfasstAm; }
    public String getErfasstVon() { return erfasstVon; }
}
