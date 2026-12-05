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

/**
 * Vermerk im Änderungsprotokoll zur Übernahme alter Ergebnisse (07_Neue_Anforderungen D1 Punkt 9): V26 hat Ergebnisse
 * mit übereinstimmendem Zettel amtlich gemacht, die Unterschrift gilt dort als gegeben. Als Java-Migration, weil die
 * Prüfsumme an den letzten Eintrag des Turniers anschließt.
 */
public class V27__papierzettel_vermerk extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        String sql = """
                SELECT t.turnier_id,
                       SUM(CASE WHEN e.unterschrift_schuetze AND e.unterschrift_schreiber THEN 1 ELSE 0 END) AS amtlich,
                       SUM(CASE WHEN e.zettel_hinweis IS NOT NULL THEN 1 ELSE 0 END) AS hinweise
                FROM ergebnis e JOIN teilnehmer t ON t.id = e.teilnehmer_id
                GROUP BY t.turnier_id ORDER BY t.turnier_id
                """;
        LocalDateTime jetzt = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        try (Statement st = context.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql);
             PreparedStatement letzte = context.getConnection().prepareStatement(
                     "SELECT pruefsumme FROM aenderung WHERE turnier_id = ? ORDER BY id DESC LIMIT 1");
             PreparedStatement ins = context.getConnection().prepareStatement("""
                     INSERT INTO aenderung (turnier_id, zeitpunkt, geraet, objekt, objekt_id, betrifft, feld, alt, neu, grund, pruefsumme)
                     VALUES (?, ?, ?, 'ZETTEL', NULL, NULL, ?, NULL, ?, ?, ?)""")) {
            while (rs.next()) {
                long turnier = rs.getLong("turnier_id");
                long amtlich = rs.getLong("amtlich");
                long hinweise = rs.getLong("hinweise");
                if (amtlich == 0 && hinweise == 0) continue;
                letzte.setLong(1, turnier);
                String vorgaenger = null;
                try (ResultSet l = letzte.executeQuery()) {
                    if (l.next()) vorgaenger = l.getString(1);
                }
                String geraet = "Apollon Neu";
                String feld = "Papierzettel führend";
                String neu = amtlich + " Ergebnisse amtlich, die Unterschrift gilt als gegeben"
                        + (hinweise > 0 ? ". " + hinweise + " Ergebnisse brauchen einen neuen Blick auf den Zettel" : "");
                String grund = "Übernahme alter Ergebnisse beim Wechsel auf den führenden Papierzettel";
                String summe = Pruefkette.pruefsumme(vorgaenger, Aenderung.kettenfelder(turnier, jetzt, geraet, "ZETTEL",
                        null, null, feld, null, neu, grund));
                ins.setLong(1, turnier);
                ins.setTimestamp(2, Timestamp.valueOf(jetzt));
                ins.setString(3, geraet);
                ins.setString(4, feld);
                ins.setString(5, neu);
                ins.setString(6, grund);
                ins.setString(7, summe);
                ins.executeUpdate();
            }
        }
    }
}
