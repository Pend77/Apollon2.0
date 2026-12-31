package de.apollon.server.zettelfoto;

import de.apollon.server.logo.Logobild;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Fotos der Papierzettel (13 B9). Ein Foto ist nur ein Beleg: Es ändert kein Ergebnis und macht nichts amtlich, das
 * bleibt beim Zettel im Büro. Tablets dürfen fotografieren, ansehen und löschen darf nur der Laptop.
 */
@Service
@Transactional
public class ZettelfotoService {

    /** Längste Kante. Handschrift bleibt lesbar, Sicherungen bleiben klein. */
    static final int KANTE = 1600;
    private static final float QUALITAET = 0.7f;
    /** Je Scheibe und Durchgang, sonst füllt ein klemmender Knopf die Datenbank. */
    static final int HOECHSTENS = 6;
    private static final int HOECHSTENS_BYTES = 8 * 1024 * 1024;

    public record Foto(long id, int startgruppe, int scheibe, int distanz, String geraet, LocalDateTime zeit) {
    }

    private final JdbcTemplate jdbc;
    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;

    public ZettelfotoService(JdbcTemplate jdbc, TurnierRepository turniere, TeilnehmerRepository teilnehmer) {
        this.jdbc = jdbc;
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
    }

    /** Speichert ein Foto und nennt, wie viele es für diese Scheibe und diesen Durchgang jetzt gibt. */
    public int hochladen(long turnierId, int startgruppe, int scheibe, int distanz, byte[] datei, String geraet) {
        Turnier t = turniere.findById(turnierId).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
        if (t.isAbgeschlossen()) throw new IllegalArgumentException("Das Turnier ist abgeschlossen. Fotos lassen sich nicht mehr hinzufügen.");
        if (distanz < 1 || distanz > t.getDistanzen()) throw new IllegalArgumentException("Diesen Durchgang gibt es nicht.");
        List<Teilnehmer> dort = teilnehmer.alleImTurnier(turnierId).stream()
                .filter(x -> x.getDurchgang() == startgruppe && Integer.valueOf(scheibe).equals(x.getScheibe())).toList();
        if (dort.isEmpty()) throw new IllegalArgumentException("Auf dieser " + t.scheibenwort() + " schießt niemand.");
        if (datei != null && datei.length > HOECHSTENS_BYTES) throw new IllegalArgumentException("Das Foto ist zu groß, höchstens 8 MB.");
        int n = anzahl(turnierId, startgruppe, scheibe, distanz);
        if (n >= HOECHSTENS) {
            throw new IllegalArgumentException("Für diesen Zettel gibt es schon " + n + " Fotos. Das Büro kann alte löschen.");
        }
        Logobild bild = Logobild.foto(datei, KANTE, QUALITAET);
        long id = jdbc.queryForObject("SELECT id FROM FINAL TABLE (INSERT INTO zettelfoto (turnier_id, startgruppe, scheibe, distanz, bild, geraet, erfasst_am) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?))", Long.class,
                turnierId, startgruppe, scheibe, distanz, bild.daten(), geraet, Timestamp.valueOf(LocalDateTime.now()));
        for (Teilnehmer x : dort) jdbc.update("INSERT INTO zettelfoto_person (foto_id, schuetze_id) VALUES (?, ?)", id, x.getSchuetze().getId());
        return n + 1;
    }

    private int anzahl(long turnierId, int startgruppe, int scheibe, int distanz) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM zettelfoto WHERE turnier_id = ? AND startgruppe = ? AND scheibe = ? AND distanz = ?",
                Integer.class, turnierId, startgruppe, scheibe, distanz);
    }

    @Transactional(readOnly = true)
    public List<Foto> liste(long turnierId) {
        return jdbc.query("SELECT id, startgruppe, scheibe, distanz, geraet, erfasst_am FROM zettelfoto WHERE turnier_id = ? ORDER BY id",
                (rs, i) -> new Foto(rs.getLong(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getString(5),
                        rs.getTimestamp(6).toLocalDateTime()), turnierId);
    }

    @Transactional(readOnly = true)
    public Optional<byte[]> bild(long turnierId, long id) {
        return jdbc.query("SELECT bild FROM zettelfoto WHERE id = ? AND turnier_id = ?", (rs, i) -> rs.getBytes(1), id, turnierId)
                .stream().findFirst();
    }

    public void loeschen(long turnierId, long id) {
        jdbc.update("DELETE FROM zettelfoto WHERE id = ? AND turnier_id = ?", id, turnierId);
    }
}
