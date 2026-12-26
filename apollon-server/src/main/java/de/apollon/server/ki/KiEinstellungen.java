package de.apollon.server.ki;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Schlüssel, Modell und Proxy für die KI (07 Aufgabe I1 Punkt 2), gespeichert in der lokalen Datenbank (Tabelle
 * {@code ki_einstellung}, V37). Der Schlüssel verlässt den Server nie, die Oberfläche erfährt nur, ob einer da ist.
 */
@Service
public class KiEinstellungen {

    /** Vorschlag für das Modell. Andere Modelle lassen sich in den Einstellungen eintragen. */
    public static final String MODELL_VORSCHLAG = "claude-opus-5-5";
    /** Weitere Modelle zur Auswahl in der Oberfläche. */
    public static final List<String> MODELLE = List.of(MODELL_VORSCHLAG, "claude-sonnet-5-5", "claude-haiku-5-5");

    /**
     * @param proxy     „host:port“, leer = Proxy-Einstellungen des Rechners
     * @param workspace ID des Workspace für den Header anthropic-workspace-id, leer = ohne Header (11 L4 Punkt 7)
     */
    public record Einstellung(String schluessel, String modell, String proxy, String workspace) {

        public Einstellung(String schluessel, String modell, String proxy) {
            this(schluessel, modell, proxy, null);
        }

        public boolean mitWorkspace() {
            return workspace != null && !workspace.isBlank();
        }

        public boolean eingerichtet() {
            return schluessel != null && !schluessel.isBlank();
        }

        /** Ohne Schlüssel, damit er nie im Log landet. */
        @Override
        public String toString() {
            return "Einstellung[modell=" + modell + ", proxy=" + proxy + ", workspace=" + workspace + ", schluessel=" + (eingerichtet() ? "gesetzt" : "leer") + "]";
        }
    }

    /** Was die Oberfläche sieht. */
    public record Anzeige(boolean schluesselGesetzt, String modell, String proxy, String workspace, List<String> modelle) {
    }

    private final JdbcTemplate jdbc;

    public KiEinstellungen(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Einstellung lesen() {
        List<Einstellung> e = jdbc.query("SELECT schluessel, modell, proxy, workspace FROM ki_einstellung WHERE id = 1",
                (rs, i) -> new Einstellung(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)));
        return e.isEmpty() ? new Einstellung(null, MODELL_VORSCHLAG, null) : e.get(0);
    }

    public Anzeige anzeige() {
        Einstellung e = lesen();
        return new Anzeige(e.eingerichtet(), e.modell(), e.proxy(), e.workspace(), MODELLE);
    }

    /**
     * @param schluessel null = bleibt, leer = löschen
     */
    public Anzeige speichern(String schluessel, String modell, String proxy) {
        return speichern(schluessel, modell, proxy, lesen().workspace());
    }

    /**
     * @param schluessel null = bleibt, leer = löschen
     * @param workspace  leer = ohne Header anthropic-workspace-id
     */
    @Transactional
    public Anzeige speichern(String schluessel, String modell, String proxy, String workspace) {
        Einstellung alt = lesen();
        String s = schluessel == null ? alt.schluessel() : schluessel.trim();
        if (s != null && s.isEmpty()) s = null;
        if (s != null && (s.length() > 500 || s.chars().anyMatch(Character::isWhitespace))) {
            throw new IllegalArgumentException("Der Schlüssel sieht nicht richtig aus. Bitte genau so einfügen, wie ihn die Anthropic-Konsole zeigt.");
        }
        String m = modell == null || modell.isBlank() ? MODELL_VORSCHLAG : modell.trim();
        if (!m.matches("[a-z0-9][a-z0-9.\\-]{2,99}")) {
            throw new IllegalArgumentException("Welches Modell soll die KI nutzen? Zum Beispiel " + MODELL_VORSCHLAG + ".");
        }
        String p = proxy == null || proxy.isBlank() ? null : proxy.trim();
        if (p != null && !p.matches("[A-Za-z0-9.\\-]+:\\d{1,5}")) {
            throw new IllegalArgumentException("Wie heißt der Proxy? Bitte als Name:Port angeben, zum Beispiel proxy.verein.de:8080.");
        }
        String w = workspace == null || workspace.isBlank() ? null : workspace.trim();
        if (w != null && !w.matches("wrkspc_[A-Za-z0-9]{4,90}")) {
            throw new IllegalArgumentException("Wie lautet die Workspace-ID? Sie beginnt mit wrkspc_ und steht in der Konsole des Anbieters unter Workspaces.");
        }
        int n = jdbc.update("UPDATE ki_einstellung SET schluessel = ?, modell = ?, proxy = ?, workspace = ?, geaendert_am = ? WHERE id = 1",
                s, m, p, w, LocalDateTime.now());
        if (n == 0) {
            jdbc.update("INSERT INTO ki_einstellung (id, schluessel, modell, proxy, workspace, geaendert_am) VALUES (1, ?, ?, ?, ?, ?)",
                    s, m, p, w, LocalDateTime.now());
        }
        return anzeige();
    }
}
