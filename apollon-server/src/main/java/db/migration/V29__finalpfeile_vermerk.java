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
 * Vermerk im Änderungsprotokoll zur Übernahme alter Finalmatches (07_Neue_Anforderungen D3): V28 hat entschiedene
 * Matches amtlich gemacht, ihre Summen kamen vom Papier und die Unterschriften gelten als gegeben. Begonnene, noch
 * nicht entschiedene Matches laufen mit „Nur Summen“ weiter. Als Java-Migration wie V27, weil die Prüfsumme an den
 * letzten Eintrag des Turniers anschließt.
 */
public class V29__finalpfeile_vermerk extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        String sql = """
                SELECT turnier_id,
                       SUM(CASE WHEN unterschrift_a AND unterschrift_b AND unterschrift_schreiber THEN 1 ELSE 0 END) AS amtlich,
                       SUM(CASE WHEN sieger IS NULL THEN 1 ELSE 0 END) AS laufend
                FROM finalmatch WHERE erfassung = 'SUMMEN'
                GROUP BY turnier_id ORDER BY turnier_id
                """;
        LocalDateTime jetzt = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        try (Statement st = context.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql);
             PreparedStatement letzte = context.getConnection().prepareStatement(
                     "SELECT pruefsumme FROM aenderung WHERE turnier_id = ? ORDER BY id DESC LIMIT 1");
             PreparedStatement ins = context.getConnection().prepareStatement("""
                     INSERT INTO aenderung (turnier_id, zeitpunkt, geraet, objekt, objekt_id, betrifft, feld, alt, neu, grund, pruefsumme)
                     VALUES (?, ?, ?, 'FINALE', NULL, NULL, ?, NULL, ?, ?, ?)""")) {
            while (rs.next()) {
                long turnier = rs.getLong("turnier_id");
                long amtlich = rs.getLong("amtlich");
                long laufend = rs.getLong("laufend");
                if (amtlich == 0 && laufend == 0) continue;
                letzte.setLong(1, turnier);
                String vorgaenger = null;
                try (ResultSet l = letzte.executeQuery()) {
                    if (l.next()) vorgaenger = l.getString(1);
                }
                String geraet = "Apollon Neu";
                String feld = "Finalzettel führend";
                String neu = amtlich + " Finalmatches amtlich, die Unterschriften gelten als gegeben"
                        + (laufend > 0 ? ". " + laufend + " begonnene Matches laufen mit Summen weiter" : "");
                String grund = "Übernahme alter Finalergebnisse beim Wechsel auf die Erfassung Pfeil für Pfeil";
                String summe = Pruefkette.pruefsumme(vorgaenger, Aenderung.kettenfelder(turnier, jetzt, geraet, "FINALE",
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
