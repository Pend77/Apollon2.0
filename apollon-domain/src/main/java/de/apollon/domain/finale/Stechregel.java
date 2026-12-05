package de.apollon.domain.finale;

import de.apollon.domain.finale.Matchwertung.Seite;
import de.apollon.domain.wertung.Pfeilwertung;

import java.util.Comparator;
import java.util.List;

/**
 * Wer das Stechen eines Finalmatches gewinnt (07_Neue_Anforderungen D3 Punkt 3). Im Einzel schießt jede Seite einen
 * Pfeil, im Team ein Pfeil je Mitglied. Bei gleichem Ergebnis entscheidet die Angabe „näher am Zentrum“. Fehlt sie,
 * ist das Stechen nicht entschieden.
 */
public enum Stechregel {

    /**
     * Die Summe der Stechpfeile, dann der Pfeil näher am Zentrum. DSB SpO 6.4.3.2 (Einzel ein Pfeil) und
     * 6.5.3.3.8 (Team ein Pfeil je Mitglied), DBSV und IFAA genauso.
     */
    SUMME_NAEHER,

    /**
     * World Archery Book 3, 12.5.2 (docs/08_Regelwerke.md, Abschnitt Gleichstand): im Team die Summe, bei Gleichheit
     * der beste Pfeil, dann der zweitbeste und so weiter, danach der Pfeil näher am Zentrum. Im Einzel wie
     * {@link #SUMME_NAEHER}.
     */
    SUMME_BESTER_PFEIL;

    /**
     * @param a      Stechpfeile der Seite A als Text (10, X, M)
     * @param b      Stechpfeile der Seite B
     * @param naeher wessen Pfeil näher am Zentrum liegt, null wenn nicht angegeben
     * @return Sieger oder null, solange nicht entschieden
     */
    public Seite sieger(List<String> a, List<String> b, Seite naeher) {
        if (a.size() != b.size()) {
            throw new IllegalArgumentException("Im Stechen schießen beide Seiten gleich viele Pfeile.");
        }
        List<Integer> wa = a.stream().map(Pfeilwertung::ringe).toList();
        List<Integer> wb = b.stream().map(Pfeilwertung::ringe).toList();
        int sa = wa.stream().mapToInt(Integer::intValue).sum();
        int sb = wb.stream().mapToInt(Integer::intValue).sum();
        if (sa != sb) return sa > sb ? Seite.A : Seite.B;
        if (this == SUMME_BESTER_PFEIL) {
            List<Integer> fa = wa.stream().sorted(Comparator.reverseOrder()).toList();
            List<Integer> fb = wb.stream().sorted(Comparator.reverseOrder()).toList();
            for (int i = 0; i < fa.size(); i++) {
                if (!fa.get(i).equals(fb.get(i))) return fa.get(i) > fb.get(i) ? Seite.A : Seite.B;
            }
        }
        return naeher;
    }
}
