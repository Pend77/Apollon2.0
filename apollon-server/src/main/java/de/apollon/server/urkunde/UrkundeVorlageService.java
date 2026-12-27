package de.apollon.server.urkunde;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.apollon.domain.urkunde.Urkundenvorlage;
import de.apollon.server.logo.Logobild;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Vorlagen für Urkunden (14 M14): zwei mitgelieferte, die sich nicht ändern lassen, und eigene als Kopie. */
@Service
public class UrkundeVorlageService {

    public static final String SCHLICHT = "SCHLICHT";
    public static final String VORDRUCK = "VORDRUCK";
    /** Lange Kante eines Hintergrunds, im Druck auf A4 gut 200 Punkte je Zoll. */
    private static final int HINTERGRUND_KANTE = 2480;
    private static final int UNTERSCHRIFT_KANTE = 900;

    public enum Bildart {
        HINTERGRUND, UNTERSCHRIFT_1, UNTERSCHRIFT_2
    }

    /** @param bilder welche Bilder die Vorlage hat */
    public record Eintrag(String schluessel, String name, boolean eigene, Urkundenvorlage vorlage, List<Bildart> bilder) {
    }

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public UrkundeVorlageService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<Eintrag> liste() {
        List<Eintrag> l = new ArrayList<>(List.of(
                new Eintrag(SCHLICHT, "Schlicht", false, Urkundenvorlage.schlicht(), List.of()),
                new Eintrag(VORDRUCK, "Vordruck", false, Urkundenvorlage.vordruck(), List.of())));
        l.addAll(jdbc.query("SELECT id, name, inhalt FROM urkunde_vorlage ORDER BY LOWER(name)", (rs, i) -> new Eintrag(
                rs.getString("id"), rs.getString("name"), true, lies(rs.getString("inhalt")), bildarten(rs.getLong("id")))));
        return l;
    }

    /** @param schluessel SCHLICHT, VORDRUCK oder die Nummer einer eigenen Vorlage, null = SCHLICHT */
    @Transactional(readOnly = true)
    public Eintrag vorlage(String schluessel) {
        String s = schluessel == null || schluessel.isBlank() ? SCHLICHT : schluessel;
        return liste().stream().filter(e -> e.schluessel().equals(s)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Diese Urkundenvorlage gibt es nicht mehr."));
    }

    /** Eigene Vorlage als Kopie einer vorhandenen, mit ihren Bildern. */
    @Transactional
    public Eintrag kopieren(String quelle, String name) {
        Eintrag q = vorlage(quelle);
        String n = name(name, null);
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update(c -> {
            var ps = c.prepareStatement("INSERT INTO urkunde_vorlage (name, inhalt) VALUES (?, ?)", new String[]{"ID"});
            ps.setString(1, n);
            ps.setString(2, schreibe(q.vorlage()));
            return ps;
        }, key);
        long id = key.getKey().longValue();
        if (q.eigene()) {
            jdbc.update("INSERT INTO urkunde_bild (vorlage_id, art, typ, bild) SELECT CAST(? AS BIGINT), art, typ, bild FROM urkunde_bild WHERE vorlage_id = ?",
                    id, Long.valueOf(q.schluessel()));
        }
        return vorlage(String.valueOf(id));
    }

    @Transactional
    public Eintrag aendern(long id, String name, Urkundenvorlage v) {
        if (v == null) throw new IllegalArgumentException("Was soll auf der Urkunde stehen?");
        if (jdbc.update("UPDATE urkunde_vorlage SET name = ?, inhalt = ? WHERE id = ?", name(name, id), schreibe(v.geprueft()), id) == 0) {
            throw gibtEsNicht();
        }
        return vorlage(String.valueOf(id));
    }

    @Transactional
    public void loeschen(long id) {
        if (jdbc.update("DELETE FROM urkunde_vorlage WHERE id = ?", id) == 0) throw gibtEsNicht();
    }

    @Transactional
    public Eintrag bildSetzen(long id, Bildart art, byte[] datei) {
        vorhanden(id);
        Logobild b = Logobild.aus(datei, art == Bildart.HINTERGRUND ? HINTERGRUND_KANTE : UNTERSCHRIFT_KANTE);
        jdbc.update("MERGE INTO urkunde_bild (vorlage_id, art, typ, bild) KEY (vorlage_id, art) VALUES (?, ?, ?, ?)", id, art.name(), b.typ(), b.daten());
        return vorlage(String.valueOf(id));
    }

    @Transactional
    public Eintrag bildEntfernen(long id, Bildart art) {
        vorhanden(id);
        jdbc.update("DELETE FROM urkunde_bild WHERE vorlage_id = ? AND art = ?", id, art.name());
        return vorlage(String.valueOf(id));
    }

    @Transactional(readOnly = true)
    public Map<Bildart, byte[]> bilder(Eintrag e) {
        Map<Bildart, byte[]> m = new TreeMap<>();
        if (e.eigene()) {
            jdbc.query("SELECT art, bild FROM urkunde_bild WHERE vorlage_id = ?",
                    rs -> { m.put(Bildart.valueOf(rs.getString(1)), rs.getBytes(2)); }, Long.valueOf(e.schluessel()));
        }
        return m;
    }

    private List<Bildart> bildarten(long id) {
        return jdbc.queryForList("SELECT art FROM urkunde_bild WHERE vorlage_id = ? ORDER BY art", String.class, id).stream().map(Bildart::valueOf).toList();
    }

    private void vorhanden(long id) {
        if (jdbc.queryForList("SELECT id FROM urkunde_vorlage WHERE id = ?", Long.class, id).isEmpty()) throw gibtEsNicht();
    }

    private String name(String name, Long ausser) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Wie soll die Vorlage heißen?");
        String n = name.trim();
        if (n.length() > 100) throw new IllegalArgumentException("Der Name ist zu lang, höchstens 100 Zeichen.");
        boolean belegt = n.equalsIgnoreCase("Schlicht") || n.equalsIgnoreCase("Vordruck")
                || jdbc.queryForList("SELECT id FROM urkunde_vorlage WHERE LOWER(name) = LOWER(?)", Long.class, n).stream().anyMatch(x -> !x.equals(ausser));
        if (belegt) throw new IllegalArgumentException("Eine Vorlage „" + n + "“ gibt es schon. Bitte einen anderen Namen wählen.");
        return n;
    }

    private String schreibe(Urkundenvorlage v) {
        try {
            return json.writeValueAsString(v);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private Urkundenvorlage lies(String s) {
        try {
            return json.readValue(s, Urkundenvorlage.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static IllegalArgumentException gibtEsNicht() {
        return new IllegalArgumentException("Diese Urkundenvorlage gibt es nicht mehr.");
    }
}
