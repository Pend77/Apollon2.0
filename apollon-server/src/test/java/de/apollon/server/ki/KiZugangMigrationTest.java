package de.apollon.server.ki;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V42 (11 L5 Punkt 2 und 11): Der Schlüssel aus der alten Tabelle wird als Anthropic übernommen und steht danach
 * neben der Datenbank, nicht mehr in ihr. Eigene Datei-Datenbank in target/testdaten.
 */
class KiZugangMigrationTest {

    @Test
    void alterSchluesselWirdAnthropic() throws Exception {
        Path ordner = Files.createDirectories(Path.of("target/testdaten/kimigration-" + System.nanoTime()).toAbsolutePath());
        String url = "jdbc:h2:file:" + ordner.toString().replace('\\', '/') + "/apollon";
        Flyway.configure().dataSource(url, "apollon", "").target("41").load().migrate();
        try (Connection c = DriverManager.getConnection(url, "apollon", ""); Statement s = c.createStatement()) {
            s.execute("INSERT INTO ki_einstellung (id, schluessel, modell, proxy, workspace) "
                    + "VALUES (1, 'sk-ant-alt-1234', 'claude-sonnet-5-5', 'proxy.verein.de:8080', 'wrkspc_01Abc')");
        }

        Flyway.configure().dataSource(url, "apollon", "").load().migrate();

        KiSchluesselablage ablage = new KiSchluesselablage(ordner.toString(), url);
        assertThat(ablage.lesen(Anbieter.ANTHROPIC)).isEqualTo("sk-ant-alt-1234");
        assertThat(ablage.lesen(Anbieter.OPENAI)).isNull();
        try (Connection c = DriverManager.getConnection(url, "apollon", ""); Statement s = c.createStatement()) {
            try (ResultSet r = s.executeQuery("SELECT anbieter, proxy FROM ki_einstellung WHERE id = 1")) {
                assertThat(r.next()).isTrue();
                assertThat(r.getString(1)).isEqualTo("ANTHROPIC");
                assertThat(r.getString(2)).isEqualTo("proxy.verein.de:8080");
            }
            try (ResultSet r = s.executeQuery("SELECT modell, workspace FROM ki_zugang WHERE anbieter = 'ANTHROPIC'")) {
                assertThat(r.next()).isTrue();
                assertThat(r.getString(1)).isEqualTo("claude-sonnet-5-5");
                assertThat(r.getString(2)).isEqualTo("wrkspc_01Abc");
            }
            // Keine Spalte mit Schlüssel mehr in der Datenbank
            try (ResultSet r = s.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                    + "WHERE TABLE_NAME IN ('KI_EINSTELLUNG', 'KI_ZUGANG') AND COLUMN_NAME = 'SCHLUESSEL'")) {
                r.next();
                assertThat(r.getInt(1)).isZero();
            }
        }
    }

    @Test
    void ohneAlteEinstellungBleibtAllesLeer() throws Exception {
        Path ordner = Files.createDirectories(Path.of("target/testdaten/kimigration-leer-" + System.nanoTime()).toAbsolutePath());
        String url = "jdbc:h2:file:" + ordner.toString().replace('\\', '/') + "/apollon";
        Flyway.configure().dataSource(url, "apollon", "").load().migrate();
        assertThat(ordner.resolve(KiSchluesselablage.DATEI)).doesNotExist();
    }

    @Test
    void ordnerAusDerAdresse() {
        assertThat(db.migration.V42__ki_zugang.ordner("jdbc:h2:mem:x")).isNull();
        assertThat(db.migration.V42__ki_zugang.ordner("jdbc:h2:file:C:/daten/apollon;WRITE_DELAY=0").toString().replace('\\', '/'))
                .endsWith("/daten");
    }
}
