package de.apollon.server.sicherung;

import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipInputStream;

/**
 * Die Sicherung als Datei (14 M1): ein ZIP, wie es H2 mit {@code BACKUP TO} schreibt, darin nur die Datenbankdatei
 * {@value #DATENBANK}. Beim Einlesen werden Namen im ZIP nie als Pfad übernommen.
 */
public final class Sicherungsdatei {

    /** Name der Datenbankdatei im Datenordner und im ZIP (H2 im Dateimodus, Name {@code apollon}). */
    public static final String DATENBANK = "apollon.mv.db";

    /** Größer wird eine Datenbank für Turniere nicht. Schützt vor ZIP-Dateien, die beim Auspacken riesig werden. */
    static final long HOECHSTENS = 2L * 1024 * 1024 * 1024;

    static final String KEINE = "Die Datei ist keine Sicherung von Apollon. Bitte die ZIP-Datei wählen, die Apollon beim Sichern erzeugt hat.";
    static final String PFAD = "Die Datei enthält unerlaubte Pfade und wird deshalb nicht eingelesen. Bitte die ZIP-Datei wählen, die Apollon beim Sichern erzeugt hat.";
    static final String BESCHAEDIGT = "Die Sicherung ist beschädigt und lässt sich nicht öffnen.";
    static final String ZU_GROSS = "Die Sicherung ist größer als 2 GB. Das ist keine Sicherung von Apollon.";

    private Sicherungsdatei() {
    }

    /** Die Datei wird abgelehnt. Der Text geht so an die Oberfläche. */
    public static class Ungueltig extends IllegalArgumentException {
        public Ungueltig(String text) {
            super(text);
        }
    }

    /**
     * Schreibt die ganze Datenbank nach {@code ziel}. Erst in eine vorläufige Datei daneben, dann umbenennen, damit
     * nie eine halbe Sicherung unter dem richtigen Namen liegt.
     */
    public static Path schreibe(JdbcTemplate jdbc, Path ziel) throws IOException {
        Path ordner = ziel.toAbsolutePath().getParent();
        Files.createDirectories(ordner);
        Path vorlaeufig = ordner.resolve(ziel.getFileName() + ".teil");
        Files.deleteIfExists(vorlaeufig);
        jdbc.execute("BACKUP TO '" + vorlaeufig.toString().replace("'", "''") + "'");
        Files.move(vorlaeufig, ziel, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        return ziel;
    }

    /**
     * Packt die Datenbankdatei aus {@code ein} nach {@code ordner}/{@value #DATENBANK}. Erlaubt ist genau ein Eintrag mit
     * genau diesem Namen. Namen mit Pfadteilen lehnt sie ab, statt sie zu bereinigen.
     *
     * @return Zeitpunkt der Sicherung aus dem ZIP, null wenn er fehlt
     */
    public static Instant auspacken(InputStream ein, Path ordner) throws IOException {
        Files.createDirectories(ordner);
        Path ziel = ordner.resolve(DATENBANK);
        Instant stand = null;
        boolean gefunden = false;
        try (ZipInputStream zip = new ZipInputStream(ein)) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                String name = e.getName();
                if (name.contains("..") || name.contains("/") || name.contains("\\") || name.contains(":")) {
                    throw new Ungueltig(PFAD);
                }
                if (e.isDirectory() || !name.equals(DATENBANK) || gefunden) throw new Ungueltig(KEINE);
                kopiere(zip, ziel);
                if (e.getLastModifiedTime() != null) stand = e.getLastModifiedTime().toInstant();
                gefunden = true;
            }
        } catch (ZipException | java.io.EOFException e) {
            throw new Ungueltig(BESCHAEDIGT);
        }
        if (!gefunden) throw new Ungueltig(KEINE);
        return stand;
    }

    private static void kopiere(InputStream ein, Path ziel) throws IOException {
        byte[] puffer = new byte[64 * 1024];
        long summe = 0;
        try (OutputStream aus = Files.newOutputStream(ziel)) {
            int n;
            while ((n = ein.read(puffer)) > 0) {
                summe += n;
                if (summe > HOECHSTENS) throw new Ungueltig(ZU_GROSS);
                aus.write(puffer, 0, n);
            }
        }
    }
}
