package de.apollon.server.protokoll;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * Wer ändert und warum, für die Dauer einer Anfrage. Die Oberfläche schickt die Begründung im Kopf
 * {@value #GRUND} (URL-kodiert) und die Bestätigung in {@value #BESTAETIGT}. So muss nicht jede API ein eigenes
 * Feld dafür haben, und der Begründungsdialog funktioniert für alle Änderungen gleich.
 */
@Component
public class Aenderungskontext extends OncePerRequestFilter {

    public static final String GRUND = "X-Apollon-Grund";
    public static final String BESTAETIGT = "X-Apollon-Bestaetigt";

    /** @param rolle z. B. "Tablet Scheibe 7", vom Dienst gesetzt, wenn die Anfrage es mitbringt */
    public record Daten(String adresse, boolean laptop, String grund, boolean bestaetigt, String rolle) {

        /** "Laptop" oder "Tablet Scheibe 7 (192.168.178.31)" */
        public String geraet() {
            String wer = rolle != null && !rolle.isBlank() ? rolle : laptop ? "Laptop" : "Gerät im WLAN";
            return laptop || adresse == null ? wer : wer + " (" + adresse + ")";
        }
    }

    /** Ohne Anfrage, z. B. in Tests, die Dienste direkt aufrufen. */
    private static final Daten OHNE = new Daten(null, true, null, false, "Programm");

    private static final ThreadLocal<Daten> AKTUELL = new ThreadLocal<>();

    public static Daten aktuell() {
        Daten d = AKTUELL.get();
        return d == null ? OHNE : d;
    }

    /** Merkt die Rolle des Geräts, z. B. aus dem Namen, den die Helfer-Eingabe mitschickt. */
    public static void rolle(String rolle) {
        Daten d = aktuell();
        if (d != OHNE && rolle != null && !rolle.isBlank()) {
            AKTUELL.set(new Daten(d.adresse(), d.laptop(), d.grund(), d.bestaetigt(), rolle));
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String grund = req.getHeader(GRUND);
        if (grund != null) grund = URLDecoder.decode(grund, StandardCharsets.UTF_8).strip();
        String adresse = req.getRemoteAddr();
        AKTUELL.set(new Daten(adresse, laptop(adresse), grund == null || grund.isEmpty() ? null : grund,
                "true".equalsIgnoreCase(req.getHeader(BESTAETIGT)), null));
        try {
            chain.doFilter(req, res);
        } finally {
            AKTUELL.remove();
        }
    }

    private static boolean laptop(String adresse) {
        try {
            return adresse == null || InetAddress.getByName(adresse).isLoopbackAddress();
        } catch (IOException e) {
            return false;
        }
    }
}
