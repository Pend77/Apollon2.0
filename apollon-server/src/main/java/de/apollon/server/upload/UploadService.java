package de.apollon.server.upload;

import de.apollon.server.datei.Geheimdatei;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Ergebnisse ins Internet stellen (14 M16, Handbuch 3.1 und 13.2.3 „HTML + FTP-Upload“). Zugang in
 * {@code upload_einstellung}, das Passwort nur in {@code <daten>/upload-zugang.properties}. Es verlässt den Server nur
 * zum FTP-Server, nie zur Oberfläche und nie ins Log.
 */
@Service
public class UploadService {

    /** Was die Oberfläche sieht, ohne Passwort. Ohne Eintrag ist {@code server} null. */
    public record Einstellung(String server, int port, boolean verschluesselt, String benutzer, String ordner,
                              String webadresse, boolean passwortGesetzt, boolean bereit) {
    }

    /** @param passwort null = bleibt, wenn Server und Benutzer gleich bleiben */
    public record Aenderung(String server, Integer port, Boolean verschluesselt, String benutzer, String passwort,
                            String ordner, String webadresse) {
        @Override
        public String toString() {
            return "Aenderung[" + server + "]";
        }
    }

    public record Ergebnis(String datei, String adresse) {
    }

    static final String DATEI = "upload-zugang.properties";
    private static final Pattern SERVER = Pattern.compile("[A-Za-z0-9.-]{1,200}");
    private static final Pattern DATEINAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,90}\\.html?");
    private static final Pattern STEUERZEICHEN = Pattern.compile("\\p{Cntrl}");

    private final JdbcTemplate jdbc;
    private final FtpVersand versand;
    private final Geheimdatei geheim;

    public UploadService(JdbcTemplate jdbc, FtpVersand versand, @Value("${apollon.datenverzeichnis}") String datenverzeichnis,
                         @Value("${spring.datasource.url:}") String datenbank) {
        this.jdbc = jdbc;
        this.versand = versand;
        this.geheim = Geheimdatei.fuer(datenverzeichnis, datenbank, DATEI, "dem Zugang zum Hochladen");
    }

    public Einstellung einstellung() {
        boolean passwort = geheim.lesen("passwort") != null;
        return jdbc.query("SELECT server, port, verschluesselt, benutzer, ordner, webadresse FROM upload_einstellung", (rs, i) ->
                        new Einstellung(rs.getString(1), rs.getInt(2), rs.getBoolean(3), rs.getString(4), rs.getString(5), rs.getString(6), passwort, passwort))
                .stream().findFirst().orElse(new Einstellung(null, 21, true, null, null, null, false, false));
    }

    public Einstellung speichern(Aenderung a) {
        String server = a.server() == null ? "" : a.server().trim().replaceFirst("(?i)^ftps?://", "").replaceFirst("/+$", "");
        if (!SERVER.matcher(server).matches()) throw new IllegalArgumentException("Wie heißt der Server? Gemeint ist nur der Name, zum Beispiel ftp.verein.de.");
        String benutzer = text(a.benutzer(), 200, "Der Benutzername");
        if (benutzer == null) throw new IllegalArgumentException("Wie lautet der Benutzername?");
        int port = a.port() == null ? 21 : a.port();
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Der Port liegt zwischen 1 und 65535, meistens ist es 21.");
        String web = text(a.webadresse(), 300, "Die Adresse im Internet");
        if (web != null && !web.matches("(?i)https?://.+")) throw new IllegalArgumentException("Die Adresse im Internet beginnt mit https:// oder http://.");
        String ordner = text(a.ordner(), 300, "Der Ordner");
        if (a.passwort() != null && STEUERZEICHEN.matcher(a.passwort()).find()) throw new IllegalArgumentException("Das Passwort enthält ein Zeichen, das nicht geht.");
        Einstellung vorher = einstellung();
        // Ein gespeichertes Passwort geht nie an einen anderen Server oder für einen anderen Benutzer hinaus
        boolean anderes = !Objects.equals(vorher.server(), server) || !Objects.equals(vorher.benutzer(), benutzer);
        if (a.passwort() != null && !a.passwort().isBlank()) geheim.setzen("passwort", a.passwort());
        else if (anderes) geheim.setzen("passwort", null);
        jdbc.update("MERGE INTO upload_einstellung (id, server, port, verschluesselt, benutzer, ordner, webadresse) KEY (id) VALUES (1, ?, ?, ?, ?, ?, ?)",
                server, port, !Boolean.FALSE.equals(a.verschluesselt()), benutzer, ordner, web);
        return einstellung();
    }

    /** Zugang und Passwort vergessen. */
    public void loeschen() {
        geheim.setzen("passwort", null);
        jdbc.update("DELETE FROM upload_einstellung");
    }

    /** Anmelden und Ordner öffnen, ohne etwas abzulegen. */
    public void testen() {
        versand.senden(ziel(), null, null);
    }

    public Ergebnis hochladen(String datei, String html) {
        if (datei == null || !DATEINAME.matcher(datei).matches()) {
            throw new IllegalArgumentException("Der Dateiname darf nur Buchstaben ohne Umlaute, Ziffern, Punkt und Bindestrich enthalten und endet auf .html.");
        }
        if (html == null || html.isBlank()) throw new IllegalArgumentException("Es gibt noch keine Ergebnisse zum Hochladen.");
        versand.senden(ziel(), datei, html.getBytes(StandardCharsets.UTF_8));
        String web = einstellung().webadresse();
        return new Ergebnis(datei, web == null ? null : web.replaceFirst("/+$", "") + "/" + datei);
    }

    private FtpVersand.Ziel ziel() {
        Einstellung e = einstellung();
        if (!e.bereit()) throw new IllegalArgumentException("Wohin soll hochgeladen werden? Bitte zuerst den Zugang in den Einstellungen eintragen.");
        return new FtpVersand.Ziel(e.server(), e.port(), e.verschluesselt(), e.benutzer(), geheim.lesen("passwort"), e.ordner());
    }

    private static String text(String s, int laenge, String was) {
        if (s == null || s.isBlank()) return null;
        String t = s.trim();
        if (t.length() > laenge || STEUERZEICHEN.matcher(t).find()) throw new IllegalArgumentException(was + " ist zu lang oder enthält ein Zeichen, das nicht geht.");
        return t;
    }
}
