package de.apollon.server.upload;

import de.apollon.server.ki.KiZertifikate;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPReply;
import org.apache.commons.net.ftp.FTPSClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.function.Supplier;

/**
 * Legt eine Datei per FTP auf einem Webserver ab (14 M16, 04 Nr. 80). Vorgabe ist die verschlüsselte Verbindung (FTPS):
 * Zertifikat und Name des Servers werden geprüft, bevor Benutzer und Passwort hinausgehen, und die Datei selbst geht
 * ebenfalls verschlüsselt. Port 990 heißt, dass der Server von Anfang an verschlüsselt spricht.
 */
@Component
public class FtpVersand {

    /** @param verschluesselt false = altes FTP, dann ist das Passwort im Netz lesbar */
    record Ziel(String server, int port, boolean verschluesselt, String benutzer, String passwort, String ordner) {
        @Override
        public String toString() {
            return benutzer + "@" + server + ":" + port;
        }
    }

    private static final Logger LOG = LoggerFactory.getLogger(FtpVersand.class);

    private final Supplier<SSLContext> zertifikate;

    @Autowired
    public FtpVersand() {
        this(KiZertifikate::kontext);
    }

    FtpVersand(Supplier<SSLContext> zertifikate) {
        this.zertifikate = zertifikate;
    }

    /** Meldet sich an und geht in den Ordner. Mit Inhalt wird zusätzlich die Datei abgelegt. */
    void senden(Ziel z, String datei, byte[] inhalt) {
        FTPClient c = z.verschluesselt() ? sicher(z) : new FTPClient();
        String schritt = "Der Server " + z.server() + " ist nicht erreichbar. Stimmen Adresse und Port, und gibt es Internet?";
        try {
            c.setConnectTimeout(10_000);
            c.setDefaultTimeout(20_000);
            c.setDataTimeout(Duration.ofSeconds(20));
            c.setAutodetectUTF8(true);
            c.connect(z.server(), z.port());
            schritt = "Die Verbindung zu " + z.server() + " ist abgerissen.";
            if (!FTPReply.isPositiveCompletion(c.getReplyCode())) throw abgelehnt(c, "Der Server " + z.server() + " nimmt gerade keine Verbindung an.");
            if (!c.login(z.benutzer(), z.passwort())) throw abgelehnt(c, "Der Server lehnt die Anmeldung ab. Stimmen Benutzername und Passwort?");
            if (c instanceof FTPSClient s) {
                s.execPBSZ(0);
                s.execPROT("P");
            }
            c.enterLocalPassiveMode();
            if (z.ordner() != null && !c.changeWorkingDirectory(z.ordner())) throw abgelehnt(c, "Den Ordner " + z.ordner() + " gibt es auf dem Server nicht.");
            if (inhalt != null) {
                c.setFileType(FTP.BINARY_FILE_TYPE);
                if (!c.storeFile(datei, new ByteArrayInputStream(inhalt))) throw abgelehnt(c, "Der Server hat die Datei " + datei + " nicht angenommen. Darf der Benutzer in diesen Ordner schreiben?");
            }
            c.logout();
        } catch (UnknownHostException ex) {
            throw fehler(z, "Den Server " + z.server() + " gibt es nicht, oder dieser Rechner hat kein Internet.", ex);
        } catch (SSLException ex) {
            throw fehler(z, "Die sichere Verbindung zu " + z.server() + " kam nicht zustande. Entweder kann der Server keine Verschlüsselung, oder sein Zertifikat passt nicht zur Adresse. Das Passwort wurde nicht gesendet.", ex);
        } catch (SocketTimeoutException ex) {
            throw fehler(z, "Der Server " + z.server() + " antwortet nicht.", ex);
        } catch (IOException ex) {
            throw fehler(z, schritt, ex);
        } finally {
            try {
                if (c.isConnected()) c.disconnect();
            } catch (IOException ex) {
                LOG.debug("FTP: Trennen ging nicht: {}", ex.toString());
            }
        }
    }

    private FTPSClient sicher(Ziel z) {
        FTPSClient c = new FTPSClient(z.port() == 990, zertifikate.get());
        // Ohne das prüft die Bibliothek nur das Zertifikat, nicht ob es zu diesem Server gehört
        c.setEndpointCheckingEnabled(true);
        return c;
    }

    /** Ins Log kommt nur der Code. Den Text des Servers bekommt das Büro nicht, er ist englisch und hilft nicht weiter. */
    private static UploadFehler abgelehnt(FTPClient c, String text) {
        LOG.warn("FTP: Server antwortet mit Code {}", c.getReplyCode());
        return new UploadFehler(text);
    }

    private static UploadFehler fehler(Ziel z, String text, IOException ex) {
        LOG.warn("FTP: {} bei {}", ex.getClass().getSimpleName(), z.server());
        return new UploadFehler(text, ex);
    }
}
