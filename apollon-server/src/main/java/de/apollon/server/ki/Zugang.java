package de.apollon.server.ki;

import java.net.URI;

/**
 * Alles, was Apollon für eine Anfrage an den gewählten Anbieter braucht (11 Aufgabe L5).
 *
 * @param adresse   Grundadresse ohne Schrägstrich am Ende, bei „Andere“ mit Pfad (z. B. http://localhost:11434/v1)
 * @param proxy     „host:port“, leer = Proxy-Einstellungen des Rechners
 * @param workspace nur Anthropic: ID für den Header anthropic-workspace-id, leer = ohne (11 L4 Punkt 7)
 */
public record Zugang(Anbieter anbieter, String schluessel, String modell, String adresse, String proxy, String workspace) {

    public Zugang {
        if (adresse != null && adresse.endsWith("/")) adresse = adresse.substring(0, adresse.length() - 1);
    }

    public boolean mitSchluessel() {
        return schluessel != null && !schluessel.isBlank();
    }

    public boolean eingerichtet() {
        return anbieter.schluesselNoetig() ? mitSchluessel() && adresse != null : adresse != null && !adresse.isBlank();
    }

    public boolean mitWorkspace() {
        return workspace != null && !workspace.isBlank();
    }

    public boolean mitProxy() {
        return proxy != null && !proxy.isBlank();
    }

    /** Läuft das Modell auf diesem Rechner? Dann verlässt kein Dokument den Laptop (L5 Punkt 7). */
    public boolean lokal() {
        if (adresse == null) return false;
        try {
            String host = URI.create(adresse).getHost();
            return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "[::1]".equals(host) || "::1".equals(host);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Ohne Schlüssel, damit er nie im Log landet. */
    @Override
    public String toString() {
        return "Zugang[" + anbieter + ", modell=" + modell + ", adresse=" + adresse + ", proxy=" + proxy
                + ", workspace=" + workspace + ", schluessel=" + (mitSchluessel() ? "gesetzt" : "leer") + "]";
    }
}
