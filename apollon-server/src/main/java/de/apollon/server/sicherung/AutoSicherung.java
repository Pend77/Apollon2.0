package de.apollon.server.sicherung;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Automatische Sicherung (14 M2, 04 Nr. 66): alle 5 Minuten, wenn sich etwas geändert hat, und beim Beenden. In den
 * Unterordner {@value ZurueckspielService#SICHERUNGEN} und auf Wunsch zusätzlich in einen zweiten Ordner. Scheitert eine
 * Sicherung, läuft die Eingabe weiter, Startseite und Station 5 zeigen einen Hinweis.
 * <p>
 * Beim Beenden reicht die Zeit oft nicht, weil das Fenster einfach geschlossen wird. Verlass ist deshalb auf die letzte
 * regelmäßige Sicherung.
 */
@Component
public class AutoSicherung {

    private static final Logger LOG = LoggerFactory.getLogger(AutoSicherung.class);
    static final String PRAEFIX = "apollon-auto-";
    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final Pattern NAME = Pattern.compile(Pattern.quote(PRAEFIX) + "(\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2})\\.zip");

    private final JdbcTemplate jdbc;
    private final Aenderungszaehler zaehler;
    private final Path ordner;
    /** In Tests mit Datenbank im Speicher gibt es nichts zu sichern, und der Datenordner wäre der echte. */
    private final boolean aktiv;

    private long gesichertBei;
    private volatile Instant letzte;
    private volatile String fehler;
    private volatile String fehlerZweitordner;

    public AutoSicherung(JdbcTemplate jdbc, Aenderungszaehler zaehler,
                         @Value("${apollon.datenverzeichnis}") String datenverzeichnis,
                         @Value("${spring.datasource.url}") String url) {
        this.jdbc = jdbc;
        this.zaehler = zaehler;
        this.ordner = Path.of(datenverzeichnis).toAbsolutePath().resolve(ZurueckspielService.SICHERUNGEN);
        this.aktiv = !url.contains(":mem:");
        this.gesichertBei = zaehler.stand();
    }

    /** Eine automatische Sicherung in der Liste. */
    public record Eintrag(String name, Instant zeit, long groesse) {
    }

    /**
     * @param fehler            warum die letzte Sicherung scheiterte, null wenn sie klappte
     * @param fehlerZweitordner warum der zweite Ordner nicht ging, null wenn er ging oder keiner gewählt ist
     */
    public record Stand(Instant letzte, String fehler, String fehlerZweitordner, String zweitordner, String ordner,
                        List<Eintrag> sicherungen) {
    }

    @Scheduled(fixedDelayString = "${apollon.sicherung.abstand-ms:300000}", initialDelayString = "${apollon.sicherung.abstand-ms:300000}")
    void regelmaessig() {
        if (aktiv) sichereWennGeaendert();
    }

    @EventListener(ContextClosedEvent.class)
    void beimBeenden() {
        if (!aktiv) return;
        try {
            sichereWennGeaendert();
        } catch (RuntimeException e) {
            LOG.warn("Sicherung beim Beenden nicht möglich: {}", e.toString());
        }
    }

    /** @return true, wenn eine neue Sicherung entstanden ist */
    public synchronized boolean sichereWennGeaendert() {
        long stand = zaehler.stand();
        if (stand == gesichertBei) return false;
        Path datei;
        try {
            datei = Sicherungsdatei.schreibe(jdbc, ordner.resolve(PRAEFIX + LocalDateTime.now().format(ZEIT) + ".zip"));
            fehler = null;
        } catch (IOException | RuntimeException e) {
            fehler = "Die automatische Sicherung ist fehlgeschlagen. Ist auf dem Laptop noch genug Platz? Die Eingabe läuft weiter.";
            LOG.error("Automatische Sicherung fehlgeschlagen: {}", e.toString());
            return false;
        }
        gesichertBei = stand;
        letzte = Instant.now();
        aufraeumen(ordner);
        zweitordner().ifPresentOrElse(z -> kopiereNach(datei, z), () -> fehlerZweitordner = null);
        return true;
    }

    private void kopiereNach(Path datei, Path zweit) {
        try {
            if (!Files.isDirectory(zweit)) throw new IOException("Ordner fehlt");
            Path vorlaeufig = zweit.resolve(datei.getFileName() + ".teil");
            Files.copy(datei, vorlaeufig, StandardCopyOption.REPLACE_EXISTING);
            Files.move(vorlaeufig, zweit.resolve(datei.getFileName()), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            aufraeumen(zweit);
            fehlerZweitordner = null;
        } catch (IOException | RuntimeException e) {
            fehlerZweitordner = "Der zweite Ordner für Sicherungen ist nicht erreichbar (" + zweit
                    + "). Ist der USB-Stick eingesteckt? Im Datenordner wird weiter gesichert.";
            LOG.warn("Zweiter Ordner für Sicherungen nicht erreichbar: {}", e.toString());
        }
    }

    /** Löscht nach {@link Aufbewahrung}, nur automatische Sicherungen. */
    private static void aufraeumen(Path ordner) {
        try {
            List<Aufbewahrung.Datei<Path>> dateien = new ArrayList<>();
            for (Path p : automatische(ordner)) zeit(p).ifPresent(z -> dateien.add(new Aufbewahrung.Datei<>(p, z)));
            for (var d : Aufbewahrung.zuLoeschen(dateien, LocalDate.now())) Files.deleteIfExists(d.kennung());
        } catch (IOException e) {
            LOG.warn("Alte Sicherungen nicht gelöscht: {}", e.toString());
        }
    }

    private static List<Path> automatische(Path ordner) throws IOException {
        if (!Files.isDirectory(ordner)) return List.of();
        try (Stream<Path> s = Files.list(ordner)) {
            return s.filter(p -> NAME.matcher(p.getFileName().toString()).matches()).toList();
        }
    }

    private static java.util.Optional<LocalDateTime> zeit(Path p) {
        Matcher m = NAME.matcher(p.getFileName().toString());
        if (!m.matches()) return java.util.Optional.empty();
        try {
            return java.util.Optional.of(LocalDateTime.parse(m.group(1), ZEIT));
        } catch (DateTimeParseException e) {
            return java.util.Optional.empty();
        }
    }

    /** Pfad einer automatischen Sicherung im Datenordner, nur über ihren Namen, nie über einen Pfad. */
    public Path datei(String name) {
        if (name == null || !NAME.matcher(name).matches()) throw new IllegalArgumentException("Diese Sicherung gibt es nicht.");
        Path p = ordner.resolve(name);
        if (!Files.isRegularFile(p)) throw new IllegalArgumentException("Diese Sicherung gibt es nicht mehr.");
        return p;
    }

    public java.util.Optional<Path> zweitordner() {
        List<String> z = jdbc.queryForList("SELECT zweitordner FROM sicherung_einstellung WHERE id = 1", String.class);
        return z.isEmpty() || z.get(0) == null || z.get(0).isBlank() ? java.util.Optional.empty() : java.util.Optional.of(Path.of(z.get(0)));
    }

    /** Leer oder null schaltet den zweiten Ordner ab. */
    public void zweitordnerSetzen(String pfad) {
        String wert = pfad == null || pfad.isBlank() ? null : pfad.trim();
        if (wert != null) {
            Path p;
            try {
                p = Path.of(wert);
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Wie lautet der Ordner? Zum Beispiel E:\\Sicherungen.");
            }
            if (!p.isAbsolute()) throw new IllegalArgumentException("Wie lautet der Ordner mit Laufwerk? Zum Beispiel E:\\Sicherungen.");
            if (p.toAbsolutePath().normalize().startsWith(ordner.getParent())) {
                throw new IllegalArgumentException("Der zweite Ordner soll nicht im Datenordner liegen, sonst hilft er beim Ausfall des Laptops nicht.");
            }
        }
        if (jdbc.update("UPDATE sicherung_einstellung SET zweitordner = ? WHERE id = 1", wert) == 0) {
            jdbc.update("INSERT INTO sicherung_einstellung (id, zweitordner) VALUES (1, ?)", wert);
        }
        fehlerZweitordner = null;
    }

    /** Hinweis für Startseite und Station 5, null wenn alles in Ordnung ist. */
    public String hinweis() {
        return fehler != null ? fehler : fehlerZweitordner;
    }

    public Stand stand() throws IOException {
        List<Eintrag> liste = new ArrayList<>();
        for (Path p : automatische(ordner)) {
            var z = zeit(p);
            if (z.isPresent()) liste.add(new Eintrag(p.getFileName().toString(), z.get().atZone(ZoneId.systemDefault()).toInstant(), Files.size(p)));
        }
        liste.sort(Comparator.comparing(Eintrag::zeit).reversed());
        return new Stand(letzte, fehler, fehlerZweitordner, zweitordner().map(Path::toString).orElse(null), ordner.toString(), liste);
    }
}
