package de.apollon.server.ergebnis;

import de.apollon.domain.regelwerk.dbsv.DbsvFinale;
import de.apollon.domain.wertung.Wertungseintrag;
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
    public record Stand(List<Auswertung.Stand> startberechtigt, int fehlend, List<Auswertung.Stand> setzliste,
                        List<DbsvFinale.Bewerber> bewerber) {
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

    /** Alle, die um einen Platz im Gesamtfinale kämpfen: ab U18, nicht beanstandet. */
    public static List<Auswertung.Stand> startberechtigt(Map<Long, Auswertung.Stand> staende) {
        return staende.values().stream()
                .filter(s -> !s.beanstandet() && DbsvFinale.startberechtigt(s.teilnehmer().getKlasse().kennung().altersgruppe()))
                .toList();
    }

    /** Überholte Entscheidungen zählen nicht, siehe {@link Auswertung#gleichstandUeberholt}. */
    public static Stand stand(Turnier t, Map<Long, Auswertung.Stand> staende) {
        return stand(t, staende, Auswertung.gleichstandUeberholt(startberechtigt(staende)));
    }

    /** @param ohneEntscheidung true: Stechen und Los zählen nicht (mehr) */
    public static Stand stand(Turnier t, Map<Long, Auswertung.Stand> staende, boolean ohneEntscheidung) {
        List<Auswertung.Stand> start = startberechtigt(staende);
        int fehlend = (int) start.stream().filter(s -> !s.vollstaendig()).count();
        if (fehlend > 0) return new Stand(start, fehlend, List.of(), List.of());
        Map<String, Auswertung.Stand> nachId = new java.util.HashMap<>();
        List<DbsvFinale.Bewerber> bewerber = start.stream()
                .sorted(Comparator.comparing(s -> s.teilnehmer().getId()))
                .map(s -> {
                    var x = s.teilnehmer();
                    String id = String.valueOf(x.getId());
                    nachId.put(id, s);
                    var k = x.getKlasse().kennung();
                    return new DbsvFinale.Bewerber(
                            new DbsvFinale.Eintrag(id, s.summe().ringe(), k.bogenklasse(), k.altersgruppe(), k.geschlecht()),
                            new Wertungseintrag(id, s.summe(), ohneEntscheidung ? 0 : x.getStechen(), ohneEntscheidung ? 0 : x.getLos()));
                }).toList();
        List<Auswertung.Stand> setz = DbsvFinale.setzliste(bewerber, t.gleichstand()).stream()
                .map(b -> nachId.get(b.eintrag().id())).toList();
        return new Stand(start, 0, setz, bewerber);
    }
}
