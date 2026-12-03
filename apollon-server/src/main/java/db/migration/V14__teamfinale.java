package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Mannschafts- und Mixed-Finale (06_Umsetzung_Review Aufgabe 7, docs/02_Wizards.md W7).
 * Als Java-Migration, weil H2 der Eindeutigkeitsregel von finalmatch (V4) keinen festen Namen gegeben hat.
 * Sie muss um den Wettbewerb erweitert werden, damit Einzel, Mannschaft und Mixed einer Klasse nebeneinander passen.
 */
public class V14__teamfinale extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement st = context.getConnection().createStatement()) {
            // Mannschaft: Art (TEAM oder MIXED), Stechen und Los für die Setzliste, Summe beim Entscheiden
            st.execute("ALTER TABLE mannschaft ADD COLUMN art VARCHAR(10) DEFAULT 'TEAM' NOT NULL");
            st.execute("ALTER TABLE mannschaft ADD COLUMN stechen INT DEFAULT 0 NOT NULL");
            st.execute("ALTER TABLE mannschaft ADD COLUMN los INT DEFAULT 0 NOT NULL");
            st.execute("ALTER TABLE mannschaft ADD COLUMN gleichstand_ringe INT");
            st.execute("ALTER TABLE mannschaft ADD COLUMN gleichstand_zaehler1 INT");
            st.execute("ALTER TABLE mannschaft ADD COLUMN gleichstand_zaehler2 INT");

            // Auslosung je Wettbewerb protokollieren
            st.execute("ALTER TABLE auslosung ADD COLUMN wettbewerb VARCHAR(12) DEFAULT 'EINZEL' NOT NULL");

            // Finalmatch: Wettbewerb, Mannschaften statt Teilnehmer, Pfeile im Stechen je Teammitglied
            st.execute("ALTER TABLE finalmatch ADD COLUMN wettbewerb VARCHAR(12) DEFAULT 'EINZEL' NOT NULL");
            st.execute("ALTER TABLE finalmatch ADD COLUMN mannschaft_a BIGINT REFERENCES mannschaft(id) ON DELETE SET NULL");
            st.execute("ALTER TABLE finalmatch ADD COLUMN mannschaft_b BIGINT REFERENCES mannschaft(id) ON DELETE SET NULL");
            st.execute("ALTER TABLE finalmatch ADD COLUMN stechen_a VARCHAR(50) DEFAULT '' NOT NULL");
            st.execute("ALTER TABLE finalmatch ADD COLUMN stechen_b VARCHAR(50) DEFAULT '' NOT NULL");

            List<String> eindeutig = new ArrayList<>();
            try (ResultSet rs = st.executeQuery("SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS "
                    + "WHERE TABLE_NAME = 'FINALMATCH' AND CONSTRAINT_TYPE = 'UNIQUE'")) {
                while (rs.next()) eindeutig.add(rs.getString(1));
            }
            for (String name : eindeutig) st.execute("ALTER TABLE finalmatch DROP CONSTRAINT \"" + name + "\"");
            st.execute("ALTER TABLE finalmatch ADD CONSTRAINT finalmatch_eindeutig UNIQUE (klasse_id, wettbewerb, runde, nummer)");
        }
    }
}
