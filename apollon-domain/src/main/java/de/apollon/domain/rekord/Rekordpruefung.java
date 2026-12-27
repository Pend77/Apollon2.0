package de.apollon.domain.rekord;

import de.apollon.domain.model.Ebene;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Rekordregel;
import de.apollon.domain.regelwerk.Runde;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Ist ein Ergebnis ein Rekord (07 Aufgabe F2)? Verglichen wird mit den Rekorden im Stamm, die am Turniertag gelten,
 * für jede Ebene, die W1 gewählt hat („Welche Rekorde zählen hier?“).
 * <p>
 * Regeln:
 * <ul>
 *   <li>Nur vollständige Ergebnisse zählen (07 F2 Punkt 4).</li>
 *   <li>Ob das Turnier für die Ebene zählt, sagt {@link Regelwerksdefinition#rekordMoeglich}, beim DSB Deutsche
 *       Rekorde nur bei der DM und höher (SpO 0.14).</li>
 *   <li>Nötig ist ein Ring mehr ({@link Rekordregel#mindestensMehr()}). Bei Kreis-, Bezirks- und Landesrekorden
 *       (und Vereinsrekorden) legt das Turnier je Ebene fest, ob Gleichstand zählt (04_Offene_Fragen Nr. 28).
 *       Gleichstand am selben Tag macht bei World Archery gemeinsame Halter (Book 2, Art. 5).</li>
 *   <li>Junioren dürfen beim DSB Rekorde der Herren- bzw. Damenklasse aufstellen (SpO 0.14,
 *       {@link Regelwerksdefinition#rekordAuchIn}). Die Markierung nennt dann die andere Klasse.</li>
 *   <li>Gibt es für Klasse und Ebene noch keinen Rekord, wird nichts markiert (Annahme, eine Erstaufstellung
 *       entscheidet der Verband).</li>
 *   <li>Vereinsrekorde gelten nur für Mitglieder des Vereins, der als Gebiet eingetragen ist.</li>
 * </ul>
 * Die Regel „bei voller Ringzahl mindestens ein X mehr“ (World Archery) braucht die X des alten Rekords. Der Stamm kennt
 * sie nicht, deshalb ist Gleichstand bei voller Ringzahl dort kein Rekord.
 */
public final class Rekordpruefung {

    /**
     * Eine in W1 gewählte Ebene.
     *
     * @param gebiet      Kreis, Bezirk, Land oder Verein wie im Stamm, bei Deutschland und Welt null
     * @param gleichstand true, wenn ein gleiches Ergebnis als Rekord zählt (nur Verein bis Land)
     */
    public record Wertung(Rekordebene ebene, String gebiet, boolean gleichstand) {
    }

    /** Was für alle Ergebnisse eines Turniers gleich ist. */
    public record Turnier(Regelwerk regelwerk, Runde runde, LocalDate datum, Ebene ebene, boolean meisterschaft,
                          boolean international, List<Wertung> wertungen) {
    }

    /**
     * Ein Ergebnis eines Schützen oder einer Mannschaft.
     *
     * @param distanzen   Zahl der geschossenen Durchgänge
     * @param verein      für Vereinsrekorde
     * @param vollstaendig false für Zwischenstände
     */
    public record Leistung(Klassenkennung klasse, boolean mannschaft, int distanzen, int ringe, String verein,
                           boolean vollstaendig) {
    }

    /**
     * Ein neuer Rekord.
     *
     * @param andereKlasse die Klasse des Rekords, wenn sie nicht die eigene ist (Junior in der Herrenklasse), sonst null
     * @param bisher       der bisher geltende Rekord
     * @param gleichstand  true, wenn das Ergebnis den Rekord nur einstellt
     */
    public record Markierung(Rekordebene ebene, String gebiet, Klassenkennung andereKlasse, Rekord bisher,
                             boolean gleichstand) {

        public String kuerzel() {
            return ebene.kuerzel();
        }
    }

    private Rekordpruefung() {
    }

    /** Die neuen Rekorde eines Ergebnisses, die höchste Ebene zuerst (07 F2 Punkt 3). */
    public static List<Markierung> pruefe(Turnier t, Leistung l, List<Rekord> stamm) {
        Regelwerksdefinition def = t.regelwerk().definition();
        Rekordregel regel = def.rekorde();
        if (!regel.vorhanden() || !l.vollstaendig()) return List.of();
        List<Klassenkennung> klassen = new ArrayList<>();
        klassen.add(l.klasse());
        klassen.addAll(def.rekordAuchIn(l.klasse()));
        List<Markierung> out = new ArrayList<>();
        List<Wertung> wertungen = t.wertungen().stream()
                .sorted(Comparator.comparing(Wertung::ebene).reversed()).toList();
        for (Wertung w : wertungen) {
            if (!def.rekordMoeglich(t.runde(), t.ebene(), t.meisterschaft(), t.international(), w.ebene())) continue;
            if (w.ebene() == Rekordebene.VEREIN && !gleichesGebiet(w.gebiet(), l.verein())) continue;
            for (Klassenkennung k : klassen) {
                Rekord bisher = geltend(t, w, k, l, stamm);
                if (bisher == null) continue;
                int mehr = l.ringe() - bisher.ringe();
                boolean ebeneMitEinstellung = w.ebene().ordinal() <= Rekordebene.LAND.ordinal();
                int noetig = ebeneMitEinstellung ? (w.gleichstand() ? 0 : 1) : regel.mindestensMehr();
                boolean gemeinsam = mehr == 0 && regel.gleichstandGemeinsam() && bisher.ab().equals(t.datum());
                if (mehr >= noetig || gemeinsam) {
                    out.add(new Markierung(w.ebene(), w.gebiet(), k.equals(l.klasse()) ? null : k, bisher, mehr == 0));
                }
            }
        }
        return out;
    }

    /** Neue Rekorde eines Ergebnisses mit seinen Ringen, für {@link #beste}. */
    public record Fund(List<Markierung> markierungen, int ringe) {
    }

    /** Das beste Ergebnis im Turnier je gebrochenem Rekord. */
    public static Map<Rekord.Schluessel, Integer> beste(Collection<Fund> funde) {
        Map<Rekord.Schluessel, Integer> out = new HashMap<>();
        for (Fund f : funde) f.markierungen().forEach(m -> out.merge(m.bisher().schluessel(), f.ringe(), Math::max));
        return out;
    }

    /**
     * Liegen mehrere über dem alten Rekord, trägt nur das beste Ergebnis das Kürzel, bei gleichen Ringen alle Besten
     * (04_Offene_Fragen Nr. 82). Je Rekord einzeln: Ein Junior kann den Rekord der Junioren halten, auch wenn ein
     * Herr im Rekord der Herren besser war.
     */
    public static List<Markierung> nurBeste(List<Markierung> markierungen, int ringe, Map<Rekord.Schluessel, Integer> beste) {
        return markierungen.stream().filter(m -> ringe >= beste.getOrDefault(m.bisher().schluessel(), ringe)).toList();
    }

    /** Der am Turniertag geltende Rekord für Ebene, Gebiet und Klasse, bei gemeinsamen Haltern einer davon. */
    private static Rekord geltend(Turnier t, Wertung w, Klassenkennung k, Leistung l, List<Rekord> stamm) {
        List<Rekord> passend = stamm.stream()
                .filter(r -> r.regelwerk() == t.regelwerk() && r.runde().equals(t.runde().schluessel()))
                .filter(r -> r.distanzen() == null || r.distanzen() == l.distanzen())
                .filter(r -> r.klasse().equals(k) && r.mannschaft() == l.mannschaft())
                .filter(r -> r.ebene() == w.ebene())
                .filter(r -> !mitGebiet(w.ebene()) || gleichesGebiet(r.gebiet(), w.gebiet()))
                .filter(r -> !r.ab().isAfter(t.datum()))
                .collect(Collectors.toList());
        if (passend.isEmpty()) return null;
        return Rekordbestand.geltende(passend).stream().max(Comparator.comparingInt(Rekord::ringe)).orElse(null);
    }

    private static boolean mitGebiet(Rekordebene e) {
        return e.mitGebiet() || e == Rekordebene.VEREIN;
    }

    private static boolean gleichesGebiet(String a, String b) {
        if (a == null || b == null) return false;
        return Objects.equals(Rekordliste.normal(a), Rekordliste.normal(b));
    }

    /**
     * Kurztext für Listen: Kürzel, die höchste Ebene zuerst, bei anderer Klasse mit deren Altersklasse,
     * z. B. „DR LR (Herren)“.
     */
    public static String text(List<Markierung> m) {
        return m.stream().map(x -> x.andereKlasse() == null ? x.kuerzel()
                        : x.kuerzel() + " (" + altersklasse(x) + ")")
                .collect(Collectors.joining(" "));
    }

    private static String altersklasse(Markierung m) {
        Klassenkennung k = m.andereKlasse();
        return m.bisher().regelwerk().definition().altersgruppen().stream()
                .filter(a -> a.schluessel().equals(k.altersgruppe()))
                .map(a -> a.name(k.geschlecht())).findFirst().orElse(k.altersgruppe());
    }
}
