package de.apollon.server.api;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Migration V28 und V29 (07_Neue_Anforderungen D3): vorhandene Finalmatches. Erst bis V27 migrieren, alte Matches
 * eintragen, dann zu Ende migrieren.
 */
class FinalpfeileMigrationTest {

    private static final String URL = "jdbc:h2:mem:migration_d3;DB_CLOSE_DELAY=-1";

    @Test
    void alteMatchesWerdenUebernommen() throws Exception {
        Flyway.configure().dataSource(URL, "sa", "").locations("classpath:db/migration").target("27").load().migrate();
        try (Connection c = DriverManager.getConnection(URL, "sa", ""); Statement st = c.createStatement()) {
            st.execute("INSERT INTO turnier (id, name, typ, runde, datum, durchgaenge, distanzen, erstellt_am) "
                    + "VALUES (1, 'Alt', 'HALLE', 'HALLE', DATE '2026-01-10', 1, 1, CURRENT_TIMESTAMP)");
            st.execute("INSERT INTO klasse (id, turnier_id, nummer, name, final_einzel, regelwerk, runde, bogenklasse, altersgruppe) VALUES (1, 1, 1, 'Recurve Herren', 4, 'DSB', 'HALLE', 'RECURVE', 'HERREN')");
            for (int i = 1; i <= 4; i++) {
                st.execute("INSERT INTO schuetze (id, vorname, nachname, geschlecht) VALUES (" + i + ", 'S" + i + "', 'R', 'MAENNLICH')");
                st.execute("INSERT INTO teilnehmer (id, turnier_id, schuetze_id, klasse_id, durchgang) VALUES (" + i + ", 1, " + i + ", 1, 1)");
            }
            // Halbfinale 1 entschieden, Halbfinale 2 begonnen, Finale offen, Freilos (Runde 1 ohne B) in einer zweiten Klasse
            st.execute("INSERT INTO finalmatch (turnier_id, klasse_id, runde, nummer, teilnehmer_a, teilnehmer_b, passen_a, passen_b, "
                    + "stechen_sieger, sieger) VALUES (1, 1, 1, 1, 1, 4, '28,27,29,26,28', '27,28,29,28,27', 'A', 'A')");
            st.execute("INSERT INTO finalmatch (turnier_id, klasse_id, runde, nummer, teilnehmer_a, teilnehmer_b, passen_a, passen_b) "
                    + "VALUES (1, 1, 1, 2, 3, 2, '28', '27')");
            st.execute("INSERT INTO finalmatch (turnier_id, klasse_id, runde, nummer, teilnehmer_a) VALUES (1, 1, 2, 1, 1)");
            st.execute("INSERT INTO finalmatch (turnier_id, klasse_id, runde, nummer, wettbewerb, teilnehmer_a, sieger) "
                    + "VALUES (1, 1, 1, 1, 'MIXED', 2, 'A')");
        }
        Flyway.configure().dataSource(URL, "sa", "").locations("classpath:db/migration").load().migrate();
        try (Connection c = DriverManager.getConnection(URL, "sa", ""); Statement st = c.createStatement()) {
            ResultSet rs = st.executeQuery("SELECT runde, nummer, wettbewerb, erfassung, zettel_erfasst, unterschrift_a, "
                    + "unterschrift_b, unterschrift_schreiber, naeher_zettel FROM finalmatch ORDER BY wettbewerb, runde, nummer");
            // Einzel Runde 1 Match 1: entschieden, amtlich, Stechen übernommen
            assertTrue(rs.next());
            assertEquals("SUMMEN", rs.getString("erfassung"));
            assertTrue(rs.getBoolean("zettel_erfasst"));
            assertTrue(rs.getBoolean("unterschrift_a") && rs.getBoolean("unterschrift_b") && rs.getBoolean("unterschrift_schreiber"));
            assertEquals("A", rs.getString("naeher_zettel"));
            // Runde 1 Match 2: begonnen, läuft mit Summen weiter, ohne Unterschriften
            assertTrue(rs.next());
            assertEquals("SUMMEN", rs.getString("erfassung"));
            assertTrue(rs.getBoolean("zettel_erfasst"));
            assertFalse(rs.getBoolean("unterschrift_a"));
            // Finale: offen, künftig Pfeil für Pfeil
            assertTrue(rs.next());
            assertEquals("PFEILE", rs.getString("erfassung"));
            assertFalse(rs.getBoolean("zettel_erfasst"));
            // Freilos: nichts geändert, amtlich rechnet der Fachkern
            assertTrue(rs.next());
            assertEquals("MIXED", rs.getString("wettbewerb"));
            assertEquals("PFEILE", rs.getString("erfassung"));
            assertFalse(rs.getBoolean("unterschrift_a"));
            assertFalse(rs.next());

            ResultSet v = st.executeQuery("SELECT objekt, feld, neu, pruefsumme FROM aenderung WHERE turnier_id = 1");
            assertTrue(v.next());
            assertEquals("FINALE", v.getString("objekt"));
            assertEquals("1 Finalmatches amtlich, die Unterschriften gelten als gegeben. 1 begonnene Matches laufen mit Summen weiter",
                    v.getString("neu"));
            assertEquals(64, v.getString("pruefsumme").length());
            assertFalse(v.next());
        }
    }
}
