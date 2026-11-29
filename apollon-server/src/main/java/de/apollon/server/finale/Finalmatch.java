package de.apollon.server.finale;

import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** Ein Match im Finalbaum einer Klasse (Wizard 7). Runde 0 ist das Match um Platz 3. */
@Entity
public class Finalmatch {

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
    private int runde;

    @Column(nullable = false)
    private int nummer;

    private Integer scheibe;

    @Column(name = "setz_a")
    private Integer setzA;

    @Column(name = "setz_b")
    private Integer setzB;

    @ManyToOne
    @JoinColumn(name = "teilnehmer_a")
    private Teilnehmer teilnehmerA;

    @ManyToOne
    @JoinColumn(name = "teilnehmer_b")
    private Teilnehmer teilnehmerB;

    @Column(name = "passen_a", nullable = false)
    private String passenA = "";

    @Column(name = "passen_b", nullable = false)
    private String passenB = "";

    @Column(name = "stechen_sieger", columnDefinition = "CHAR(1)")
    private Character stechenSieger;

    @Column(columnDefinition = "CHAR(1)")
    private Character sieger;

    @Version
    private int version;

    protected Finalmatch() {
    }

    public Finalmatch(Turnier turnier, Klasse klasse, int runde, int nummer, Integer scheibe) {
        this.turnier = turnier;
        this.klasse = klasse;
        this.runde = runde;
        this.nummer = nummer;
        this.scheibe = scheibe;
    }

    public void setA(Teilnehmer t, Integer setz) { this.teilnehmerA = t; this.setzA = setz; }
    public void setB(Teilnehmer t, Integer setz) { this.teilnehmerB = t; this.setzB = setz; }

    public void setPassen(List<Integer> a, List<Integer> b, Seite stechen) {
        this.passenA = text(a);
        this.passenB = text(b);
        this.stechenSieger = stechen == null ? null : stechen.name().charAt(0);
    }

    public void scheibeSetzen(Integer scheibe) { this.scheibe = scheibe; }

    public void setSieger(Seite s) { this.sieger = s == null ? null : s.name().charAt(0); }

    public boolean begonnen() {
        return !passenA.isEmpty() || sieger != null;
    }

    public Teilnehmer siegerTeilnehmer() {
        if (sieger == null) return null;
        return sieger == 'A' ? teilnehmerA : teilnehmerB;
    }

    public Teilnehmer verliererTeilnehmer() {
        if (sieger == null) return null;
        return sieger == 'A' ? teilnehmerB : teilnehmerA;
    }

    private static String text(List<Integer> l) {
        return l.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    static List<Integer> liste(String s) {
        return s.isEmpty() ? List.of() : Arrays.stream(s.split(",")).map(Integer::valueOf).toList();
    }

    public Long getId() { return id; }
    public Klasse getKlasse() { return klasse; }
    public int getRunde() { return runde; }
    public int getNummer() { return nummer; }
    public Integer getScheibe() { return scheibe; }
    public Integer getSetzA() { return setzA; }
    public Integer getSetzB() { return setzB; }
    public Teilnehmer getTeilnehmerA() { return teilnehmerA; }
    public Teilnehmer getTeilnehmerB() { return teilnehmerB; }
    public List<Integer> getPassenA() { return liste(passenA); }
    public List<Integer> getPassenB() { return liste(passenB); }
    public Seite getStechenSieger() { return stechenSieger == null ? null : Seite.valueOf(String.valueOf(stechenSieger)); }
    public Seite getSieger() { return sieger == null ? null : Seite.valueOf(String.valueOf(sieger)); }
    public int getVersion() { return version; }
}
