package de.apollon.server.protokoll;

import de.apollon.domain.protokoll.Aenderungsart;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

/**
 * Ein Eintrag im Änderungsprotokoll (07_Neue_Anforderungen A2). Unveränderlich: keine Setter, kein Löschen über die API.
 * Die Prüfsumme verkettet die Einträge eines Turniers ({@link de.apollon.domain.protokoll.Pruefkette}).
 */
@Entity
@Table(name = "aenderung")
public class Aenderung {

    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "turnier_id", nullable = false, updatable = false)
    private long turnierId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime zeitpunkt;

    @Column(updatable = false)
    private String geraet;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Aenderungsart objekt;

    @Column(name = "objekt_id", updatable = false)
    private Long objektId;

    @Column(updatable = false)
    private String betrifft;

    @Column(nullable = false, updatable = false)
    private String feld;

    @Column(updatable = false)
    private String alt;

    @Column(updatable = false)
    private String neu;

    @Column(updatable = false)
    private String grund;

    @Column(nullable = false, updatable = false)
    private String pruefsumme;

    protected Aenderung() {
    }

    Aenderung(long turnierId, LocalDateTime zeitpunkt, String geraet, Aenderungsart objekt, Long objektId, String betrifft,
              String feld, String alt, String neu, String grund, String vorgaenger) {
        this.turnierId = turnierId;
        this.zeitpunkt = zeitpunkt;
        this.geraet = geraet;
        this.objekt = objekt;
        this.objektId = objektId;
        this.betrifft = betrifft;
        this.feld = feld;
        this.alt = alt;
        this.neu = neu;
        this.grund = grund;
        this.pruefsumme = de.apollon.domain.protokoll.Pruefkette.pruefsumme(vorgaenger, kettenfelder());
    }

    /** Felder für die Prüfsumme in fester Reihenfolge. Auch die Migration V17 rechnet damit. */
    public static List<String> kettenfelder(long turnierId, LocalDateTime zeitpunkt, String geraet, String objekt, Long objektId,
                                            String betrifft, String feld, String alt, String neu, String grund) {
        return Arrays.asList(String.valueOf(turnierId), ZEIT.format(zeitpunkt), geraet, objekt,
                objektId == null ? null : String.valueOf(objektId), betrifft, feld, alt, neu, grund);
    }

    List<String> kettenfelder() {
        return kettenfelder(turnierId, zeitpunkt, geraet, objekt.name(), objektId, betrifft, feld, alt, neu, grund);
    }

    /** "281 Ringe (20/8)", gleiche Schreibweise im Dienst und in der Übernahme der alten Einträge. */
    public static String ergebnistext(Integer ringe, Integer zaehler1, Integer zaehler2) {
        if (ringe == null) return null;
        return ringe + " Ringe (" + (zaehler1 == null ? 0 : zaehler1) + "/" + (zaehler2 == null ? 0 : zaehler2) + ")";
    }

    public Long getId() { return id; }
    public long getTurnierId() { return turnierId; }
    public LocalDateTime getZeitpunkt() { return zeitpunkt; }
    public String getGeraet() { return geraet; }
    public Aenderungsart getObjekt() { return objekt; }
    public Long getObjektId() { return objektId; }
    public String getBetrifft() { return betrifft; }
    public String getFeld() { return feld; }
    public String getAlt() { return alt; }
    public String getNeu() { return neu; }
    public String getGrund() { return grund; }
    public String getPruefsumme() { return pruefsumme; }
}
