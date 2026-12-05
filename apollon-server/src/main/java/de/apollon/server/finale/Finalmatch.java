package de.apollon.server.finale;

import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.server.teilnehmer.Mannschaft;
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

    /** EINZEL, MANNSCHAFT oder MIXED. Beim Mixed ist die Klasse die der Männer derselben Bogenart und Altersklasse. */
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(nullable = false)
    private Wettbewerb wettbewerb = Wettbewerb.EINZEL;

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

    @ManyToOne
    @JoinColumn(name = "mannschaft_a")
    private Mannschaft mannschaftA;

    @ManyToOne
    @JoinColumn(name = "mannschaft_b")
    private Mannschaft mannschaftB;

    /** Pfeile im Stechen je Teammitglied (SpO 6.5.3.3.8), z. B. "10,9,8". Beim Einzel leer. */
    @Column(name = "stechen_a", nullable = false)
    private String stechenA = "";

    @Column(name = "stechen_b", nullable = false)
    private String stechenB = "";

    /** Erste Passe eingetragen (07 C4). */
    @Column(name = "begonnen_am")
    private java.time.LocalDateTime begonnenAm;

    /** Sieger feststand, auch bei Freilos (07 C4). */
    @Column(name = "entschieden_am")
    private java.time.LocalDateTime entschiedenAm;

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

    public Finalmatch(Turnier turnier, Klasse klasse, Wettbewerb wettbewerb, int runde, int nummer, Integer scheibe) {
        this(turnier, klasse, runde, nummer, scheibe);
        this.wettbewerb = wettbewerb;
    }

    public void setA(Mannschaft m, Integer setz) { this.mannschaftA = m; this.setzA = setz; }
    public void setB(Mannschaft m, Integer setz) { this.mannschaftB = m; this.setzB = setz; }

    /** Übernimmt Sieger oder Verlierer von {@code von} auf die Seite {@code seite}. null leert die Seite. */
    public void uebernehmen(Seite seite, Finalmatch von, boolean sieger) {
        boolean a = von != null && (von.getSieger() == Seite.A) == sieger;
        Teilnehmer t = von == null ? null : a ? von.teilnehmerA : von.teilnehmerB;
        Mannschaft m = von == null ? null : a ? von.mannschaftA : von.mannschaftB;
        Integer setz = von == null ? null : a ? von.setzA : von.setzB;
        if (seite == Seite.A) { teilnehmerA = t; mannschaftA = m; setzA = setz; }
        else { teilnehmerB = t; mannschaftB = m; setzB = setz; }
    }

    public boolean hatA() { return teilnehmerA != null || mannschaftA != null; }
    public boolean hatB() { return teilnehmerB != null || mannschaftB != null; }

    public void setStechenPfeile(List<Integer> a, List<Integer> b) {
        this.stechenA = a == null ? "" : text(a);
        this.stechenB = b == null ? "" : text(b);
    }

    public void setA(Teilnehmer t, Integer setz) { this.teilnehmerA = t; this.setzA = setz; }
    public void setB(Teilnehmer t, Integer setz) { this.teilnehmerB = t; this.setzB = setz; }

    public void setPassen(List<Integer> a, List<Integer> b, Seite stechen) {
        this.passenA = text(a);
        this.passenB = text(b);
        if (begonnenAm == null && (!this.passenA.isEmpty() || !this.passenB.isEmpty())) begonnenAm = java.time.LocalDateTime.now().withNano(0);
        this.stechenSieger = stechen == null ? null : stechen.name().charAt(0);
    }

    public void scheibeSetzen(Integer scheibe) { this.scheibe = scheibe; }

    public void setSieger(Seite s) {
        if (s == null) entschiedenAm = null;
        else if (sieger == null || sieger != s.name().charAt(0)) entschiedenAm = java.time.LocalDateTime.now().withNano(0);
        this.sieger = s == null ? null : s.name().charAt(0);
    }

    public boolean begonnen() {
        return !passenA.isEmpty() || sieger != null;
    }

    public Mannschaft siegerMannschaft() {
        if (sieger == null) return null;
        return sieger == 'A' ? mannschaftA : mannschaftB;
    }

    public Mannschaft verliererMannschaft() {
        if (sieger == null) return null;
        return sieger == 'A' ? mannschaftB : mannschaftA;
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
    public Wettbewerb getWettbewerb() { return wettbewerb; }
    public Mannschaft getMannschaftA() { return mannschaftA; }
    public Mannschaft getMannschaftB() { return mannschaftB; }
    public List<Integer> getStechenA() { return liste(stechenA); }
    public List<Integer> getStechenB() { return liste(stechenB); }
    public int getVersion() { return version; }
    public java.time.LocalDateTime getBegonnenAm() { return begonnenAm; }
    public java.time.LocalDateTime getEntschiedenAm() { return entschiedenAm; }
}
