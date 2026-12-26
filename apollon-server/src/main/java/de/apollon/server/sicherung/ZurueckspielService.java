package de.apollon.server.sicherung;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationInfoService;
import org.flywaydb.core.api.MigrationVersion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Sicherung zurückspielen (14 M1). Prüfen, dann vormerken, getauscht wird beim Neustart ({@link Tausch}).
 * <p>
 * Geprüft wird an einer Kopie in einem eigenen Ordner: auspacken, als eigene Datenbank öffnen, mit Flyway auf den
 * Stand dieses Programms bringen und lesen. Bis zur Bestätigung bleibt die laufende Datenbank unberührt.
 */
@Service
public class ZurueckspielService {

    private static final Logger LOG = LoggerFactory.getLogger(ZurueckspielService.class);
    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    /** Unterordner des Datenordners für Sicherungen (04 Nr. 66). */
    public static final String SICHERUNGEN = "sicherungen";

    private final Path daten;
    private final JdbcTemplate jdbc;
    private final Neustart neustart;

    public ZurueckspielService(@Value("${apollon.datenverzeichnis}") String datenverzeichnis, JdbcTemplate jdbc,
                               Neustart neustart) {
        this.daten = Path.of(datenverzeichnis).toAbsolutePath();
        this.jdbc = jdbc;
        this.neustart = neustart;
    }

    public record TurnierInfo(long id, String name, LocalDate datum, int teilnehmer, boolean abgeschlossen) {
    }

    /**
     * Was in der Sicherung steckt.
     *
     * @param stand       Zeitpunkt der Sicherung, null wenn das ZIP keinen trägt
     * @param vonVersion  Stand des Schemas in der Sicherung
     * @param bisVersion  Stand nach dem Anheben, gleich dem dieses Programms
     */
    public record Pruefung(String kennung, Instant stand, String vonVersion, String bisVersion,
                           List<TurnierInfo> turniere, int schuetzen) {
        @com.fasterxml.jackson.annotation.JsonProperty("angehoben")
        public boolean angehoben() {
            return !vonVersion.equals(bisVersion);
        }
    }

    public record Antwort(boolean neustart, String text) {
    }

    /** Ganze Datenbank als ZIP in den Ordner {@value #SICHERUNGEN}. */
    public Path sichern(String anlass) throws IOException {
        return Sicherungsdatei.schreibe(jdbc, daten.resolve(SICHERUNGEN)
                .resolve("apollon-" + anlass + "-" + LocalDateTime.now().format(ZEIT) + ".zip"));
    }

    /** Ganze Datenbank als ZIP in eine vorläufige Datei, zum Herunterladen. */
    public Path sicherungZumHerunterladen() throws IOException {
        Path ziel = Files.createTempFile("apollon-sicherung-", ".zip");
        Files.delete(ziel);
        return Sicherungsdatei.schreibe(jdbc, ziel);
    }

    /** Packt die Sicherung in einen eigenen Ordner aus, hebt sie an und liest, was drin ist. */
    public Pruefung pruefen(InputStream ein) throws IOException {
        Path ordner = daten.resolve(Tausch.ORDNER);
        aufraeumen(ordner);
        String kennung = UUID.randomUUID().toString();
        Path ziel = ordner.resolve(kennung);
        try {
            Instant stand = Sicherungsdatei.auspacken(ein, ziel);
            String url = "jdbc:h2:file:" + ziel.resolve("apollon").toString().replace('\\', '/') + ";IFEXISTS=TRUE";
            pruefeOhneProgrammcode(url);
            return anhebenUndLesen(kennung, stand, url);
        } catch (IOException | RuntimeException e) {
            Tausch.loesche(ziel);
            throw e;
        }
    }

    /**
     * Sichert den heutigen Stand, merkt die geprüfte Sicherung vor und startet neu. Scheitert ein Schritt vor dem
     * Vormerken, bleibt alles, wie es war.
     */
    public Antwort zurueckspielen(String kennung) throws IOException {
        if (kennung == null || !Tausch.KENNUNG.matcher(kennung).matches()) throw new IllegalArgumentException("Unbekannte Sicherung.");
        Path ordner = daten.resolve(Tausch.ORDNER).resolve(kennung);
        if (!Files.isRegularFile(ordner.resolve(Sicherungsdatei.DATENBANK))) {
            throw new IllegalArgumentException("Die geprüfte Sicherung ist nicht mehr da. Bitte die Datei noch einmal wählen.");
        }
        kiSchluesselBehalten("jdbc:h2:file:" + ordner.resolve("apollon").toString().replace('\\', '/') + ";IFEXISTS=TRUE");
        Path vorher = sichern("vor-zurueckspielen");
        LOG.info("Vor dem Zurückspielen gesichert: {}", vorher);
        Tausch.vormerken(daten, kennung);
        boolean neu = neustart.ausloesen();
        return new Antwort(neu, neu
                ? "Apollon startet neu und spielt die Sicherung zurück. Das dauert etwa eine halbe Minute."
                : "Die Sicherung ist vorgemerkt. Bitte Apollon beenden und neu starten, dann wird sie zurückgespielt.");
    }

    /**
     * In einer Datenbank kann Programmcode stecken (Trigger, eigene Funktionen). Apollon legt beides nie an, eine
     * Sicherung mit solchem Code ist also keine von Apollon und wird vor dem Anheben abgelehnt.
     */
    private static void pruefeOhneProgrammcode(String url) {
        try (Connection c = DriverManager.getConnection(url, "apollon", ""); Statement s = c.createStatement()) {
            if (anzahl(s, "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TRIGGERS") > 0
                    || anzahl(s, "SELECT COUNT(*) FROM INFORMATION_SCHEMA.ROUTINES WHERE ROUTINE_SCHEMA <> 'INFORMATION_SCHEMA'") > 0) {
                throw new Sicherungsdatei.Ungueltig(Sicherungsdatei.KEINE);
            }
        } catch (SQLException e) {
            LOG.info("Sicherung lässt sich nicht öffnen: {}", e.getMessage());
            // 28000: falscher Benutzer oder falsches Kennwort, also eine fremde Datenbank
            throw new Sicherungsdatei.Ungueltig("28000".equals(e.getSQLState())
                    ? Sicherungsdatei.KEINE : Sicherungsdatei.BESCHAEDIGT);
        }
    }

    private Pruefung anhebenUndLesen(String kennung, Instant stand, String url) {
        Flyway flyway = Flyway.configure().dataSource(url, "apollon", "").load();
        MigrationInfoService info = flyway.info();
        if (info.applied().length == 0) throw new Sicherungsdatei.Ungueltig(Sicherungsdatei.KEINE);
        MigrationVersion bekannt = Arrays.stream(info.all()).filter(i -> !i.getState().name().startsWith("FUTURE"))
                .map(MigrationInfo::getVersion).max(MigrationVersion::compareTo).orElse(MigrationVersion.EMPTY);
        MigrationInfo zukunft = Arrays.stream(info.all()).filter(i -> i.getState().name().startsWith("FUTURE"))
                .max((a, b) -> a.getVersion().compareTo(b.getVersion())).orElse(null);
        if (zukunft != null) {
            throw new Sicherungsdatei.Ungueltig("Die Sicherung stammt aus einer neueren Version von Apollon (Stand V"
                    + zukunft.getVersion() + ", dieses Programm kennt bis V" + bekannt + "). Bitte zuerst Apollon aktualisieren.");
        }
        String von = info.current().getVersion().getVersion();
        try {
            flyway.migrate();
        } catch (RuntimeException e) {
            LOG.info("Sicherung lässt sich nicht anheben: {}", e.getMessage());
            throw new Sicherungsdatei.Ungueltig(Sicherungsdatei.BESCHAEDIGT);
        }
        String bis = flyway.info().current().getVersion().getVersion();
        try (Connection c = DriverManager.getConnection(url, "apollon", "")) {
            List<TurnierInfo> turniere = new ArrayList<>();
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("""
                    SELECT t.id, t.name, t.datum, t.abgeschlossen,
                           (SELECT COUNT(*) FROM teilnehmer x WHERE x.turnier_id = t.id) AS teilnehmer
                    FROM turnier t ORDER BY t.datum DESC, t.id DESC""")) {
                while (r.next()) {
                    turniere.add(new TurnierInfo(r.getLong("id"), r.getString("name"), r.getObject("datum", LocalDate.class),
                            r.getInt("teilnehmer"), r.getBoolean("abgeschlossen")));
                }
            }
            int schuetzen;
            try (Statement s = c.createStatement()) {
                schuetzen = anzahl(s, "SELECT COUNT(*) FROM schuetze");
            }
            return new Pruefung(kennung, stand, von, bis, turniere, schuetzen);
        } catch (SQLException e) {
            throw new Sicherungsdatei.Ungueltig(Sicherungsdatei.BESCHAEDIGT);
        }
    }

    /**
     * Enthält die Sicherung keinen Schlüssel für die KI, bleibt der dieses Laptops (14 M1 Punkt 6). Der Schlüssel geht
     * dabei nur von Datenbank zu Datenbank, nie ins Log.
     */
    private void kiSchluesselBehalten(String url) {
        List<String[]> laptop = jdbc.query("SELECT schluessel, modell, proxy, workspace FROM ki_einstellung WHERE id = 1",
                (r, i) -> new String[]{r.getString(1), r.getString(2), r.getString(3), r.getString(4)});
        if (laptop.isEmpty() || laptop.get(0)[0] == null || laptop.get(0)[0].isBlank()) return;
        String[] l = laptop.get(0);
        try (Connection c = DriverManager.getConnection(url, "apollon", "")) {
            String vorhanden = null;
            boolean zeile = false;
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT schluessel FROM ki_einstellung WHERE id = 1")) {
                if (r.next()) {
                    zeile = true;
                    vorhanden = r.getString(1);
                }
            }
            if (vorhanden != null && !vorhanden.isBlank()) return;
            String sql = zeile
                    ? "UPDATE ki_einstellung SET schluessel = ?, workspace = ? WHERE id = 1"
                    : "INSERT INTO ki_einstellung (schluessel, workspace, modell, proxy, id, geaendert_am) VALUES (?, ?, ?, ?, 1, CURRENT_TIMESTAMP)";
            try (PreparedStatement p = c.prepareStatement(sql)) {
                p.setString(1, l[0]);
                p.setString(2, l[3]);
                if (!zeile) {
                    p.setString(3, l[1]);
                    p.setString(4, l[2]);
                }
                p.executeUpdate();
            }
        } catch (SQLException e) {
            LOG.warn("Schlüssel der KI ließ sich nicht in die Sicherung übernehmen: {}", e.getErrorCode());
        }
    }

    /** Ältere geprüfte Sicherungen weg, eine vorgemerkte bleibt. */
    private static void aufraeumen(Path ordner) throws IOException {
        if (!Files.isDirectory(ordner)) return;
        String vorgemerkt = Files.isRegularFile(ordner.resolve(Tausch.VORMERKUNG))
                ? Files.readString(ordner.resolve(Tausch.VORMERKUNG)).trim() : "";
        try (Stream<Path> s = Files.list(ordner)) {
            for (Path p : s.filter(Files::isDirectory).toList()) {
                if (!p.getFileName().toString().equals(vorgemerkt)) Tausch.loesche(p);
            }
        }
    }

    private static int anzahl(Statement s, String sql) throws SQLException {
        try (ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getInt(1);
        }
    }
}
