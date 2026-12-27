package de.apollon.server.sicherung;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Zählt erfolgreiche Änderungen über die API (14 M2 Punkt 2). Jede Änderung an den Daten kommt als POST, PUT, PATCH oder
 * DELETE unter {@code /api/}. Einige POST ändern nichts (Prüfen, Vorschau), sie lösen höchstens eine Sicherung zu viel aus.
 */
@Component
public class Aenderungszaehler extends OncePerRequestFilter {

    private static final Set<String> AENDERND = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final AtomicLong stand = new AtomicLong();

    public long stand() {
        return stand.get();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String pfad = request.getRequestURI();
        return !AENDERND.contains(request.getMethod()) || !pfad.startsWith("/api/") || pfad.startsWith("/api/sicherung");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            chain.doFilter(request, response);
        } finally {
            if (response.getStatus() < 400) stand.incrementAndGet();
        }
    }
}
