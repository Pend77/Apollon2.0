package de.apollon.server.ki;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Gewählter Anbieter, Proxy und je Anbieter Modell, Adresse und Workspace (07 I1 Punkt 2, 11 L5 Punkt 2 und 3).
 * Gespeichert in {@code ki_einstellung} und {@code ki_zugang} (V42). Die Schlüssel stehen in
 * {@link KiSchluesselablage} außerhalb der Datenbank. Sie verlassen den Server nie, die Oberfläche erfährt nur, ob
 * einer da ist. Wechseln löscht keinen Schlüssel.
 * <p>
 * Modellnamen stehen nicht fest im Code (L5 Punkt 4). Der Vorschlag je Anbieter kommt aus {@code application.yml},
 * die Liste fragt die Oberfläche beim Anbieter ab, ein freies Feld bleibt.
 */
@Service
public class KiEinstellungen {

    /** Je Anbieter: wohin die Anfragen gehen und welches Modell Apollon vorschlägt. */
    private record Vorgabe(String adresse, String modell) {
    }

    /**
     * Ein Anbieter für die Kacheln der Einstellungen. Ohne Schlüssel.
     *
     * @param adresse   bei „Andere“ die eingetragene, sonst die feste Adresse des Anbieters
     * @param workspace nur Anthropic
     */
    public record Eintrag(Anbieter anbieter, String name, String firma, String schluesselSeite, boolean schluesselNoetig,
                          boolean schluesselGesetzt, String modell, String modellVorschlag, String adresse,
                          String workspace, boolean eingerichtet, boolean lokal) {
    }

    /**
     * Was die Oberfläche sieht. {@code schluesselGesetzt}, {@code modell} und {@code workspace} gelten für den
     * gewählten Anbieter.
     */
    public record Anzeige(Anbieter anbieter, String proxy, boolean schluesselGesetzt, String modell, String workspace,
                          List<Eintrag> anbieterListe) {
    }

    /**
     * Eine Änderung aus den Einstellungen. Speichern wählt den Anbieter zugleich aus.
     *
     * @param anbieter   null = der gewählte
     * @param schluessel null = bleibt, leer = löschen
     * @param modell     leer = Vorschlag des Anbieters
     * @param adresse    nur bei „Andere“
     * @param workspace  nur Anthropic, leer = ohne Header anthropic-workspace-id
     * @param proxy      „host:port“, leer = Proxy-Einstellungen des Rechners
     */
    public record Aenderung(Anbieter anbieter, String schluessel, String modell, String adresse, String workspace, String proxy) {
    }

    private final JdbcTemplate jdbc;
    private final KiSchluesselablage schluessel;
    private final Map<Anbieter, Vorgabe> vorgaben = new EnumMap<>(Anbieter.class);

    public KiEinstellungen(JdbcTemplate jdbc, KiSchluesselablage schluessel,
                           @Value("${apollon.ki.adresse:https://api.anthropic.com}") String anthropicAdresse,
                           @Value("${apollon.ki.openai.adresse:https://api.openai.com}") String openaiAdresse,
                           @Value("${apollon.ki.gemini.adresse:https://generativelanguage.googleapis.com}") String geminiAdresse,
                           @Value("${apollon.ki.vorschlag.anthropic:claude-opus-5-5}") String anthropicModell,
                           @Value("${apollon.ki.vorschlag.openai:}") String openaiModell,
                           @Value("${apollon.ki.vorschlag.gemini:}") String geminiModell) {
        this.jdbc = jdbc;
        this.schluessel = schluessel;
        vorgaben.put(Anbieter.ANTHROPIC, new Vorgabe(anthropicAdresse, anthropicModell));
        vorgaben.put(Anbieter.OPENAI, new Vorgabe(openaiAdresse, leerAlsNull(openaiModell)));
        vorgaben.put(Anbieter.GEMINI, new Vorgabe(geminiAdresse, leerAlsNull(geminiModell)));
        vorgaben.put(Anbieter.ANDERE, new Vorgabe(null, null));
    }

    /** Der gewählte Anbieter, ohne Eintrag Anthropic wie bisher. */
    @Transactional(readOnly = true)
    public Anbieter gewaehlt() {
        List<String> a = jdbc.queryForList("SELECT anbieter FROM ki_einstellung WHERE id = 1", String.class);
        return a.isEmpty() ? Anbieter.ANTHROPIC : Anbieter.valueOf(a.get(0));
    }

    @Transactional(readOnly = true)
    public String proxy() {
        List<String> p = jdbc.queryForList("SELECT proxy FROM ki_einstellung WHERE id = 1", String.class);
        return p.isEmpty() ? null : p.get(0);
    }

    /** Alles für eine Anfrage an den gewählten Anbieter. */
    public Zugang zugang() {
        return zugang(gewaehlt());
    }

    @Transactional(readOnly = true)
    public Zugang zugang(Anbieter a) {
        Vorgabe v = vorgaben.get(a);
        List<String[]> z = jdbc.query("SELECT modell, adresse, workspace FROM ki_zugang WHERE anbieter = ?",
                (rs, i) -> new String[]{rs.getString(1), rs.getString(2), rs.getString(3)}, a.name());
        String modell = z.isEmpty() || z.get(0)[0] == null ? v.modell() : z.get(0)[0];
        String adresse = a == Anbieter.ANDERE ? (z.isEmpty() ? null : z.get(0)[1]) : v.adresse();
        String workspace = a == Anbieter.ANTHROPIC && !z.isEmpty() ? z.get(0)[2] : null;
        return new Zugang(a, schluessel.lesen(a), modell, adresse, proxy(), workspace);
    }

    public Anzeige anzeige() {
        Anbieter gewaehlt = gewaehlt();
        List<Eintrag> liste = new ArrayList<>();
        Zugang g = null;
        for (Anbieter a : Anbieter.values()) {
            Zugang z = zugang(a);
            if (a == gewaehlt) g = z;
            liste.add(new Eintrag(a, a.anzeigename(), a.firma(), a.schluesselSeite(), a.schluesselNoetig(), z.mitSchluessel(),
                    z.modell(), vorgaben.get(a).modell(), z.adresse(), z.workspace(), z.eingerichtet() && z.modell() != null, z.lokal()));
        }
        return new Anzeige(gewaehlt, proxy(), g.mitSchluessel(), g.modell(), g.workspace(), liste);
    }

    /** Kurzform für Tests und alte Aufrufe: Anthropic mit Schlüssel, Modell und Proxy. */
    public Anzeige speichern(String schluessel, String modell, String proxy) {
        Zugang alt = zugang(Anbieter.ANTHROPIC);
        return speichern(new Aenderung(Anbieter.ANTHROPIC, schluessel, modell, null, alt.workspace(), proxy));
    }

    @Transactional
    public Anzeige speichern(Aenderung e) {
        Anbieter a = e.anbieter() == null ? gewaehlt() : e.anbieter();
        String s = e.schluessel() == null ? null : e.schluessel().trim();
        if (s != null && !s.isEmpty() && (s.length() > 500 || s.chars().anyMatch(Character::isWhitespace))) {
            throw new IllegalArgumentException("Der Schlüssel sieht nicht richtig aus. Bitte genau so einfügen, wie ihn "
                    + (a.firma() == null ? "der Anbieter" : a.firma()) + " zeigt.");
        }
        String m = leerAlsNull(e.modell());
        if (m == null) m = vorgaben.get(a).modell();
        if (m == null) {
            throw new IllegalArgumentException("Welches Modell soll die KI nutzen? Bitte den Namen eintragen, wie ihn der Anbieter nennt.");
        }
        if (a == Anbieter.GEMINI && m.startsWith("models/")) m = m.substring("models/".length());
        if (!m.matches("[A-Za-z0-9][A-Za-z0-9._:/\\-]{1,149}")) {
            throw new IllegalArgumentException("Welches Modell soll die KI nutzen? Der Name darf keine Leerzeichen enthalten.");
        }
        String adresse = a == Anbieter.ANDERE ? adresse(e.adresse()) : null;
        String w = a == Anbieter.ANTHROPIC ? leerAlsNull(e.workspace()) : null;
        if (w != null && !w.matches("wrkspc_[A-Za-z0-9]{4,90}")) {
            throw new IllegalArgumentException("Wie lautet die Workspace-ID? Sie beginnt mit wrkspc_ und steht in der Konsole des Anbieters unter Workspaces.");
        }
        String p = leerAlsNull(e.proxy());
        if (p != null && !p.matches("[A-Za-z0-9.\\-]+:\\d{1,5}")) {
            throw new IllegalArgumentException("Wie heißt der Proxy? Bitte als Name:Port angeben, zum Beispiel proxy.verein.de:8080.");
        }
        LocalDateTime jetzt = LocalDateTime.now();
        if (jdbc.update("UPDATE ki_zugang SET modell = ?, adresse = ?, workspace = ?, geaendert_am = ? WHERE anbieter = ?",
                m, adresse, w, jetzt, a.name()) == 0) {
            jdbc.update("INSERT INTO ki_zugang (anbieter, modell, adresse, workspace, geaendert_am) VALUES (?, ?, ?, ?, ?)",
                    a.name(), m, adresse, w, jetzt);
        }
        if (jdbc.update("UPDATE ki_einstellung SET anbieter = ?, proxy = ?, geaendert_am = ? WHERE id = 1", a.name(), p, jetzt) == 0) {
            jdbc.update("INSERT INTO ki_einstellung (id, anbieter, proxy, geaendert_am) VALUES (1, ?, ?, ?)", a.name(), p, jetzt);
        }
        if (s != null) schluessel.setzen(a, s);
        return anzeige();
    }

    /**
     * Eigene Adresse bei „Andere“ (L5 Punkt 7): nur https, außer auf diesem Rechner. Ohne Schrägstrich am Ende, zum
     * Beispiel {@code http://localhost:11434/v1}.
     */
    static String adresse(String eingabe) {
        String a = leerAlsNull(eingabe);
        String frage = "Unter welcher Adresse antwortet die KI? Zum Beispiel https://api.mistral.ai/v1 oder http://localhost:11434/v1.";
        if (a == null || a.length() > 300) throw new IllegalArgumentException(frage);
        URI u;
        try {
            u = new URI(a);
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException(frage);
        }
        if (u.getHost() == null || u.getQuery() != null || u.getFragment() != null || u.getUserInfo() != null) {
            throw new IllegalArgumentException(frage);
        }
        boolean lokal = new Zugang(Anbieter.ANDERE, null, null, a, null, null).lokal();
        if (!"https".equalsIgnoreCase(u.getScheme()) && !("http".equalsIgnoreCase(u.getScheme()) && lokal)) {
            throw new IllegalArgumentException("Die Adresse muss mit https:// beginnen. Nur ein Modell auf diesem Rechner darf http:// nutzen.");
        }
        return a.endsWith("/") ? a.substring(0, a.length() - 1) : a;
    }

    private static String leerAlsNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
