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

    @jakarta.persistence.Column(name = "fest_verein")
    private String festVerein;

    /**
     * TEAM = gemeldete oder automatische Mannschaft, MIXED = Mixed-Team (Frau und Mann), automatisch oder von Hand,
     * FUENFER = Mixed Mannschaft des DFBV aus 5 Schützen verschiedener Klassen (14 M19).
     */
    public enum Art { TEAM, MIXED, FUENFER }

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(nullable = false)
    private Art art = Art.TEAM;

    /** Stechen und Los für die Setzliste im Mannschafts- oder Mixed-Finale, wie beim Teilnehmer. */
    @Column(nullable = false)
    private int stechen;

    @Column(nullable = false)
    private int los;

    @Column(name = "gleichstand_ringe")
    private Integer gleichstandRinge;

    @Column(name = "gleichstand_zaehler1")
    private Integer gleichstandZaehler1;

    @Column(name = "gleichstand_zaehler2")
    private Integer gleichstandZaehler2;

    @Column(name = "gleichstand_zaehler3")
    private Integer gleichstandZaehler3;

    /** true, wenn in Wizard 6 gebildet (Vereinsmannschaft oder Mixed-Team), false = von Hand. */
    @Column(nullable = false)
    private boolean automatisch;

    /** Automatisch nach den Klassengruppen aus W1 gebildet (14 M11). Ältere stehen in einer Liste je Bogen. */
    @Column(name = "je_klasse", nullable = false)
    private boolean jeKlasse;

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

    /** Vereinsmannschaft aus den Besten eines Vereins, gewertet in der Mannschaftsklasse (14 M11). */
    public static Mannschaft vereinsmannschaft(Turnier turnier, Klasse mannschaftsklasse, String name, Verein verein,
                                               List<Teilnehmer> mitglieder) {
        Mannschaft m = new Mannschaft(turnier, mannschaftsklasse, name, verein, true, mitglieder);
        m.jeKlasse = true;
        return m;
    }

    /** Dieselbe Mannschaft in der zweiten Runde (14 M20). */
    public Mannschaft fuerZweiteRunde(Turnier zweite, Klasse k, List<Teilnehmer> mitglieder) {
        Mannschaft m = new Mannschaft(zweite, k, name, verein, automatisch, mitglieder);
        m.art = art;
        m.jeKlasse = jeKlasse;
        return m;
    }

    public boolean isJeKlasse() { return jeKlasse; }

    /**
     * Mixed-Team aus einer Frau und einem Mann (SpO 6.5.3.3.2).
     *
     * @param automatisch in Wizard 6 gebildet. Von Hand gebildete Teams bleiben beim Neubilden (07 H1)
     */
    public static Mannschaft mixed(Turnier turnier, Klasse klasse, String name, Verein verein, boolean automatisch,
                                   List<Teilnehmer> paar) {
        Mannschaft m = new Mannschaft(turnier, klasse, name, verein, automatisch, paar);
        m.art = Art.MIXED;
        return m;
    }

    /** Mixed Mannschaft des DFBV (7.1.2). Sie gehört zu keinem Verein, die Klasse ist die des ersten Mitglieds. */
    public static Mannschaft fuenfer(Turnier turnier, String name, List<Teilnehmer> mitglieder) {
        Mannschaft m = new Mannschaft(turnier, mitglieder.get(0).getKlasse(), name, null, false, mitglieder);
        m.art = Art.FUENFER;
        return m;
    }

    public void gleichstandBezugSetzen(de.apollon.domain.model.Ergebnis summe) {
        this.gleichstandRinge = summe == null ? null : summe.ringe();
        this.gleichstandZaehler1 = summe == null ? null : summe.zaehler1();
        this.gleichstandZaehler2 = summe == null ? null : summe.zaehler2();
        this.gleichstandZaehler3 = summe == null ? null : summe.zaehler3();
    }

    /** true, wenn Stechen oder Los gesetzt sind, aber für eine andere Summe als die aktuelle. */
    public boolean gleichstandUeberholt(de.apollon.domain.model.Ergebnis aktuell) {
        if (stechen == 0 && los == 0) return false;
        if (gleichstandRinge == null) return false;
        return aktuell == null || aktuell.ringe() != gleichstandRinge || aktuell.zaehler1() != gleichstandZaehler1
                || aktuell.zaehler2() != gleichstandZaehler2
                || aktuell.zaehler3() != (gleichstandZaehler3 == null ? 0 : gleichstandZaehler3);
    }

    public Art getArt() { return art; }
    public int getStechen() { return stechen; }
    public void setStechen(int stechen) { this.stechen = stechen; }
    public int getLos() { return los; }
    public void setLos(int los) { this.los = los; }

    public void mitgliedEntfernen(Teilnehmer t) {
        mitglieder.removeIf(m -> m.getId().equals(t.getId()));
    }

    public Long getId() { return id; }
    public Klasse getKlasse() { return klasse; }
    public String getName() { return name; }
    public Verein getVerein() { return verein; }

    /** Klasse für Listen. Bei World Archery im Parcours mischt eine Mannschaft die Bogenarten, dann steht hier z. B. „Herren“. */
    public String klassenname() {
        return art != Art.TEAM ? klasse.getName()
                : turnier.regeln().mannschaftsname(turnier.runde(), klasse.kennung(), klasse.getName());
    }

    /** Name des Vereins, nach dem Abschluss der von damals (14 M4). */
    public String vereinsname() { return festVerein != null ? festVerein : verein == null ? null : verein.getName(); }

    public void festhalten() {
        if (festVerein == null && verein != null) festVerein = verein.getName();
    }
    public boolean isAutomatisch() { return automatisch; }
    public List<Teilnehmer> getMitglieder() { return List.copyOf(mitglieder); }
}
