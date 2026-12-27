package de.apollon.domain.finale;

import java.util.List;

/**
 * Wertet ein Finalmatch Passe für Passe aus.
 * Bei Gleichstand nach der letzten Passe ist ein Stechen nötig. Der Sieger des Stechens
 * (Pfeil näher am Zentrum) wird von der Oberfläche übergeben und erhält einen Satzpunkt.
 */
public final class Matchwertung {

    public enum Seite { A, B }

    public enum Status { LAEUFT, STECHEN_NOETIG, ENTSCHIEDEN }

    /**
     * @param punkteA Satzpunkte (Satzsystem) oder Gesamtringe (kumulativ)
     * @param sieger  null, solange nicht entschieden
     */
    public record Matchstand(Status status, int punkteA, int punkteB, int geschossenePassen, Seite sieger) {
    }

    /**
     * Pfeile eines Matches aus einer Quelle (Tablet oder Zettel, 07 D3). Je Seite eine Liste je Satz bzw. Passe oder
     * Ziel mit den Pfeilen als Text (10, X, M). Ein Satz darf unvollständig sein, solange danach keiner mehr folgt.
     *
     * @param stechenA Stechpfeile der Seite A: Einzel einer, Team einer je Mitglied
     * @param naeher   wessen Stechpfeil näher am Zentrum liegt, null wenn nicht angegeben
     */
    public record Matchpfeile(List<List<String>> saetzeA, List<List<String>> saetzeB, List<String> stechenA,
                              List<String> stechenB, Seite naeher) {
        public Matchpfeile {
            saetzeA = saetzeA.stream().map(List::copyOf).toList();
            saetzeB = saetzeB.stream().map(List::copyOf).toList();
            stechenA = List.copyOf(stechenA);
            stechenB = List.copyOf(stechenB);
        }

        public boolean leer() {
            return saetzeA.stream().allMatch(List::isEmpty) && saetzeB.stream().allMatch(List::isEmpty)
                    && stechenA.isEmpty() && stechenB.isEmpty();
        }
    }

    /**
     * Ergebnis der Rechnung aus Pfeilen.
     *
     * @param passenA       Summen der vollständigen Sätze bzw. Passen
     * @param stechenSieger Sieger des Stechens, null wenn keines entschieden ist
     * @param stand         Stand nach den vollständigen Sätzen und dem Stechen
     * @param standJeSatz   Satzpunkte (Satzsystem) oder laufende Summe nach jedem vollständigen Satz, als „4 : 2“
     * @param weitererSatz  true, solange noch ein Satz geschossen wird. Ist das Match entschieden oder steht das
     *                      Stechen an, endet die Eingabe der Sätze
     */
    public record Pfeilstand(List<Integer> passenA, List<Integer> passenB, Seite stechenSieger, Matchstand stand,
                             List<String> standJeSatz, boolean weitererSatz) {
    }

    private Matchwertung() {
    }

    /**
     * Rechnet ein Match aus seinen Pfeilen (07 D3 Fachkern Punkt 1 und 2): je Satz die Summe, Satzpunkte 2, 1 oder 0,
     * den Stand, das Ende des Matches und ob ein Stechen nötig ist. Für alle Matchformate.
     *
     * @param finalrunde    Halbfinale, Finale oder Platz 3 (Feld und 3D bei WA 4 statt 6 Ziele)
     * @param regel         Stechregel des Regelwerks
     * @param stechenPfeile Pfeile je Seite im Stechen: Einzel 1, Team einer je Mitglied
     */
    public static Pfeilstand werte(Matchformat f, boolean finalrunde, Stechregel regel, int stechenPfeile, Matchpfeile p) {
        int n = f.pfeileProPasse();
        int saetze = Math.max(p.saetzeA().size(), p.saetzeB().size());
        List<Integer> a = new java.util.ArrayList<>();
        List<Integer> b = new java.util.ArrayList<>();
        int vollstaendig = 0;
        for (int i = 0; i < saetze; i++) {
            List<String> sa = i < p.saetzeA().size() ? p.saetzeA().get(i) : List.of();
            List<String> sb = i < p.saetzeB().size() ? p.saetzeB().get(i) : List.of();
            if (sa.size() > n || sb.size() > n) {
                throw new IllegalArgumentException(wort(f) + " " + (i + 1) + " hat " + n + (n == 1 ? " Pfeil" : " Pfeile") + " je Seite.");
            }
            boolean voll = sa.size() == n && sb.size() == n;
            if (voll && vollstaendig < i) {
                throw new IllegalArgumentException(wort(f) + " " + (vollstaendig + 1) + " ist noch nicht vollständig.");
            }
            if (voll) {
                a.add(summe(sa));
                b.add(summe(sb));
                vollstaendig++;
            }
        }
        // Teile eines Satzes nach dem letzten vollständigen
        boolean angefangen = false;
        for (int i = vollstaendig; i < saetze; i++) {
            if ((i < p.saetzeA().size() && !p.saetzeA().get(i).isEmpty()) || (i < p.saetzeB().size() && !p.saetzeB().get(i).isEmpty())) {
                if (i > vollstaendig) throw new IllegalArgumentException(wort(f) + " " + (vollstaendig + 1) + " ist noch nicht vollständig.");
                angefangen = true;
            }
        }
        Matchstand ohneStechen = werte(f, finalrunde, a, b, null);
        if (ohneStechen.status() == Status.ENTSCHIEDEN && angefangen) {
            throw new IllegalArgumentException("Das Match ist nach " + wort(f) + " " + vollstaendig
                    + " entschieden. Weitere Pfeile werden nicht geschossen.");
        }
        if (ohneStechen.status() == Status.STECHEN_NOETIG && angefangen) {
            throw new IllegalArgumentException("Nach " + wort(f) + " " + vollstaendig
                    + " steht es unentschieden. Jetzt wird gestochen.");
        }
        List<String> standJeSatz = new java.util.ArrayList<>();
        for (int i = 1; i <= a.size(); i++) {
            Matchstand s = werte(f, finalrunde, a.subList(0, i), b.subList(0, i), null);
            standJeSatz.add(s.punkteA() + " : " + s.punkteB());
        }
        boolean stechenDa = !p.stechenA().isEmpty() || !p.stechenB().isEmpty();
        if (stechenDa && ohneStechen.status() != Status.STECHEN_NOETIG) {
            throw new IllegalArgumentException("Ein Stechen gibt es nur bei Gleichstand nach dem letzten " + wort(f) + ".");
        }
        if (p.stechenA().size() > stechenPfeile || p.stechenB().size() > stechenPfeile) {
            throw new IllegalArgumentException("Im Stechen schießt jede Seite " + stechenPfeile
                    + (stechenPfeile == 1 ? " Pfeil." : " Pfeile, einen je Mitglied."));
        }
        Seite stechenSieger = null;
        if (ohneStechen.status() == Status.STECHEN_NOETIG && p.stechenA().size() == stechenPfeile
                && p.stechenB().size() == stechenPfeile) {
            stechenSieger = regel.sieger(p.stechenA(), p.stechenB(), p.naeher());
        }
        Matchstand stand = stechenSieger == null ? ohneStechen : werte(f, finalrunde, a, b, stechenSieger);
        return new Pfeilstand(List.copyOf(a), List.copyOf(b), stechenSieger, stand, List.copyOf(standJeSatz),
                stand.status() == Status.LAEUFT);
    }

    /**
     * Prüft die Pfeilwerte gegen die erlaubten Werte je Seite (07 D3 Punkt 4).
     *
     * @return Meldungen für die Oberfläche, leer wenn alles stimmt
     */
    public static List<String> pruefe(Matchformat f, List<String> erlaubtA, List<String> erlaubtB, Matchpfeile p) {
        List<String> m = new java.util.ArrayList<>();
        pruefeSeite(f, "A", erlaubtA, p.saetzeA(), p.stechenA(), m);
        pruefeSeite(f, "B", erlaubtB, p.saetzeB(), p.stechenB(), m);
        return m;
    }

    private static void pruefeSeite(Matchformat f, String seite, List<String> erlaubt, List<List<String>> saetze,
                                    List<String> stechen, List<String> m) {
        for (int i = 0; i < saetze.size(); i++) {
            for (String w : saetze.get(i)) {
                if (!erlaubt.contains(norm(w))) {
                    m.add(wort(f) + " " + (i + 1) + ", Seite " + seite + ": Eine " + w + " gibt es hier nicht. Erlaubt: "
                            + String.join(", ", erlaubt) + ".");
                }
            }
        }
        for (String w : stechen) {
            if (!erlaubt.contains(norm(w))) {
                m.add("Stechen, Seite " + seite + ": Eine " + w + " gibt es hier nicht. Erlaubt: " + String.join(", ", erlaubt) + ".");
            }
        }
    }

    /**
     * Erlaubte Pfeilwerte im Finale (07 D3 Punkt 4): die Werte der Auflage aus der Rundenvorgabe des Schützen, z. B.
     * Spot 10 bis 6 oder Compound mit Innenzehn. Bei „Treffer nach Pfeil“ (DBSV Wald und 3D) schießt das Finale einen
     * Pfeil je Stand, es gelten die Werte des ersten Pfeils (WKO 8.6, 9.5, 10.8). Nie mehr als der Höchstwert des
     * Matchformats. Ohne Rundenvorgabe die Zahlen bis zum Höchstwert, bei 10 mit X.
     *
     * @param r Rundenvorgabe des Schützen (beim Team des ersten Mitglieds), null wenn unbekannt
     */
    public static List<String> erlaubteWerte(Matchformat f, de.apollon.domain.planung.Rundenvorgabe r) {
        List<String> werte;
        if (r == null) {
            werte = new java.util.ArrayList<>();
            if (f.maxProPfeil() == 10) werte.add("X");
            for (int i = f.maxProPfeil(); i >= 1; i--) werte.add(String.valueOf(i));
            werte.add("M");
            return List.copyOf(werte);
        }
        de.apollon.domain.planung.Rundenvorgabe letzte = r.distanz(r.distanzen());
        if (letzte.eingabeart() == de.apollon.domain.regelwerk.Eingabeart.TREFFER_NACH_PFEIL) {
            List<String> erste = new java.util.ArrayList<>(letzte.zonen().getLast().werte().getFirst());
            erste.add("M");
            werte = erste;
        } else {
            werte = letzte.werte();
        }
        return werte.stream().map(Matchwertung::norm).distinct()
                .filter(w -> de.apollon.domain.wertung.Pfeilwertung.ringe(w) <= f.maxProPfeil()).toList();
    }

    private static String norm(String w) {
        return w == null ? "" : w.trim().toUpperCase(java.util.Locale.ROOT);
    }

    private static int summe(List<String> pfeile) {
        return pfeile.stream().mapToInt(de.apollon.domain.wertung.Pfeilwertung::ringe).sum();
    }

    /** Satz, Passe oder Ziel, wie auf dem Finalzettel (D2). */
    public static String wort(Matchformat f) {
        return switch (f) {
            case DBSV_FELD, DBSV_TIER -> "Stand";
            case PARCOURS_FELD, PARCOURS_3D, PARCOURS_FELD_TEAM, PARCOURS_FELD_MIXED, PARCOURS_3D_TEAM -> "Ziel";
            default -> f.satzsystem() ? "Satz" : "Passe";
        };
    }

    public static Matchstand werte(Matchformat f, List<Integer> passenA, List<Integer> passenB, Seite stechenSieger) {
        return werte(f, false, passenA, passenB, stechenSieger);
    }

    /**
     * @param finalrunde Halbfinale, Finale oder Platz 3. Bei Feld und 3D (WA) sind das 4 statt 6 Ziele.
     */
    public static Matchstand werte(Matchformat f, boolean finalrunde, List<Integer> passenA, List<Integer> passenB,
                                   Seite stechenSieger) {
        int maxPassen = f.maxPassen(finalrunde);
        if (passenA.size() != passenB.size()) {
            throw new IllegalArgumentException("Beide Seiten brauchen gleich viele Passen.");
        }
        if (passenA.size() > maxPassen) {
            throw new IllegalArgumentException("Höchstens " + maxPassen + (f.parcours() ? " Ziele" : " Passen") + " in diesem Format.");
        }
        int max = f.pfeileProPasse() * f.maxProPfeil();
        int a = 0;
        int b = 0;
        for (int i = 0; i < passenA.size(); i++) {
            int ra = passenA.get(i);
            int rb = passenB.get(i);
            if (ra < 0 || rb < 0 || ra > max || rb > max) {
                throw new IllegalArgumentException("Passe " + (i + 1) + ": Ringe zwischen 0 und " + max + ".");
            }
            if (f.satzsystem()) {
                if (a >= f.siegSatzpunkte() || b >= f.siegSatzpunkte()) {
                    throw new IllegalArgumentException("Das Match war nach Satz " + i + " schon entschieden.");
                }
                if (ra > rb) a += 2;
                else if (rb > ra) b += 2;
                else { a += 1; b += 1; }
            } else {
                a += ra;
                b += rb;
            }
        }
        int n = passenA.size();
        if (f.satzsystem()) {
            if (a >= f.siegSatzpunkte()) return new Matchstand(Status.ENTSCHIEDEN, a, b, n, Seite.A);
            if (b >= f.siegSatzpunkte()) return new Matchstand(Status.ENTSCHIEDEN, a, b, n, Seite.B);
            if (n < maxPassen) return new Matchstand(Status.LAEUFT, a, b, n, null);
        } else {
            if (n < maxPassen) return new Matchstand(Status.LAEUFT, a, b, n, null);
            if (a != b) return new Matchstand(Status.ENTSCHIEDEN, a, b, n, a > b ? Seite.A : Seite.B);
        }
        // Gleichstand nach allen Passen
        if (stechenSieger == null) return new Matchstand(Status.STECHEN_NOETIG, a, b, n, null);
        return stechenSieger == Seite.A
                ? new Matchstand(Status.ENTSCHIEDEN, f.satzsystem() ? a + 1 : a, b, n, Seite.A)
                : new Matchstand(Status.ENTSCHIEDEN, a, f.satzsystem() ? b + 1 : b, n, Seite.B);
    }
}
