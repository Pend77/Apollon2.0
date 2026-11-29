package de.apollon.server.ergebnis;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Jede Korrektur eines gespeicherten Ergebnisses wird festgehalten (ersetzt das Kontrollfeld ohne Spur). */
@Entity
@Table(name = "ergebnis_protokoll")
public class ErgebnisProtokoll {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ergebnis_id", nullable = false)
    private long ergebnisId;

    @Column(name = "alt_ringe") private Integer altRinge;
    @Column(name = "alt_zaehler1") private Integer altZaehler1;
    @Column(name = "alt_zaehler2") private Integer altZaehler2;
    @Column(name = "neu_ringe") private Integer neuRinge;
    @Column(name = "neu_zaehler1") private Integer neuZaehler1;
    @Column(name = "neu_zaehler2") private Integer neuZaehler2;

    @Column(name = "geaendert_von")
    private String geaendertVon;

    @Column(name = "geaendert_am", nullable = false)
    private LocalDateTime geaendertAm;

    protected ErgebnisProtokoll() {
    }

    public ErgebnisProtokoll(long ergebnisId, de.apollon.domain.model.Ergebnis alt, de.apollon.domain.model.Ergebnis neu, String von) {
        this.ergebnisId = ergebnisId;
        this.altRinge = alt == null ? null : alt.ringe();
        this.altZaehler1 = alt == null ? null : alt.zaehler1();
        this.altZaehler2 = alt == null ? null : alt.zaehler2();
        this.neuRinge = neu == null ? null : neu.ringe();
        this.neuZaehler1 = neu == null ? null : neu.zaehler1();
        this.neuZaehler2 = neu == null ? null : neu.zaehler2();
        this.geaendertVon = von;
        this.geaendertAm = LocalDateTime.now();
    }

    public long getErgebnisId() { return ergebnisId; }
    public Integer getAltRinge() { return altRinge; }
    public Integer getNeuRinge() { return neuRinge; }
    public String getGeaendertVon() { return geaendertVon; }
    public LocalDateTime getGeaendertAm() { return geaendertAm; }
}
