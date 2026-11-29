package de.apollon.domain.util;

/** Hilfen für die Darstellung von Namen auf Urkunden und Listen. */
public final class Namen {

    private Namen() {
    }

    /**
     * Wandelt "Nachname, Vorname" in "Vorname Nachname" um (Apollon Handbuch 4.1).
     * Ohne Komma bleibt der Name unverändert. Für Altdaten aus der Namentabelle.
     */
    public static String fuerUrkunde(String name) {
        if (name == null) return "";
        int k = name.indexOf(',');
        if (k < 0) return name.trim();
        String nach = name.substring(0, k).trim();
        String vor = name.substring(k + 1).trim();
        return vor.isEmpty() ? nach : vor + " " + nach;
    }
}
