package db.migration;

import de.apollon.domain.protokoll.Pruefkette;
import de.apollon.server.protokoll.Aenderung;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

/**
 * Übernimmt die bisherigen Korrekturen aus {@code ergebnis_protokoll} in das neue Änderungsprotokoll
 * (07_Neue_Anforderungen A2 Punkt 5). Als Java-Migration, weil die Prüfsummen eine Kette bilden, die SQL nicht rechnen kann.
 * {@code ergebnis_protokoll} bleibt bestehen.
 */
public class V17__aenderung_uebernahme extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Map<Long, String> letzte = new HashMap<>();
        String sql = """
                SELECT p.ergebnis_id, p.alt_ringe, p.alt_zaehler1, p.alt_zaehler2, p.neu_ringe, p.neu_zaehler1, p.neu_zaehler2,
                       p.geaendert_von, p.geaendert_am, e.distanz, t.turnier_id, s.vorname, s.nachname
                FROM ergebnis_protokoll p
                JOIN ergebnis e ON e.id = p.ergebnis_id
                JOIN teilnehmer t ON t.id = e.teilnehmer_id
                JOIN schuetze s ON s.id = t.schuetze_id
                ORDER BY t.turnier_id, p.geaendert_am, p.id
                """;
        try (Statement st = context.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql);
             PreparedStatement ins = context.getConnection().prepareStatement("""
                     INSERT INTO aenderung (turnier_id, zeitpunkt, geraet, objekt, objekt_id, betrifft, feld, alt, neu, grund, pruefsumme)
                     VALUES (?, ?, ?, 'ERGEBNIS', ?, ?, ?, ?, ?, NULL, ?)""")) {
            while (rs.next()) {
                long turnier = rs.getLong("turnier_id");
                LocalDateTime zeit = rs.getTimestamp("geaendert_am").toLocalDateTime().truncatedTo(ChronoUnit.MILLIS);
                String geraet = rs.getString("geaendert_von");
                long ergebnis = rs.getLong("ergebnis_id");
                String betrifft = rs.getString("nachname") + ", " + rs.getString("vorname");
                String feld = rs.getInt("distanz") + ". Durchgang";
                String alt = Aenderung.ergebnistext((Integer) rs.getObject("alt_ringe"), (Integer) rs.getObject("alt_zaehler1"),
                        (Integer) rs.getObject("alt_zaehler2"));
                String neu = Aenderung.ergebnistext((Integer) rs.getObject("neu_ringe"), (Integer) rs.getObject("neu_zaehler1"),
                        (Integer) rs.getObject("neu_zaehler2"));
                String summe = Pruefkette.pruefsumme(letzte.get(turnier), Aenderung.kettenfelder(turnier, zeit, geraet,
                        "ERGEBNIS", ergebnis, betrifft, feld, alt, neu, null));
                letzte.put(turnier, summe);
                ins.setLong(1, turnier);
                ins.setTimestamp(2, Timestamp.valueOf(zeit));
                ins.setString(3, geraet);
                ins.setLong(4, ergebnis);
                ins.setString(5, betrifft);
                ins.setString(6, feld);
                ins.setString(7, alt);
                ins.setString(8, neu);
                ins.setString(9, summe);
                ins.executeUpdate();
            }
        }
    }
}
