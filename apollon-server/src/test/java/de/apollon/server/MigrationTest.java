package de.apollon.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Beim Start mit leerem Datenordner legt Flyway die ganze Datenbank an. Seit Spring Boot 4 geschieht das nur mit
 * {@code spring-boot-starter-flyway}. Mit {@code flyway-core} allein läuft keine Migration, und niemand meldet es.
 * Deshalb zählt der Test gegen die Dateien im Projekt und nicht gegen eine Liste, die Flyway selbst liefert.
 */
class MigrationTest {

    private static final Pattern NUMMER = Pattern.compile("V(\\d+)__.+\\.(sql|java)");

    @Test
    void leereDatenbankBekommtAlleMigrationen(@TempDir Path daten) throws IOException {
        List<Integer> dateien = Stream.of("src/main/resources/db/migration", "src/main/java/db/migration")
                .flatMap(MigrationTest::nummern).sorted().toList();
        assertThat(dateien).hasSizeGreaterThanOrEqualTo(61).doesNotHaveDuplicates();

        // Wie das fertige Programm: Datei-Datenbank und Einstellungen aus application.yml
        try (var kontext = new SpringApplicationBuilder(ApollonApplication.class).web(WebApplicationType.NONE)
                .run("--apollon.datenverzeichnis=" + daten.toString().replace('\\', '/'))) {
            JdbcTemplate jdbc = kontext.getBean(JdbcTemplate.class);
            assertThat(jdbc.queryForList("SELECT CAST(\"version\" AS INT) FROM \"flyway_schema_history\" WHERE \"success\" AND \"version\" IS NOT NULL ORDER BY 1",
                    Integer.class)).isEqualTo(dateien);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM turnier", Integer.class)).isZero();
            assertThat(jdbc.queryForObject("SELECT H2VERSION()", String.class)).isEqualTo("2.2.224");
        }
        assertThat(daten.resolve("apollon.mv.db")).exists();
    }

    private static Stream<Integer> nummern(String ordner) {
        try (Stream<Path> d = Files.list(Path.of(ordner))) {
            return d.map(p -> NUMMER.matcher(p.getFileName().toString())).filter(Matcher::matches)
                    .map(m -> Integer.valueOf(m.group(1))).toList().stream();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
