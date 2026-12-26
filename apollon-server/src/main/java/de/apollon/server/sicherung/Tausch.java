package de.apollon.server.sicherung;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Tauscht die Datenbank gegen eine geprüfte Sicherung (14 M1 Punkt 5). Läuft beim Start, bevor die Datenbank geöffnet
 * wird, denn H2 sperrt die Datei im Betrieb.
 * <p>
 * Ablauf: Die alte Datei wird zu {@code apollon.mv.db.alt-<Zeit>} umbenannt, die geprüfte an ihren Platz, erst danach
 * fällt die Vormerkung weg. Bricht das mittendrin ab (Strom weg), steht die Vormerkung noch und der nächste Start macht
 * den Tausch fertig. Es entsteht nie eine leere Datenbank, und der alte Stand bleibt als Datei erhalten.
 */
public final class Tausch {

    private static final Logger LOG = LoggerFactory.getLogger(Tausch.class);

    /** Unterordner des Datenordners mit den geprüften Sicherungen und der Vormerkung. */
    public static final String ORDNER = "zurueckspielen";
    static final String VORMERKUNG = "vorgemerkt";
    static final Pattern KENNUNG = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    /** Was der letzte Tausch in diesem Programmlauf getan hat, für die Seite Sicherung. */
    public record Ergebnis(Instant zeit, Path alteDatei, String fehler) {
    }

    private static volatile Ergebnis letztes;

    private Tausch() {
    }

    public static Optional<Ergebnis> letztes() {
        return Optional.ofNullable(letztes);
    }

    /** Merkt die geprüfte Sicherung mit dieser Kennung für den nächsten Start vor. Schreibt erst vorläufig, dann umbenennen. */
    public static void vormerken(Path datenverzeichnis, String kennung) throws IOException {
        if (!KENNUNG.matcher(kennung).matches()) throw new IllegalArgumentException("Unbekannte Sicherung.");
        Path ordner = datenverzeichnis.resolve(ORDNER);
        if (!Files.isRegularFile(ordner.resolve(kennung).resolve(Sicherungsdatei.DATENBANK))) {
            throw new IllegalArgumentException("Die geprüfte Sicherung ist nicht mehr da. Bitte die Datei noch einmal wählen.");
        }
        Path vorlaeufig = ordner.resolve(VORMERKUNG + ".teil");
        Files.writeString(vorlaeufig, kennung);
        Files.move(vorlaeufig, ordner.resolve(VORMERKUNG), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public static boolean vorgemerkt(Path datenverzeichnis) {
        return Files.isRegularFile(datenverzeichnis.resolve(ORDNER).resolve(VORMERKUNG));
    }

    /**
     * Führt einen vorgemerkten Tausch aus, auch einen halb fertigen. Ohne Vormerkung passiert nichts.
     *
     * @return was getauscht wurde, leer ohne Vormerkung
     */
    public static Optional<Ergebnis> fuehreAus(Path datenverzeichnis) {
        Path ordner = datenverzeichnis.resolve(ORDNER);
        Path vormerkung = ordner.resolve(VORMERKUNG);
        if (!Files.isRegularFile(vormerkung)) return Optional.empty();
        Ergebnis e;
        try {
            e = tausche(datenverzeichnis, ordner, vormerkung);
            LOG.info("Sicherung zurückgespielt. Der vorige Stand liegt in {}", e.alteDatei());
        } catch (IOException | RuntimeException ex) {
            // Die Vormerkung bleibt, der nächste Start versucht es noch einmal. Die alte Datei ist nicht verloren.
            LOG.error("Sicherung ließ sich nicht zurückspielen: {}", ex.toString());
            e = new Ergebnis(Instant.now(), null, "Die Sicherung ließ sich nicht zurückspielen (" + ex.getMessage() + ").");
        }
        letztes = e;
        return Optional.of(e);
    }

    private static Ergebnis tausche(Path daten, Path ordner, Path vormerkung) throws IOException {
        String kennung = Files.readString(vormerkung).trim();
        if (!KENNUNG.matcher(kennung).matches()) {
            Files.delete(vormerkung);
            throw new IOException("Vormerkung ungültig, nichts getauscht");
        }
        Path neu = ordner.resolve(kennung).resolve(Sicherungsdatei.DATENBANK);
        Path aktiv = daten.resolve(Sicherungsdatei.DATENBANK);
        Path alt = null;
        if (Files.isRegularFile(neu)) {
            if (Files.exists(aktiv)) {
                alt = daten.resolve(Sicherungsdatei.DATENBANK + ".alt-" + LocalDateTime.now().format(ZEIT));
                Files.move(aktiv, alt, StandardCopyOption.ATOMIC_MOVE);
            }
            Files.move(neu, aktiv, StandardCopyOption.ATOMIC_MOVE);
        } else if (!Files.exists(aktiv)) {
            // Kann nur passieren, wenn jemand von Hand Dateien verschoben hat. Lieber den letzten alten Stand als leer.
            Path letzte = neuesteAlte(daten).orElseThrow(() -> new IOException("weder Sicherung noch Datenbank vorhanden"));
            Files.move(letzte, aktiv, StandardCopyOption.ATOMIC_MOVE);
        }
        // Erst jetzt ist der Tausch fertig.
        Files.delete(vormerkung);
        loesche(ordner.resolve(kennung));
        return new Ergebnis(Instant.now(), alt, null);
    }

    /** Holt nach einem gescheiterten Start den vorigen Stand zurück (die zurückgespielte Datei bleibt daneben liegen). */
    public static void rueckgaengig(Path datenverzeichnis, Path alt) throws IOException {
        Path aktiv = datenverzeichnis.resolve(Sicherungsdatei.DATENBANK);
        if (Files.exists(aktiv)) {
            Files.move(aktiv, datenverzeichnis.resolve(Sicherungsdatei.DATENBANK + ".fehlgeschlagen-"
                    + LocalDateTime.now().format(ZEIT)), StandardCopyOption.ATOMIC_MOVE);
        }
        Files.move(alt, aktiv, StandardCopyOption.ATOMIC_MOVE);
        letztes = new Ergebnis(Instant.now(), null,
                "Mit der Sicherung ließ sich Apollon nicht starten. Der vorige Stand ist wieder da.");
    }

    private static Optional<Path> neuesteAlte(Path daten) throws IOException {
        try (Stream<Path> s = Files.list(daten)) {
            return s.filter(p -> p.getFileName().toString().startsWith(Sicherungsdatei.DATENBANK + ".alt-"))
                    .max(Comparator.comparing(p -> p.getFileName().toString()));
        }
    }

    static void loesche(Path ordner) throws IOException {
        if (!Files.exists(ordner)) return;
        try (Stream<Path> s = Files.walk(ordner)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }
}
