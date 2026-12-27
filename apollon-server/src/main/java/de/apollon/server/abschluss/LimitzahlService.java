package de.apollon.server.abschluss;

import de.apollon.domain.meldung.Limitliste;
import de.apollon.domain.meldung.Limitliste.Spalte;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.server.datei.Tabellendatei;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Limitzahlen der nächsten Meisterschaft in W8 pflegen und aus CSV oder Excel einlesen (07 Aufgabe E2,
 * 04_Offene_Fragen Nr. 44). Gelesen und zugeordnet wird im Fachkern ({@link Limitliste}). Hier stehen Vorschau,
 * Speichern und das Merken der Zuordnung je Regelwerk (Tabelle {@code limit_zuordnung}).
 */
@Service
public class LimitzahlService {

    /** @param kuerzel Kürzel oder Ziffer der Klasse, z. B. „6.20.10“, „RU18W“ oder „Rc-U15-w“ */
    public record Klassenzahl(int nummer, String name, String kuerzel, Integer ringe, Integer plaetze) {
    }

    /**
     * Eine Zeile der Vorschau.
     *
     * @param klasse     zugeordnete Klasse, null = offen
     * @param grund      wie zugeordnet wurde, Schlüssel aus {@link Limitliste.Grund}
     * @param bisher     Limitzahl der Klasse vor dem Übernehmen
     * @param abweichung true, wenn die Datei eine andere Limitzahl nennt als bisher gespeichert
     * @param doppelt    true, wenn eine andere Zeile derselben Klasse zugeordnet ist
     */
    public record Vorschauzeile(int zeile, String text, Integer ringe, Integer plaetze, Integer klasse, String klassenname,
                                String grund, String grundText, Integer bisher, boolean abweichung, boolean doppelt,
                                String fehler) {
    }

    /** @param spalten Spalte (Schlüssel aus {@link Spalte}) zu Index im Kopf */
    public record Vorschau(List<String> kopf, Map<String, Integer> spalten, List<Vorschauzeile> zeilen, int offen,
                           List<Klassenzahl> klassen) {
    }

    /**
     * Übernahme einer Zeile.
     *
     * @param klasse     Klassennummer, null = offen
     * @param ignorieren die Zeile gehört zu keiner Klasse dieses Turniers
     * @param vonHand    das Büro hat die Klasse gewählt, die Zuordnung wird gemerkt
     */
    public record Uebernahme(String text, Integer klasse, Integer ringe, Integer plaetze, boolean ignorieren,
                             boolean vonHand) {
    }

    private final TurnierRepository turniere;
    private final JdbcTemplate jdbc;
    private final AenderungService protokoll;

    public LimitzahlService(TurnierRepository turniere, JdbcTemplate jdbc, AenderungService protokoll) {
        this.protokoll = protokoll;
        this.turniere = turniere;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<Klassenzahl> klassen(long turnierId) {
        return turnier(turnierId).getKlassen().stream()
                .map(k -> new Klassenzahl(k.getNummer(), k.getName(), k.getSpoZiffer(), k.getQualiRinge(), k.getQualiAnzahl()))
                .toList();
    }

    /** W8 „Limitzahlen der nächsten Meisterschaft“: direkt in der Tabelle geändert. */
    @Transactional
    public List<Klassenzahl> speichern(long turnierId, List<Klassenzahl> zahlen) {
        Turnier t = turnier(turnierId);
        for (Klassenzahl z : zahlen) {
            Klasse k = klasse(t, z.nummer());
            setzen(t, k, z.ringe(), z.plaetze());
        }
        return klassen(turnierId);
    }

    /** Liest die Datei und ordnet zu, speichert nichts (07 E2 Punkt 4). */
    @Transactional(readOnly = true)
    public Vorschau vorschau(long turnierId, byte[] daten, String dateiname, Map<Spalte, Integer> spalten) {
        return vorschau(turnierId, Tabellendatei.lies(daten, dateiname), spalten);
    }

    /**
     * Vorschau aus einer fertigen Tabelle, z. B. von der KI (07 I2). Eine Limitzahl über dem höchsten möglichen
     * Ergebnis der Klasse ist ein Lesefehler und wird als Fehler der Zeile gezeigt (07 I1 Punkt 5).
     */
    @Transactional(readOnly = true)
    public Vorschau vorschau(long turnierId, List<List<String>> tabelle, Map<Spalte, Integer> spalten) {
        Turnier t = turnier(turnierId);
        List<Limitliste.Kandidat> kandidaten = t.getKlassen().stream()
                .map(k -> new Limitliste.Kandidat(k.getNummer(), k.getSpoZiffer(), k.getName())).toList();
        Limitliste.Ergebnis e = Limitliste.lies(tabelle, spalten, kandidaten, gemerkt(t));
        Map<Integer, Long> jeKlasse = new HashMap<>();
        e.zeilen().stream().filter(z -> z.klasse() != null).forEach(z -> jeKlasse.merge(z.klasse(), 1L, Long::sum));
        List<Vorschauzeile> zeilen = new ArrayList<>();
        for (Limitliste.Zeile z : e.zeilen()) {
            Klasse k = z.klasse() == null ? null : klasse(t, z.klasse());
            Integer bisher = k == null ? null : k.getQualiRinge();
            zeilen.add(new Vorschauzeile(z.zeilennummer(), z.text(), z.ringe(), z.plaetze(), z.klasse(),
                    k == null ? null : k.getName(), z.grund().name(), z.grund().text(), bisher,
                    k != null && bisher != null && !Objects.equals(bisher, z.ringe()),
                    k != null && jeKlasse.getOrDefault(z.klasse(), 0L) > 1,
                    z.fehler() != null || k == null ? z.fehler() : Limitliste.pruefeRinge(z.ringe(), hoechstens(t, k))));
        }
        Map<String, Integer> sp = new java.util.LinkedHashMap<>();
        e.spalten().forEach((s, i) -> sp.put(s.name(), i));
        int offen = (int) zeilen.stream().filter(z -> z.klasse() == null).count();
        return new Vorschau(e.kopf(), sp, zeilen, offen, klassen(turnierId));
    }

    /**
     * Speichert die Limitzahlen nach der Vorschau. Jede Zeile braucht eine Klasse oder den Vermerk „gehört nicht dazu“,
     * sonst wird nichts gespeichert (07 E2 Test). Von Hand gewählte Klassen werden gemerkt (Punkt 5).
     */
    @Transactional
    public List<Klassenzahl> uebernehmen(long turnierId, List<Uebernahme> zeilen) {
        Turnier t = turnier(turnierId);
        List<String> offen = zeilen.stream().filter(z -> !z.ignorieren() && z.klasse() == null).map(Uebernahme::text).toList();
        if (!offen.isEmpty()) {
            throw new IllegalArgumentException("Zu welcher Klasse gehört " + String.join(", ", offen.stream().map(x -> "„" + x + "“").toList())
                    + "? Bitte eine Klasse wählen oder „gehört nicht dazu“ ankreuzen.");
        }
        Map<Integer, Long> jeKlasse = new HashMap<>();
        zeilen.stream().filter(z -> !z.ignorieren()).forEach(z -> jeKlasse.merge(z.klasse(), 1L, Long::sum));
        jeKlasse.forEach((nummer, n) -> {
            if (n > 1) throw new IllegalArgumentException("Die Klasse " + klasse(t, nummer).getName() + " ist mehreren Zeilen zugeordnet.");
        });
        for (Uebernahme z : zeilen) {
            if (z.ignorieren()) continue;
            Klasse k = klasse(t, z.klasse());
            setzen(t, k, z.ringe(), z.plaetze() != null ? z.plaetze() : k.getQualiAnzahl());
            if (z.vonHand() && z.text() != null && !z.text().isBlank()) merken(t, z.text(), k);
        }
        return klassen(turnierId);
    }

    /** Mit altem und neuem Wert im Änderungsprotokoll (14 M23), nach dem Abschluss mit Begründung wie jede Änderung. */
    private void setzen(Turnier t, Klasse k, Integer ringe, Integer plaetze) {
        Integer alteRinge = k.getQualiRinge();
        Integer altePlaetze = k.getQualiAnzahl();
        k.setQualiRinge(ringe);
        k.setQualiAnzahl(plaetze);
        protokoll.protokolliere(t, Aenderungsart.TURNIER, null, k.getName(), null, "Limit der nächsten Meisterschaft", alteRinge, ringe);
        protokoll.protokolliere(t, Aenderungsart.TURNIER, null, k.getName(), null, "Plätze der nächsten Meisterschaft", altePlaetze, plaetze);
    }

    private Map<String, Integer> gemerkt(Turnier t) {
        Map<Klassenkennung, Integer> nummern = new HashMap<>();
        t.getKlassen().forEach(k -> nummern.put(k.kennung(), k.getNummer()));
        Map<String, Integer> out = new HashMap<>();
        jdbc.query("SELECT text, bogenklasse, altersgruppe, geschlecht FROM limit_zuordnung WHERE regelwerk = ?",
                rs -> {
                    Integer nr = nummern.get(new Klassenkennung(rs.getString(2), rs.getString(3), Geschlecht.valueOf(rs.getString(4))));
                    if (nr != null) out.put(rs.getString(1), nr);
                }, t.getRegelwerk().name());
        return out;
    }

    private void merken(Turnier t, String text, Klasse k) {
        String schluessel = Limitliste.normal(text);
        Klassenkennung kk = k.kennung();
        int n = jdbc.update("UPDATE limit_zuordnung SET bogenklasse = ?, altersgruppe = ?, geschlecht = ?, geaendert_am = ? "
                        + "WHERE regelwerk = ? AND text = ?", kk.bogenklasse(), kk.altersgruppe(), kk.geschlecht().name(),
                LocalDateTime.now(), t.getRegelwerk().name(), schluessel);
        if (n == 0) {
            jdbc.update("INSERT INTO limit_zuordnung (regelwerk, text, bogenklasse, altersgruppe, geschlecht, geaendert_am) "
                            + "VALUES (?, ?, ?, ?, ?, ?)", t.getRegelwerk().name(), schluessel, kk.bogenklasse(),
                    kk.altersgruppe(), kk.geschlecht().name(), LocalDateTime.now());
        }
    }

    /** Höchstes Ergebnis der Klasse mit der vorgeschlagenen Auflage (Fachkern). */
    private static int hoechstens(Turnier t, Klasse k) {
        return t.regeln().rundenvorgabe(t.runde(), t.getDistanzen(), k.kennung(), t.isMeisterschaft(), null).hoechstmoeglich();
    }

    private static Klasse klasse(Turnier t, int nummer) {
        return t.getKlassen().stream().filter(k -> k.getNummer() == nummer).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Die Klasse " + nummer + " gibt es in diesem Turnier nicht."));
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
