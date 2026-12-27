package db.migration;

import de.apollon.server.ki.Anbieter;
import de.apollon.server.ki.KiSchluesselablage;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * Mehrere KI-Anbieter (11 Aufgabe L5 Punkt 2): Tabelle {@code ki_zugang} je Anbieter mit Modell, Adresse und
 * Workspace. {@code ki_einstellung} behält Proxy und bekommt den gewählten Anbieter. Der Schlüssel steht nicht mehr in
 * der Datenbank, sondern in {@code ki-schluessel.properties} neben ihr (L5 Punkt 11, Entscheidung vom 26.12.2026:
 * Sicherungen ohne Schlüssel). Ein vorhandener Schlüssel wird als Anthropic übernommen.
 * <p>
 * Als Java-Migration, weil der Schlüssel in eine Datei neben der Datenbank geht. Bei einer Datenbank im Speicher
 * (Tests) gibt es keinen Ordner, dort entfällt der Schlüssel.
 */
public class V42__ki_zugang extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement st = context.getConnection().createStatement()) {
            st.execute("""
                    CREATE TABLE ki_zugang (
                        anbieter     VARCHAR(20) PRIMARY KEY,
                        modell       VARCHAR(100),
                        adresse      VARCHAR(300),
                        workspace    VARCHAR(100),
                        geaendert_am TIMESTAMP
                    )""");
            String schluessel = null;
            try (ResultSet rs = st.executeQuery("SELECT schluessel, modell, workspace, geaendert_am FROM ki_einstellung WHERE id = 1")) {
                if (rs.next()) {
                    schluessel = rs.getString(1);
                    try (var ins = context.getConnection().prepareStatement(
                            "INSERT INTO ki_zugang (anbieter, modell, workspace, geaendert_am) VALUES ('ANTHROPIC', ?, ?, ?)")) {
                        ins.setString(1, rs.getString(2));
                        ins.setString(2, rs.getString(3));
                        ins.setTimestamp(3, rs.getTimestamp(4));
                        ins.executeUpdate();
                    }
                }
            }
            if (schluessel != null && !schluessel.isBlank()) {
                Path ordner = ordner(context.getConnection().getMetaData().getURL());
                if (ordner != null) KiSchluesselablage.setzen(ordner, Anbieter.ANTHROPIC, schluessel.trim());
            }
            st.execute("ALTER TABLE ki_einstellung ADD COLUMN anbieter VARCHAR(20) DEFAULT 'ANTHROPIC' NOT NULL");
            st.execute("ALTER TABLE ki_einstellung DROP COLUMN schluessel");
            st.execute("ALTER TABLE ki_einstellung DROP COLUMN modell");
            st.execute("ALTER TABLE ki_einstellung DROP COLUMN workspace");
        }
    }

    /** Ordner der Datenbankdatei aus „jdbc:h2:file:C:/…/daten/apollon;…“, null bei einer Datenbank im Speicher. */
    public static Path ordner(String url) {
        String praefix = "jdbc:h2:file:";
        if (url == null || !url.startsWith(praefix)) return null;
        String pfad = url.substring(praefix.length());
        int i = pfad.indexOf(';');
        if (i >= 0) pfad = pfad.substring(0, i);
        Path p = Path.of(pfad).toAbsolutePath().getParent();
        return p;
    }
}
