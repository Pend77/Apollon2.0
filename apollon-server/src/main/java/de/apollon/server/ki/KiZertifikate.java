package de.apollon.server.ki;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedTrustManager;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Zertifikate für die Verbindung zur KI (11 Aufgabe L4 Punkt 4). Java prüft gegen seinen eigenen Speicher. Bricht ein
 * Virenscanner oder ein Firmennetz HTTPS auf, kennt nur Windows dessen Stammzertifikat: Der Browser geht, Apollon
 * nicht. Unter Windows gilt deshalb zusätzlich der Speicher „Windows-ROOT“ (Modul {@code jdk.crypto.mscapi}, im
 * Installationspaket enthalten).
 * <p>
 * Die Prüfung wird nie abgeschaltet: Eine Kette gilt nur, wenn einer der Speicher sie vollständig bestätigt, und der
 * Rechnername wird weiter geprüft, weil die erweiterten Methoden mit Socket und SSLEngine weitergereicht werden.
 */
public final class KiZertifikate {

    private static final Logger LOG = LoggerFactory.getLogger(KiZertifikate.class);

    private static volatile SSLContext standard;

    private KiZertifikate() {
    }

    /** SSL-Kontext für den HttpClient der KI: unter Windows Java und Windows-ROOT, sonst der von Java. */
    public static SSLContext kontext() {
        SSLContext k = standard;
        if (k == null) {
            synchronized (KiZertifikate.class) {
                if (standard == null) standard = erzeuge();
                k = standard;
            }
        }
        return k;
    }

    private static SSLContext erzeuge() {
        try {
            List<X509ExtendedTrustManager> speicher = new ArrayList<>();
            speicher.add(pruefer(null));
            if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) {
                try {
                    KeyStore win = KeyStore.getInstance("Windows-ROOT");
                    win.load(null, null);
                    speicher.add(pruefer(win));
                } catch (GeneralSecurityException | java.io.IOException ex) {
                    LOG.warn("Der Zertifikatsspeicher von Windows ist nicht lesbar, es gilt nur der von Java: {}", ex.toString());
                }
            }
            return kontext(speicher);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("SSL lässt sich nicht einrichten", ex);
        }
    }

    /** Prüfer für einen Speicher, null = der Speicher von Java. */
    static X509ExtendedTrustManager pruefer(KeyStore speicher) throws GeneralSecurityException {
        TrustManagerFactory f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        f.init(speicher);
        for (TrustManager t : f.getTrustManagers()) {
            if (t instanceof X509ExtendedTrustManager x) return x;
        }
        throw new GeneralSecurityException("Kein Prüfer für X.509 gefunden");
    }

    /** Kontext, der eine Kette annimmt, wenn einer der Prüfer sie annimmt. Paketweit für den Test. */
    static SSLContext kontext(List<X509ExtendedTrustManager> pruefer) throws GeneralSecurityException {
        SSLContext k = SSLContext.getInstance("TLS");
        k.init(null, new TrustManager[]{new EinerReicht(List.copyOf(pruefer))}, null);
        return k;
    }

    /** Nimmt eine Serverkette an, wenn einer der Prüfer sie vollständig annimmt. Sonst der Fehler des ersten. */
    private static final class EinerReicht extends X509ExtendedTrustManager {

        private final List<X509ExtendedTrustManager> pruefer;

        EinerReicht(List<X509ExtendedTrustManager> pruefer) {
            this.pruefer = pruefer;
        }

        private interface Pruefung {
            void pruefe(X509ExtendedTrustManager t) throws CertificateException;
        }

        private void einer(Pruefung p) throws CertificateException {
            CertificateException erster = null;
            for (X509ExtendedTrustManager t : pruefer) {
                try {
                    p.pruefe(t);
                    return;
                } catch (CertificateException ex) {
                    if (erster == null) erster = ex;
                }
            }
            throw erster != null ? erster : new CertificateException("Kein Zertifikatsspeicher vorhanden");
        }

        @Override
        public void checkServerTrusted(X509Certificate[] kette, String art, Socket s) throws CertificateException {
            einer(t -> t.checkServerTrusted(kette, art, s));
        }

        @Override
        public void checkServerTrusted(X509Certificate[] kette, String art, SSLEngine e) throws CertificateException {
            einer(t -> t.checkServerTrusted(kette, art, e));
        }

        @Override
        public void checkServerTrusted(X509Certificate[] kette, String art) throws CertificateException {
            einer(t -> t.checkServerTrusted(kette, art));
        }

        @Override
        public void checkClientTrusted(X509Certificate[] kette, String art, Socket s) throws CertificateException {
            einer(t -> t.checkClientTrusted(kette, art, s));
        }

        @Override
        public void checkClientTrusted(X509Certificate[] kette, String art, SSLEngine e) throws CertificateException {
            einer(t -> t.checkClientTrusted(kette, art, e));
        }

        @Override
        public void checkClientTrusted(X509Certificate[] kette, String art) throws CertificateException {
            einer(t -> t.checkClientTrusted(kette, art));
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return pruefer.stream().flatMap(t -> java.util.Arrays.stream(t.getAcceptedIssuers())).toArray(X509Certificate[]::new);
        }
    }
}
