package de.apollon.domain.regelwerk.dbsv;

import de.apollon.domain.model.Ergebnisvergleich;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.wertung.Gleichstandsfall;
import de.apollon.domain.wertung.Gleichstandspruefung;
import de.apollon.domain.wertung.Wertungseintrag;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finale im Feld, Wald, FeWa und 3D über alle Bogenklassen (DBSV WKO 7.5, 8.6, 9.5, 10.8). Startberechtigt sind
 * U18 bis Ü65. Gesetzt wird nach dem Ergebnis mal Bogenfaktor, bei Frauen zusätzlich mal 1,1. Die Paarung
 * 1-16, 9-8, 5-12, 13-4, 3-14, 11-6, 7-10, 15-2 ist dieselbe wie im 1/8-Finale der {@link
 * de.apollon.domain.finale.Finaltabelle}. Das Match selbst wird ungewichtet gewertet.
 */
public final class DbsvFinale {

    /** Höchstens die 16 Besten (WKO 7.5.1). */
    public static final int GROESSE = 16;

    /** Faktor für Frauen (WKO 7.5.1). */
    public static final BigDecimal FRAUEN = new BigDecimal("1.1");

    /** Bogenfaktoren aus der Tabelle in WKO 7.5.1, 8.6.1, 9.5 und 10.8.1. */
    public static final Map<String, BigDecimal> FAKTOREN = Map.of(
            DbsvRegelwerk.CU, new BigDecimal("0.67"),
            DbsvRegelwerk.RC, new BigDecimal("0.70"),
            DbsvRegelwerk.CB, new BigDecimal("0.75"),
            DbsvRegelwerk.BB, new BigDecimal("0.75"),
            DbsvRegelwerk.JB, new BigDecimal("0.80"),
            DbsvRegelwerk.LB, new BigDecimal("0.90"),
            DbsvRegelwerk.PB, BigDecimal.ONE,
            DbsvRegelwerk.KB, BigDecimal.ONE);

    private static final Set<String> STARTBERECHTIGT = Set.of(DbsvRegelwerk.U18, DbsvRegelwerk.U21,
            DbsvRegelwerk.ALLGEMEIN, DbsvRegelwerk.UE50, DbsvRegelwerk.UE65);

    private DbsvFinale() {
    }

    /** Ergebnis mal Bogenfaktor, bei Frauen mal 1,1, auf zwei Stellen gerundet. */
    public static BigDecimal gewichtet(int ringe, String bogenklasse, Geschlecht geschlecht) {
        BigDecimal f = FAKTOREN.get(bogenklasse);
        if (f == null) throw new IllegalArgumentException("Für den Bogen " + bogenklasse + " gibt es keinen Faktor.");
        BigDecimal w = BigDecimal.valueOf(ringe).multiply(f);
        if (geschlecht == Geschlecht.WEIBLICH) w = w.multiply(FRAUEN);
        return w.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Größe des Finalfelds: die besten 16 (WKO 7.5.1). Annahme: Bei weniger Startberechtigten die größte volle
     * Größe (8 oder 4) wie beim Vorschlag des DSB, unter 4 kein Finale. Die WKO regelt das nicht.
     */
    public static int groesse(int startberechtigte) {
        return de.apollon.domain.finale.Finaltabelle.vorschlag(GROESSE, startberechtigte, List.of(4, 8, 16));
    }

    /** U18 bis Ü65 schießen das Finale (WKO 7.5). */
    public static boolean startberechtigt(String altersgruppe) {
        return STARTBERECHTIGT.contains(altersgruppe);
    }

    /** Ein Schütze für die Setzliste. */
    public record Eintrag(String id, int ringe, String bogenklasse, String altersgruppe, Geschlecht geschlecht) {
        public BigDecimal wert() {
            return gewichtet(ringe, bogenklasse, geschlecht);
        }
    }

    /** Ein startberechtigter Schütze mit Ergebnis, Zählern und den Entscheidungen aus W6. */
    public record Bewerber(Eintrag eintrag, Wertungseintrag wertung) {
    }

    /**
     * Reihenfolge vor Stechen und Los: gewichtetes Ergebnis (WKO 7.5.1), dann das ungewichtete, dann die Zähler der
     * Runde (WKO 7.4.5). Vom Anwender bestätigt: Die WKO regelt nicht, was bei gleichem gewichtetem Ergebnis gilt (04 Nr. 92).
     */
    private static Comparator<Bewerber> ohneEntscheidung(Ergebnisvergleich vergleich) {
        return Comparator.comparing((Bewerber b) -> b.eintrag().wert()).reversed()
                .thenComparing((a, b) -> vergleich.vergleiche(b.wertung().ergebnis(), a.wertung().ergebnis()));
    }

    /** Setzliste mit Stechen und Los. Wer danach noch gleich ist, bleibt in der Reihenfolge der Eingabe. */
    public static List<Bewerber> setzliste(List<Bewerber> alle, Ergebnisvergleich vergleich) {
        return alle.stream().sorted(ohneEntscheidung(vergleich)
                        .thenComparing(Comparator.comparingInt((Bewerber b) -> b.wertung().stechen()).reversed())
                        .thenComparing(Comparator.comparingInt((Bewerber b) -> b.wertung().los()).reversed()))
                .limit(GROESSE).toList();
    }

    /**
     * Wer ist völlig gleich? Vom Anwender bestätigt (04 Nr. 92), die WKO regelt es nicht: Liegen Gleiche an der Grenze des
     * Finalfelds, stechen sie wie im Match mit einem Pfeil auf die weiteste Entfernung, bei gleichen Ringen
     * entscheidet der Abstand zur Mitte (WKO 7.5.3, 8.6.3). Innerhalb des Felds entscheidet das Los über die
     * Setzposition.
     */
    public static List<Gleichstandsfall> gleichstaende(List<Bewerber> alle, Ergebnisvergleich vergleich, int groesse) {
        List<Gleichstandsfall> faelle = new ArrayList<>();
        Comparator<Bewerber> ordnung = ohneEntscheidung(vergleich);
        List<Bewerber> sortiert = alle.stream().sorted(ordnung).toList();
        for (int i = 0, j; i < Math.min(groesse, sortiert.size()); i = j) {
            j = i + 1;
            while (j < sortiert.size() && ordnung.compare(sortiert.get(i), sortiert.get(j)) == 0) j++;
            List<Wertungseintrag> gruppe = sortiert.subList(i, j).stream().map(Bewerber::wertung).toList();
            if (j > groesse) {
                int plaetze = groesse - i;
                List<Wertungseintrag> weiter = gruppe.stream().filter(e -> e.stechen() == Gleichstandspruefung.WEITER).toList();
                boolean erledigt = gruppe.stream().allMatch(e -> e.stechen() > 0) && weiter.size() == plaetze;
                faelle.add(new Gleichstandsfall(Gleichstandsfall.Art.STECHEN, gruppe, erledigt, plaetze));
                gruppe = erledigt ? weiter : List.of();
            }
            if (gruppe.size() > 1) {
                boolean gelost = gruppe.stream().allMatch(e -> e.los() > 0)
                        && gruppe.stream().map(Wertungseintrag::los).distinct().count() == gruppe.size();
                faelle.add(new Gleichstandsfall(Gleichstandsfall.Art.LOS, gruppe, gelost));
            }
        }
        return faelle;
    }

    /**
     * Setzliste: startberechtigte Schützen nach dem gewichteten Ergebnis, höchstens 16. Bei gleichem Wert zuerst
     * das höhere ungewichtete Ergebnis, danach bleibt die Reihenfolge der Eingabe (Gleichstand regelt W6).
     */
    public static List<Eintrag> setzliste(List<Eintrag> alle) {
        return alle.stream().filter(e -> startberechtigt(e.altersgruppe()))
                .sorted(Comparator.comparing(Eintrag::wert).thenComparingInt(Eintrag::ringe).reversed())
                .limit(GROESSE).toList();
    }
}
