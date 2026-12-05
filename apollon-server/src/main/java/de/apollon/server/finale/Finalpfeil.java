package de.apollon.server.finale;

import de.apollon.server.finale.Finalmatch.Quelle;
import de.apollon.server.teilnehmer.Teilnehmer;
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

/**
 * Ein Pfeil eines Finalmatches (07_Neue_Anforderungen D3), vom Tablet oder vom Zettel. Satz 0 ist das Stechen.
 * Satzsummen, Satzpunkte und Sieger rechnet der Fachkern, das Ergebnis steht als Kopie in {@link Finalmatch}.
 */
@Entity
public class Finalpfeil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "finalmatch_id")
    private Finalmatch match;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Quelle quelle;

    @Column(nullable = false, columnDefinition = "CHAR(1)")
    private Character seite;

    @Column(nullable = false)
    private int satz;

    @Column(nullable = false)
    private int pfeil;

    @Column(nullable = false)
    private String wert;

    /** Wer im Team den Pfeil geschossen hat (Kürzelfeld auf dem Finalzettel), sonst null. */
    @ManyToOne
    @JoinColumn(name = "mitglied_id")
    private Teilnehmer mitglied;

    protected Finalpfeil() {
    }

    public Finalpfeil(Finalmatch match, Quelle quelle, char seite, int satz, int pfeil, String wert, Teilnehmer mitglied) {
        this.match = match;
        this.quelle = quelle;
        this.seite = seite;
        this.satz = satz;
        this.pfeil = pfeil;
        this.wert = wert;
        this.mitglied = mitglied;
    }

    public Quelle getQuelle() { return quelle; }
    public char getSeite() { return seite; }
    public int getSatz() { return satz; }
    public int getPfeil() { return pfeil; }
    public String getWert() { return wert; }
    public Teilnehmer getMitglied() { return mitglied; }
}
