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

    /** Summe, wie sie auf dem Zettel steht, und die Pfeile des Zettels, falls eingetippt (07 D1). zettelRinge ist die gültige Summe. */
    @Column(name = "zettel_summe") private Integer zettelSumme;
    @Column(name = "zettel_pfeile") private String zettelPfeile;
    @Column(name = "unterschrift_schuetze", nullable = false) private boolean unterschriftSchuetze;
    @Column(name = "unterschrift_schreiber", nullable = false) private boolean unterschriftSchreiber;
    @Column(nullable = false) private boolean beanstandet;
    /** Werte des Tablets, bevor der Zettel sie ersetzt hat. Nur zur Anzeige im Büro. */
    @Column(name = "tablet_ringe") private Integer tabletRinge;
    @Column(name = "tablet_zaehler1") private Integer tabletZaehler1;
    @Column(name = "tablet_zaehler2") private Integer tabletZaehler2;
    @Column(name = "tablet_zaehler3") private Integer tabletZaehler3;
    /**
     * Am Laptop aus dem Zettel angelegt, ohne dass ein Tablet etwas geschickt hat (09 K4). Kommt später ein Tablet-Wert,
     * steht er nur in tablet_* zum Vergleich, das Ergebnis bleibt der Zettel.
     */
    @Column(name = "ohne_tablet", nullable = false) private boolean ohneTablet;
    /** Hinweis aus der Übernahme alter Daten (V26), verschwindet mit dem nächsten Zettel. */
    @Column(name = "zettel_hinweis") private String zettelHinweis;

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

    public de.apollon.domain.model.Ergebnis wert() {
        return new de.apollon.domain.model.Ergebnis(ringe, zaehler1, zaehler2, zaehler3);
    }

    public Long getId() { return id; }
    public Teilnehmer getTeilnehmer() { return teilnehmer; }
    public int getDistanz() { return distanz; }
    public int getVersion() { return version; }
    public LocalDateTime getErfasstAm() { return erfasstAm; }
    public String getErfasstVon() { return erfasstVon; }

    // ---- Papierzettel führt (07 D1)

    /** Status nach Zettel, Unterschriften und Beanstandung. */
    public de.apollon.domain.zettel.Ergebnisstatus status() {
        return de.apollon.domain.zettel.Ergebnisstatus.ermittle(zettelRinge != null, unterschriftSchuetze,
                unterschriftSchreiber, beanstandet);
    }

    /** Zettel neu erfassen: Werte und Unterschriften des Zettels entfallen, das Ergebnis bleibt bis zum neuen Zettel. */
    public void zettelVerwerfen() {
        zettelRinge = null;
        zettelZaehler1 = null;
        zettelZaehler2 = null;
        zettelZaehler3 = null;
        zettelSumme = null;
        zettelPfeile = null;
        zettelVon = null;
        zettelAm = null;
        unterschriftSchuetze = false;
        unterschriftSchreiber = false;
    }

    /** Summe und Pfeile, wie sie auf dem Zettel stehen. */
    public void zettelRohSetzen(Integer summe, java.util.List<String> pfeile) {
        this.zettelSumme = summe;
        this.zettelPfeile = pfeile == null || pfeile.isEmpty() ? null : String.join(",", pfeile);
        this.zettelHinweis = null;
    }

    public java.util.List<String> zettelPfeile() {
        return zettelPfeile == null ? null : java.util.List.of(zettelPfeile.split(","));
    }

    public Integer getZettelSumme() { return zettelSumme; }

    /** Merkt sich die Werte des Tablets, bevor der Zettel sie zum ersten Mal ersetzt. */
    public void tabletMerken() {
        if (tabletRinge != null) return;
        tabletRinge = ringe;
        tabletZaehler1 = zaehler1;
        tabletZaehler2 = zaehler2;
        tabletZaehler3 = zaehler3;
    }

    /** Ergebnis aus dem Zettel ohne Tablet (09 K4). */
    public static Ergebnis ausZettel(Teilnehmer teilnehmer, int distanz, de.apollon.domain.model.Ergebnis wert, String von) {
        Ergebnis e = new Ergebnis(teilnehmer, distanz, wert, von);
        e.ohneTablet = true;
        return e;
    }

    /** Am Laptop aus dem Zettel angelegt, auch wenn das Tablet inzwischen nachgetragen hat. */
    public boolean isAusZettel() {
        return ohneTablet;
    }

    /** true, solange kein Tablet einen Wert geschickt hat. */
    public boolean isOhneTablet() {
        return ohneTablet && tabletRinge == null;
    }

    /** Ein Tablet schickt nach dem Zettel doch noch Werte. Sie stehen nur zum Vergleich da, das Ergebnis bleibt (09 K4). */
    public void tabletNachtragen(de.apollon.domain.model.Ergebnis wert) {
        tabletRinge = wert.ringe();
        tabletZaehler1 = wert.zaehler1();
        tabletZaehler2 = wert.zaehler2();
        tabletZaehler3 = wert.zaehler3();
    }

    /** Was das Tablet erfasst hatte. Ohne Ersatz durch den Zettel das aktuelle Ergebnis, ohne Tablet null. */
    public de.apollon.domain.model.Ergebnis tablet() {
        if (isOhneTablet()) return null;
        return tabletRinge == null ? wert()
                : new de.apollon.domain.model.Ergebnis(tabletRinge, tabletZaehler1, tabletZaehler2, tabletZaehler3);
    }

    public void unterschriften(boolean schuetze, boolean schreiber) {
        this.unterschriftSchuetze = schuetze;
        this.unterschriftSchreiber = schreiber;
    }

    public void beanstanden(boolean ja) {
        this.beanstandet = ja;
    }

    public boolean isUnterschriftSchuetze() { return unterschriftSchuetze; }
    public boolean isUnterschriftSchreiber() { return unterschriftSchreiber; }
    public boolean isBeanstandet() { return beanstandet; }
    public String getZettelHinweis() { return zettelHinweis; }
}
