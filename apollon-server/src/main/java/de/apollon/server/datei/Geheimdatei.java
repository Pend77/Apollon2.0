package de.apollon.server.datei;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * Schlüssel und Passwörter in einer Datei im Datenverzeichnis, außerhalb der Datenbank. So enthält keine Sicherung eines
 * davon, und beim Zurückspielen bleiben die des Laptops. Geschrieben wird erst nach {@code .teil}, dann umbenannt.
 *
 * @param datei null = Datenbank im Speicher (Tests), dann bleibt auch das Geheimnis nur im Speicher
 * @param was   für Fehlermeldungen, z. B. „den Schlüsseln der KI“
 */
public record Geheimdatei(Path datei, String was, Properties imSpeicher) {

    public static Geheimdatei fuer(String datenverzeichnis, String datenbank, String name, String was) {
        return new Geheimdatei(datenbank.contains(":mem:") ? null : Path.of(datenverzeichnis).resolve(name), was, new Properties());
    }

    public static Geheimdatei in(Path datei, String was) {
        return new Geheimdatei(datei, was, new Properties());
    }

    public synchronized String lesen(String name) {
        return alle().getProperty(name);
    }

    /** @param wert null oder leer = löschen */
    public synchronized void setzen(String name, String wert) {
        Properties p = alle();
        if (wert == null || wert.isBlank()) p.remove(name);
        else p.setProperty(name, wert);
        if (datei != null) schreibe(p);
    }

    /** Nie den Inhalt zeigen, auch nicht im Log. */
    @Override
    public String toString() {
        return "Geheimdatei[" + datei + "]";
    }

    private Properties alle() {
        if (datei == null) return imSpeicher;
        Properties p = new Properties();
        if (!Files.isRegularFile(datei)) return p;
        try (Reader r = Files.newBufferedReader(datei, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException ex) {
            throw new UncheckedIOException("Die Datei mit " + was + " lässt sich nicht lesen.", ex);
        }
        return p;
    }

    private void schreibe(Properties p) {
        Path teil = datei.resolveSibling(datei.getFileName() + ".teil");
        try {
            Files.createDirectories(datei.toAbsolutePath().getParent());
            try (Writer w = Files.newBufferedWriter(teil, StandardCharsets.UTF_8)) {
                p.store(w, "Nicht weitergeben. Gehoert in keine Sicherung.");
            }
            try {
                Files.move(teil, datei, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(teil, datei, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Die Datei mit " + was + " lässt sich nicht schreiben.", ex);
        }
    }
}
