package de.apollon.server.upload;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Kleiner FTP-Server auf diesem Rechner, mit und ohne Verschlüsselung. Merkt sich Befehle und Dateien. */
public final class FtpTestserver implements AutoCloseable {

    public final Map<String, String> dateien = new ConcurrentHashMap<>();
    /** Alle Befehle, mit * davor, wenn sie verschlüsselt kamen. */
    public final List<String> befehle = new CopyOnWriteArrayList<>();
    private final ServerSocket steuerung;
    private final SSLContext tls;

    /** @param tls null = dieser Server kann keine Verschlüsselung */
    public FtpTestserver(SSLContext tls) throws IOException {
        this.tls = tls;
        this.steuerung = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"));
        Thread t = new Thread(() -> {
            while (!steuerung.isClosed()) {
                try (Socket s = steuerung.accept()) {
                    bediene(s);
                } catch (IOException ex) {
                    // Verbindung zu Ende oder Server geschlossen
                }
            }
        }, "ftp-test");
        t.setDaemon(true);
        t.start();
    }

    public int port() {
        return steuerung.getLocalPort();
    }

    @Override
    public void close() throws IOException {
        steuerung.close();
    }

    private void bediene(Socket roh) throws IOException {
        Socket s = roh;
        boolean sicher = false;
        boolean datenSicher = false;
        ServerSocket daten = null;
        String ordner = "/";
        BufferedReader in = leser(s);
        PrintWriter out = schreiber(s);
        antworte(out, "220 Testserver");
        for (String z = in.readLine(); z != null; z = in.readLine()) {
            befehle.add((sicher ? "*" : "") + z);
            String b = z.split(" ")[0].toUpperCase();
            String wert = z.contains(" ") ? z.substring(z.indexOf(' ') + 1) : "";
            switch (b) {
                case "AUTH" -> {
                    if (tls == null) {
                        antworte(out, "502 Nein");
                        break;
                    }
                    antworte(out, "234 Los");
                    s = umhuellt(s);
                    in = leser(s);
                    out = schreiber(s);
                    sicher = true;
                }
                case "PBSZ" -> antworte(out, "200 OK");
                case "PROT" -> {
                    datenSicher = wert.equals("P");
                    antworte(out, "200 OK");
                }
                case "USER" -> antworte(out, "331 Passwort");
                case "PASS" -> antworte(out, wert.equals("geheim-ü") ? "230 Da" : "530 Falsch");
                case "CWD" -> {
                    boolean da = wert.equals("/htdocs/bogen");
                    if (da) ordner = wert + "/";
                    antworte(out, da ? "250 OK" : "550 Fehlt");
                }
                case "PASV" -> {
                    daten = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
                    int p = daten.getLocalPort();
                    antworte(out, "227 Passiv (127,0,0,1," + p / 256 + "," + p % 256 + ")");
                }
                case "STOR" -> {
                    antworte(out, "150 Her damit");
                    try (ServerSocket d = daten; Socket ds = datenSicher ? umhuellt(d.accept()) : d.accept(); InputStream i = ds.getInputStream()) {
                        dateien.put(ordner + wert, new String(i.readAllBytes(), StandardCharsets.UTF_8));
                    }
                    antworte(out, "226 Fertig");
                }
                case "FEAT" -> antworte(out, "211-Kann\r\n UTF8\r\n211 Ende");
                case "QUIT" -> {
                    antworte(out, "221 Bis dann");
                    return;
                }
                default -> antworte(out, "200 OK");
            }
        }
    }

    private Socket umhuellt(Socket s) throws IOException {
        SSLSocket t = (SSLSocket) tls.getSocketFactory().createSocket(s, null, s.getPort(), true);
        t.setUseClientMode(false);
        t.startHandshake();
        return t;
    }

    private static BufferedReader leser(Socket s) throws IOException {
        return new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
    }

    private static PrintWriter schreiber(Socket s) throws IOException {
        return new PrintWriter(s.getOutputStream(), false, StandardCharsets.UTF_8);
    }

    private static void antworte(PrintWriter o, String text) {
        o.print(text + "\r\n");
        o.flush();
    }

    /** Selbst ausgestelltes Zertifikat für diesen Namen, erzeugt mit dem {@code keytool} des JDK. */
    static KeyStore zertifikat(Path ordner, String name) throws Exception {
        Path datei = ordner.resolve(name + ".p12");
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(), "-genkeypair", "-keyalg", "EC",
                "-alias", "t", "-dname", "CN=" + name, "-ext", "san=dns:" + name, "-storetype", "PKCS12", "-keystore", datei.toString(),
                "-storepass", "testtest").redirectErrorStream(true).start();
        String ausgabe = new String(p.getInputStream().readAllBytes());
        if (p.waitFor() != 0) throw new IllegalStateException(ausgabe);
        KeyStore k = KeyStore.getInstance("PKCS12");
        try (InputStream i = Files.newInputStream(datei)) {
            k.load(i, "testtest".toCharArray());
        }
        return k;
    }

    static SSLContext server(KeyStore k) throws Exception {
        KeyManagerFactory f = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        f.init(k, "testtest".toCharArray());
        SSLContext c = SSLContext.getInstance("TLS");
        c.init(f.getKeyManagers(), null, null);
        return c;
    }

    /** Ein Rechner, der genau diesem Zertifikat vertraut. */
    static SSLContext vertraut(KeyStore k) throws Exception {
        KeyStore nurZertifikat = KeyStore.getInstance("PKCS12");
        nurZertifikat.load(null, null);
        nurZertifikat.setCertificateEntry("t", k.getCertificate("t"));
        TrustManagerFactory f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        f.init(nurZertifikat);
        SSLContext c = SSLContext.getInstance("TLS");
        c.init(null, f.getTrustManagers(), null);
        return c;
    }
}
