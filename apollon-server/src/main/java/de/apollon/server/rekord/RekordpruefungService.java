package de.apollon.server.rekord;

import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.rekord.Rekord;
import de.apollon.domain.rekord.Rekordebene;
import de.apollon.domain.rekord.Rekordpruefung;
import de.apollon.domain.rekord.Rekordpruefung.Leistung;
import de.apollon.domain.rekord.Rekordpruefung.Markierung;
import de.apollon.domain.rekord.Rekordpruefung.Wertung;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.turnier.Turnier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rekorde eines Turniers markieren (07 Aufgabe F2). Welche Ebenen zählen, steht in {@code turnier_rekordwertung}
 * (W1 „Welche Rekorde zählen hier?“). Die Regeln stehen im Fachkern ({@link Rekordpruefung}).
 */
@Service
public class RekordpruefungService {

    /**
     * Eine gewählte Ebene, wie W1 sie schickt und zeigt.
     *
     * @param gleichstand zählt ein gleiches Ergebnis als Rekord (nur Verein bis Land, 04_Offene_Fragen Nr. 28)
     */
    public record Angabe(String ebene, String gebiet, boolean gleichstand) {
    }

    /** Ein neuer Rekord eines Schützen oder einer Mannschaft, für Liste, Monitor und W8 (F3). */
    public record Treffer(List<Markierung> markierungen, String text) {

        /** Das Kürzel für Listen und Monitor, nur wenn kein anderer im Turnier besser war (04 Nr. 82). Sonst null. */
        public String kuerzel(int ringe, Map<Rekord.Schluessel, Integer> beste) {
            List<Markierung> m = Rekordpruefung.nurBeste(markierungen, ringe, beste);
            return m.isEmpty() ? null : Rekordpruefung.text(m);
        }
    }

    private final JdbcTemplate jdbc;
    private final RekordService rekorde;

    public RekordpruefungService(JdbcTemplate jdbc, RekordService rekorde) {
        this.jdbc = jdbc;
        this.rekorde = rekorde;
    }

    @Transactional(readOnly = true)
    public List<Angabe> angaben(long turnierId) {
        return jdbc.query("SELECT ebene, gebiet, gleichstand FROM turnier_rekordwertung WHERE turnier_id = ? ORDER BY id",
                (rs, i) -> new Angabe(rs.getString("ebene"), rs.getString("gebiet"), rs.getBoolean("gleichstand")),
                turnierId);
    }

    /** Prüft die Angaben aus W1 und speichert sie. Ohne Rekorde im Turnier wird nichts gespeichert. */
    @Transactional
    public void speichern(Turnier t, List<Angabe> angaben) {
        jdbc.update("DELETE FROM turnier_rekordwertung WHERE turnier_id = ?", t.getId());
        if (!t.isRekorde()) return;
        if (!t.regeln().rekorde().vorhanden()) {
            throw new IllegalArgumentException(t.getRegelwerk().bezeichnung() + " regelt keine Rekorde. Sollen trotzdem Rekorde geprüft werden? Dann bitte Nein wählen.");
        }
        if (angaben == null || angaben.isEmpty()) throw new IllegalArgumentException("Welche Rekorde zählen hier?");
        for (Angabe a : angaben) {
            Rekordebene e = ebene(a.ebene());
            String gebiet = a.gebiet() == null || a.gebiet().isBlank() ? null : a.gebiet().trim();
            if ((e.mitGebiet() || e == Rekordebene.VEREIN) && gebiet == null) {
                throw new IllegalArgumentException(e == Rekordebene.VEREIN ? "Für welchen Verein zählen die Vereinsrekorde?"
                        : "Für welches Gebiet zählt der " + e.bezeichnung() + "? Zum Beispiel „Kreis Musterstadt“.");
            }
            if (!e.mitGebiet() && e != Rekordebene.VEREIN) gebiet = null;
            boolean gleichstand = a.gleichstand() && e.ordinal() <= Rekordebene.LAND.ordinal();
            jdbc.update("INSERT INTO turnier_rekordwertung (turnier_id, ebene, gebiet, gleichstand) VALUES (?, ?, ?, ?)",
                    t.getId(), e.name(), gebiet, gleichstand);
        }
    }

    private static Rekordebene ebene(String s) {
        try {
            return Rekordebene.valueOf(s);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Die Ebene „" + s + "“ ist unbekannt.");
        }
    }

    /** Der Rahmen für die Prüfung, null wenn das Turnier keine Rekorde prüft. */
    @Transactional(readOnly = true)
    public Pruefer pruefer(Turnier t) {
        if (!t.isRekorde() || !t.regeln().rekorde().vorhanden()) return null;
        List<Wertung> w = angaben(t.getId()).stream()
                .map(a -> new Wertung(Rekordebene.valueOf(a.ebene()), a.gebiet(), a.gleichstand())).toList();
        if (w.isEmpty()) return null;
        return new Pruefer(new Rekordpruefung.Turnier(t.getRegelwerk(), t.runde(), t.getDatum(), t.getEbene(),
                t.isMeisterschaft(), t.isInternational(), w), rekorde.stammOhne(t.getId()), t.getDistanzen());
    }

    /** Prüft viele Ergebnisse eines Turniers mit einmal geladenem Stamm. */
    public static final class Pruefer {
        private final Rekordpruefung.Turnier turnier;
        private final List<Rekord> stamm;
        private final int distanzen;

        Pruefer(Rekordpruefung.Turnier turnier, List<Rekord> stamm, int distanzen) {
            this.turnier = turnier;
            this.stamm = stamm;
            this.distanzen = distanzen;
        }

        /** Für einen Schützen. Nur vollständige und nicht beanstandete Ergebnisse (07 F2 Punkt 4). */
        public Treffer einzel(Auswertung.Stand beide) {
            // Ein Rekord gilt für eine Runde, nicht für zwei zusammen (14 M20)
            Auswertung.Stand s = beide.nurEigene();
            Leistung l = new Leistung(s.teilnehmer().getKlasse().kennung(), false, s.soll(), s.summe().ringe(),
                    s.teilnehmer().vereinsname(), s.vollstaendig() && !s.beanstandet());
            return treffer(Rekordpruefung.pruefe(turnier, l, stamm));
        }

        /** Das beste Ergebnis je gebrochenem Rekord unter allen Schützen des Turniers. */
        public Map<Rekord.Schluessel, Integer> beste(java.util.Collection<Auswertung.Stand> alle) {
            return Rekordpruefung.beste(alle.stream().flatMap(s -> java.util.Optional.ofNullable(einzel(s))
                    .map(x -> new Rekordpruefung.Fund(x.markierungen(), s.nurEigene().summe().ringe())).stream()).toList());
        }

        /** Für eine Mannschaft mit vollständigem Ergebnis. */
        public Treffer mannschaft(Klassenkennung klasse, int ringe, String verein) {
            return treffer(Rekordpruefung.pruefe(turnier, new Leistung(klasse, true, distanzen, ringe, verein, true), stamm));
        }

        private static Treffer treffer(List<Markierung> m) {
            return m.isEmpty() ? null : new Treffer(m, Rekordpruefung.text(m));
        }
    }

    /** Neue Rekorde aller Schützen eines Turniers: Teilnehmer-id zu Treffer. */
    @Transactional(readOnly = true)
    public Map<Long, Treffer> einzel(Turnier t, Map<Long, Auswertung.Stand> staende) {
        Pruefer p = pruefer(t);
        Map<Long, Treffer> out = new HashMap<>();
        if (p == null) return out;
        staende.forEach((id, s) -> {
            Treffer x = p.einzel(s);
            if (x != null) out.put(id, x);
        });
        return out;
    }

    /** Für die Anzeige in Station 1 und W1: „LR Westfalen, KR Kreis Hamm (Gleichstand zählt)“. */
    public static String beschreibung(List<Angabe> angaben) {
        List<String> teile = new ArrayList<>();
        for (Angabe a : angaben) {
            Rekordebene e = Rekordebene.valueOf(a.ebene());
            teile.add(e.kuerzel() + (a.gebiet() == null ? "" : " " + a.gebiet()) + (a.gleichstand() ? " (Gleichstand zählt)" : ""));
        }
        return String.join(", ", teile);
    }
}
