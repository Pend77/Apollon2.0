package de.apollon.server.logo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Logos und Wappen im Stamm (14 M13). Sie gehören zu keinem Turnier, W1 wählt eins davon aus. Apollon liefert keine mit,
 * der Anwender lädt sie selbst hoch.
 */
@Service
public class LogoService {

    public enum Art {
        VEREIN("Verein"), KREIS("Kreis"), BEZIRK("Bezirk"), LANDESVERBAND("Landesverband"), SONSTIGES("Anderes");

        private final String text;

        Art(String text) {
            this.text = text;
        }

        public String text() {
            return text;
        }
    }

    /** @param turniere so viele Turniere zeigen dieses Logo */
    public record Logo(long id, String name, Art art, String artText, int breite, int hoehe, int turniere) {
    }

    private final JdbcTemplate jdbc;

    public LogoService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<Logo> liste() {
        return jdbc.query("SELECT l.id, l.name, l.art, l.breite, l.hoehe, (SELECT COUNT(*) FROM turnier t WHERE t.logo_id = l.id) AS n "
                + "FROM logo l ORDER BY LOWER(l.name)", (rs, i) -> {
            Art art = Art.valueOf(rs.getString("art"));
            return new Logo(rs.getLong("id"), rs.getString("name"), art, art.text(), rs.getInt("breite"), rs.getInt("hoehe"), rs.getInt("n"));
        });
    }

    @Transactional
    public Logo hochladen(byte[] datei, String name, Art art) {
        String n = name(name, null);
        Logobild b = Logobild.aus(datei);
        jdbc.update("INSERT INTO logo (name, art, typ, bild, breite, hoehe, erstellt_am) VALUES (?, ?, ?, ?, ?, ?, ?)",
                n, art(art).name(), b.typ(), b.daten(), b.breite(), b.hoehe(), LocalDateTime.now());
        return liste().stream().filter(l -> l.name().equals(n)).findFirst().orElseThrow();
    }

    @Transactional
    public void aendern(long id, String name, Art art) {
        if (jdbc.update("UPDATE logo SET name = ?, art = ? WHERE id = ?", name(name, id), art(art).name(), id) == 0) throw gibtEsNicht();
    }

    /** Turniere mit diesem Logo zeigen danach keins mehr, die Oberfläche fragt vorher. */
    @Transactional
    public void loeschen(long id) {
        if (jdbc.update("DELETE FROM logo WHERE id = ?", id) == 0) throw gibtEsNicht();
    }

    @Transactional(readOnly = true)
    public Optional<Logobild> bild(Long id) {
        if (id == null) return Optional.empty();
        return jdbc.query("SELECT typ, bild, breite, hoehe FROM logo WHERE id = ?",
                (rs, i) -> new Logobild(rs.getString("typ"), rs.getBytes("bild"), rs.getInt("breite"), rs.getInt("hoehe")), id).stream().findFirst();
    }

    /** Logo eines Turniers, leer wenn es keins hat oder es das Turnier nicht gibt. */
    @Transactional(readOnly = true)
    public Optional<Logobild> fuerTurnier(long turnierId) {
        return bild(jdbc.query("SELECT logo_id FROM turnier WHERE id = ?", rs -> rs.next() ? rs.getObject(1, Long.class) : null, turnierId));
    }

    /** Für den Kopf der PDF-Dateien, null ohne Logo. */
    @Transactional(readOnly = true)
    public byte[] bytes(long turnierId) {
        return fuerTurnier(turnierId).map(Logobild::daten).orElse(null);
    }

    /** Prüft eine Wahl aus W1. */
    @Transactional(readOnly = true)
    public Long geprueft(Long id) {
        if (id != null && !vorhanden(id)) throw gibtEsNicht();
        return id;
    }

    public boolean vorhanden(long id) {
        return !jdbc.queryForList("SELECT id FROM logo WHERE id = ?", Long.class, id).isEmpty();
    }

    @Transactional(readOnly = true)
    public String name(Long id) {
        return id == null ? null : jdbc.queryForList("SELECT name FROM logo WHERE id = ?", String.class, id).stream().findFirst().orElse(null);
    }

    private String name(String name, Long ausser) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Wie heißt das Logo? Zum Beispiel der Name des Vereins.");
        String n = name.trim();
        if (n.length() > 100) throw new IllegalArgumentException("Der Name ist zu lang, höchstens 100 Zeichen.");
        if (jdbc.queryForList("SELECT id FROM logo WHERE LOWER(name) = LOWER(?)", Long.class, n).stream().anyMatch(id -> !id.equals(ausser))) {
            throw new IllegalArgumentException("Ein Logo „" + n + "“ gibt es schon. Bitte einen anderen Namen wählen.");
        }
        return n;
    }

    private static Art art(Art art) {
        if (art == null) throw new IllegalArgumentException("Wem gehört das Logo, einem Verein oder einem Verband?");
        return art;
    }

    private static IllegalArgumentException gibtEsNicht() {
        return new IllegalArgumentException("Dieses Logo gibt es nicht mehr.");
    }
}
