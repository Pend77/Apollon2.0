package de.apollon.server.ki;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/**
 * Schlüssel der KI je Anbieter, außerhalb der Datenbank in {@code <datenverzeichnis>/ki-schluessel.properties}
 * (11 L5 Punkt 11, Entscheidung in 04 vom 26.12.2026). So enthält keine Sicherung einen Schlüssel, und beim
 * Zurückspielen bleibt der des Laptops. Die Datei wird erst als {@code .teil} geschrieben und dann umbenannt.
 * <p>
 * Läuft die Datenbank im Speicher (Tests), bleiben auch die Schlüssel nur im Speicher. So schreibt kein Test in einen
 * echten Ordner.
 */
@Component
public class KiSchluesselablage {

    /** Name der Datei im Datenverzeichnis. */
    public static final String DATEI = "ki-schluessel.properties";

    private final Path datei;
    private final Map<Anbieter, String> imSpeicher = new EnumMap<>(Anbieter.class);

    public KiSchluesselablage(@Value("${apollon.datenverzeichnis}") String datenverzeichnis,
                              @Value("${spring.datasource.url:}") String datenbank) {
        this.datei = datenbank.contains(":mem:") ? null : Path.of(datenverzeichnis).resolve(DATEI);
    }

    public synchronized String lesen(Anbieter a) {
        if (datei == null) return imSpeicher.get(a);
        return lies(datei).getProperty(a.name());
    }

    /** @param schluessel null oder leer = löschen */
    public synchronized void setzen(Anbieter a, String schluessel) {
        String s = schluessel == null || schluessel.isBlank() ? null : schluessel;
        if (datei == null) {
            if (s == null) imSpeicher.remove(a);
            else imSpeicher.put(a, s);
            return;
        }
        Properties p = lies(datei);
        if (s == null) p.remove(a.name());
        else p.setProperty(a.name(), s);
        schreibe(datei, p);
    }

    /** Für die Migration V42, die den alten Schlüssel aus der Datenbank hierher legt. */
    public static void setzen(Path ordner, Anbieter a, String schluessel) {
        Path d = ordner.resolve(DATEI);
        Properties p = lies(d);
        p.setProperty(a.name(), schluessel);
        schreibe(d, p);
    }

    private static Properties lies(Path d) {
        Properties p = new Properties();
        if (!Files.isRegularFile(d)) return p;
        try (Reader r = Files.newBufferedReader(d, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException ex) {
            throw new UncheckedIOException("Die Datei mit den Schlüsseln der KI lässt sich nicht lesen.", ex);
        }
        return p;
    }

    private static void schreibe(Path d, Properties p) {
        Path teil = d.resolveSibling(d.getFileName() + ".teil");
        try {
            Files.createDirectories(d.getParent());
            try (Writer w = Files.newBufferedWriter(teil, StandardCharsets.UTF_8)) {
                p.store(w, "Schluessel der KI je Anbieter. Nicht weitergeben. Gehoert in keine Sicherung.");
            }
            try {
                Files.move(teil, d, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(teil, d, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Die Datei mit den Schlüsseln der KI lässt sich nicht schreiben.", ex);
        }
    }
}
