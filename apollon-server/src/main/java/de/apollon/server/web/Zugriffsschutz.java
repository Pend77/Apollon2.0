package de.apollon.server.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Turnierleitung nur am Laptop (README „Sicherheit“). Der Laptop ist der Rechner, auf dem der Server läuft: Zugriff
 * über localhost oder über eine seiner eigenen Adressen im WLAN. Alle anderen Geräte dürfen nur Ergebnisse ihrer
 * Scheibe erfassen und den Monitor sehen. Geprüft wird im Server an der Absenderadresse, die Oberfläche blendet nur aus.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class Zugriffsschutz extends OncePerRequestFilter {

    /** Was Tablets und Handys im WLAN aufrufen dürfen: Methode und Pfad. */
    private record Freigabe(String methode, Pattern pfad) {
        boolean passt(HttpServletRequest req) {
            return methode.equals(req.getMethod()) && pfad.matcher(req.getRequestURI()).matches();
        }
    }

    private static Freigabe f(String methode, String pfad) {
        return new Freigabe(methode, Pattern.compile(pfad));
    }

    private static final List<Freigabe> WLAN = List.of(
            // Startseite der Eingabe: welche Turniere gibt es
            f("GET", "/api/wizard/turnier/liste"),
            // Pfeil- und Summeneingabe einer Scheibe (der Server prüft, dass nur Schützen dieser Scheibe kommen)
            f("GET", "/api/turnier/\\d+/eingabe"),
            f("GET", "/api/turnier/\\d+/eingabe/\\d+/\\d+"),
            f("PUT", "/api/turnier/\\d+/eingabe/\\d+/\\d+"),
            f("POST", "/api/turnier/\\d+/eingabe/pruefen"),
            // Foto des Papierzettels, nur hochladen (13 B9)
            f("POST", "/api/turnier/\\d+/zettelfoto/\\d+/\\d+/\\d+"),
            // Eingabe eines Finalmatches (07 D3). Die Zettelerfassung bleibt am Laptop.
            f("GET", "/api/turnier/\\d+/eingabe/finale/\\d+"),
            f("PUT", "/api/turnier/\\d+/eingabe/finale/\\d+"),
            f("POST", "/api/plausibilitaet"),
            // Monitor, nur lesend
            f("GET", "/api/turnier/\\d+/monitor"),
            f("GET", "/api/turnier/\\d+/monitor/strom"),
            f("GET", "/api/turnier/\\d+/logo"),
            // Öffentlicher Finalbaum (07 D4)
            f("GET", "/api/turnier/\\d+/finalbaum"),
            // Liga (14 M21): laufender Wettkampftag, Eingabe eines Matches
            f("GET", "/api/liga"),
            f("GET", "/api/liga/\\d+/anzeige"),
            f("GET", "/api/liga/\\d+/eingabe/\\d+"),
            f("PUT", "/api/liga/\\d+/eingabe/\\d+"),
            f("GET", "/api/system/zugriff"));

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // Seiten und Dateien der Oberfläche darf jeder laden. Die Seiten der Turnierleitung holen ihre Daten über
        // die API und bekommen dort nichts. Die Oberfläche zeigt stattdessen einen Hinweis.
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (laptop(req.getRemoteAddr()) || WLAN.stream().anyMatch(fr -> fr.passt(req))) {
            chain.doFilter(req, res);
            return;
        }
        res.setStatus(HttpServletResponse.SC_FORBIDDEN);
        res.setContentType("application/problem+json");
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Nur am Laptop\",\"status\":403,"
                + "\"detail\":\"Das geht nur am Laptop der Turnierleitung. Auf Tablets und Handys gibt es die Eingabe "
                + "der Ergebnisse und den Monitor.\"}");
    }

    /** Laptop: localhost oder eine eigene Adresse dieses Rechners (wenn der Laptop seine WLAN-Adresse aufruft). */
    public static boolean laptop(String adresse) {
        if (adresse == null) return true;
        try {
            InetAddress a = InetAddress.getByName(adresse);
            return a.isLoopbackAddress() || a.isAnyLocalAddress() || NetworkInterface.getByInetAddress(a) != null;
        } catch (IOException e) {
            return false;
        }
    }
}
