package de.apollon.server.ergebnis;

import de.apollon.domain.regelwerk.dbsv.DbsvFinale;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Finale über alle Bogenklassen (DBSV Feld, Wald, FeWa, 3D, WKO 7.5). Setzt die startberechtigten Schützen nach
 * {@link DbsvFinale}. Der Anker in der Datenbank ist die erste Klasse des Turniers.
 */
public final class Gesamtfinale {

    /**
     * @param startberechtigt alle Schützen ab U18, die nicht abgemeldet sind
     * @param fehlend         davon ohne vollständiges Ergebnis
     * @param setzliste       Setzliste (Platz 1 zuerst), höchstens 16, nur wenn alle Ergebnisse da sind
     */
    public record Stand(List<Auswertung.Stand> startberechtigt, int fehlend, List<Auswertung.Stand> setzliste) {
        public int groesse() {
            return fehlend > 0 ? DbsvFinale.groesse(startberechtigt.size()) : DbsvFinale.groesse(setzliste.size());
        }
    }

    private Gesamtfinale() {
    }

    /** Klasse, an der die Matches des Gesamtfinales hängen. */
    public static Klasse anker(Turnier t) {
        return t.getKlassen().stream().min(Comparator.comparingInt(Klasse::getNummer))
                .orElseThrow(() -> new IllegalArgumentException("Das Turnier hat keine Klassen."));
    }

    public static Stand stand(Turnier t, Map<Long, Auswertung.Stand> staende) {
        List<Auswertung.Stand> start = staende.values().stream()
                .filter(s -> !s.beanstandet() && DbsvFinale.startberechtigt(s.teilnehmer().getKlasse().kennung().altersgruppe()))
                .toList();
        int fehlend = (int) start.stream().filter(s -> !s.vollstaendig()).count();
        if (fehlend > 0) return new Stand(start, fehlend, List.of());
        // Vorsortiert nach der Gleichstandsregel der Runde: bei gleichem gewichtetem und ungewichtetem Ergebnis
        // entscheiden die Zähler (Annahme, die WKO regelt das nicht)
        Map<String, Auswertung.Stand> nachId = new java.util.HashMap<>();
        List<DbsvFinale.Eintrag> eintraege = start.stream()
                .sorted(Comparator.comparing(Auswertung.Stand::summe, t.gleichstand().besteZuerst())
                        .thenComparing(s -> s.teilnehmer().getId()))
                .map(s -> {
                    nachId.put(String.valueOf(s.teilnehmer().getId()), s);
                    var k = s.teilnehmer().getKlasse().kennung();
                    return new DbsvFinale.Eintrag(String.valueOf(s.teilnehmer().getId()), s.summe().ringe(),
                            k.bogenklasse(), k.altersgruppe(), k.geschlecht());
                }).toList();
        List<Auswertung.Stand> setz = DbsvFinale.setzliste(eintraege).stream().map(e -> nachId.get(e.id())).toList();
        return new Stand(start, 0, setz);
    }
}
