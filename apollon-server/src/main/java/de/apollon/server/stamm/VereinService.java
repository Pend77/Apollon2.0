package de.apollon.server.stamm;

import de.apollon.domain.klassen.Dubletten;
import de.apollon.server.stamm.StammProtokoll.Art;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Vereine pflegen: ändern, zusammenführen, löschen (14 M4). Abgeschlossene Turniere behalten den Namen von damals. */
@Service
@Transactional
public class VereinService {

    public record Zeile(long id, String name, String vereinsnummer, String landesverband, int schuetzen) {
    }

    public record Verband(String kuerzel, String name) {
    }

    /** Zwei Vereine, die vielleicht derselbe sind. */
    public record Paar(Zeile a, Zeile b) {
    }

    public record Liste(List<Zeile> vereine, List<Verband> landesverbaende, List<Paar> vorschlaege) {
    }

    /** Was beim Zusammenführen verschoben wird, steht vorher auf dem Bildschirm. */
    public record Vorschau(String bleibt, String weg, int schuetzen, int mannschaften, int teilnahmen, List<String> hinweise) {
    }

    private final VereinRepository vereine;
    private final JdbcTemplate jdbc;
    private final StammProtokoll protokoll;
    private final Stammsicherung sicherung;
    private final StammWirkung wirkung;

    public VereinService(VereinRepository vereine, JdbcTemplate jdbc, StammProtokoll protokoll, Stammsicherung sicherung,
                         StammWirkung wirkung) {
        this.vereine = vereine;
        this.jdbc = jdbc;
        this.protokoll = protokoll;
        this.sicherung = sicherung;
        this.wirkung = wirkung;
    }

    @Transactional(readOnly = true)
    public Liste liste() {
        List<Zeile> alle = jdbc.query("SELECT v.id, v.name, v.vereinsnummer, v.landesverband, "
                + "(SELECT COUNT(*) FROM schuetze s WHERE s.verein_id = v.id) AS n FROM verein v ORDER BY LOWER(v.name)",
                (rs, i) -> new Zeile(rs.getLong("id"), rs.getString("name"), rs.getString("vereinsnummer"), rs.getString("landesverband"), rs.getInt("n")));
        List<Verband> lv = jdbc.query("SELECT kuerzel, name FROM landesverband ORDER BY name", (rs, i) -> new Verband(rs.getString(1), rs.getString(2)));
        Map<String, Zeile> gesehen = new LinkedHashMap<>();
        List<Paar> paare = new ArrayList<>();
        for (Zeile z : alle) {
            String k = Dubletten.verein(z.name());
            Zeile vorher = gesehen.putIfAbsent(k, z);
            if (vorher != null && !k.isEmpty()) paare.add(vorher.schuetzen() >= z.schuetzen() ? new Paar(vorher, z) : new Paar(z, vorher));
        }
        return new Liste(alle, lv, paare);
    }

    public void aendern(long id, String name, String vereinsnummer, String landesverband) {
        Verein v = laden(id);
        if (name != null) {
            vereine.findFirstByNameIgnoreCase(name.trim()).filter(x -> !x.getId().equals(id)).ifPresent(x -> {
                throw new IllegalArgumentException("Den Verein " + x.getName() + " gibt es schon. Sollen beide zusammengeführt werden?");
            });
        }
        String lv = landesverband == null || landesverband.isBlank() ? null : landesverband.trim();
        if (lv != null && Boolean.FALSE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM landesverband WHERE kuerzel = ?)", Boolean.class, lv))) {
            throw new IllegalArgumentException("Welcher Landesverband ist gemeint?");
        }
        Verein alt = new Verein(v.getName());
        alt.aendern(v.getName(), v.getVereinsnummer(), v.getLandesverband());
        wirkung.mitProtokoll(wirkung.turniereMitVerein(id), () -> v.aendern(name, vereinsnummer, lv));
        protokoll.schreibe(Art.VEREIN, id, v.getName(), "Name", alt.getName(), v.getName());
        protokoll.schreibe(Art.VEREIN, id, v.getName(), "Vereinsnummer", alt.getVereinsnummer(), v.getVereinsnummer());
        protokoll.schreibe(Art.VEREIN, id, v.getName(), "Landesverband", alt.getLandesverband(), v.getLandesverband());
    }

    @Transactional(readOnly = true)
    public Vorschau vorschau(long bleibt, long weg) {
        Verein b = laden(bleibt);
        Verein w = laden(weg);
        if (bleibt == weg) throw new IllegalArgumentException("Bitte zwei verschiedene Vereine wählen.");
        List<String> hinweise = new ArrayList<>();
        int rekorde = zahl("SELECT COUNT(*) FROM rekord WHERE ebene = 'VEREIN' AND LOWER(gebiet) = LOWER(?)", w.getName());
        if (rekorde > 0) {
            hinweise.add(rekorde + (rekorde == 1 ? " Vereinsrekord steht" : " Vereinsrekorde stehen") + " unter „" + w.getName()
                    + "“. Sie bleiben dort. Bitte unter Rekorde anpassen.");
        }
        if (w.getVereinsnummer() != null && b.getVereinsnummer() != null && !w.getVereinsnummer().equals(b.getVereinsnummer())) {
            hinweise.add("Die Vereinsnummern sind verschieden: " + b.getVereinsnummer() + " und " + w.getVereinsnummer() + ". Es bleibt die erste.");
        }
        return new Vorschau(b.getName(), w.getName(), zahl("SELECT COUNT(*) FROM schuetze WHERE verein_id = ?", weg),
                // Ein Mixed-Team aus zwei Vereinen gehört über seine Mitglieder dazu (04 Nr. 89)
                zahl("SELECT COUNT(*) FROM mannschaft m WHERE m.verein_id = ? OR (m.art = 'MIXED' AND EXISTS (SELECT 1 FROM mannschaft_mitglied x "
                        + "JOIN teilnehmer t ON t.id = x.teilnehmer_id JOIN schuetze s ON s.id = t.schuetze_id WHERE x.mannschaft_id = m.id "
                        + "AND CASE WHEN t.fest_nachname IS NULL THEN s.verein_id ELSE t.fest_verein_id END = ?))", weg, weg),
                zahl("SELECT COUNT(*) FROM teilnehmer WHERE fest_verein_id = ?", weg), hinweise);
    }

    /** Schützen, Mannschaften und Verweise wechseln zu {@code bleibt}. Festgehaltene Namen alter Turniere bleiben. */
    public String zusammenfuehren(long bleibt, long weg) {
        Vorschau p = vorschau(bleibt, weg);
        String datei = sicherung.vorher();
        Verein b = laden(bleibt);
        Verein w = laden(weg);
        wirkung.mitProtokoll(wirkung.turniereMitVerein(weg), () -> {
            b.aendern(b.getName(), b.getVereinsnummer() != null ? b.getVereinsnummer() : w.getVereinsnummer(),
                    b.getLandesverband() != null ? b.getLandesverband() : w.getLandesverband());
            wirkung.schreiben();
            jdbc.update("UPDATE schuetze SET verein_id = ? WHERE verein_id = ?", bleibt, weg);
            jdbc.update("UPDATE mannschaft SET verein_id = ? WHERE verein_id = ?", bleibt, weg);
            jdbc.update("UPDATE liga_mannschaft SET verein_id = ? WHERE verein_id = ?", bleibt, weg);
            jdbc.update("UPDATE teilnehmer SET fest_verein_id = ? WHERE fest_verein_id = ?", bleibt, weg);
            jdbc.update("DELETE FROM verein WHERE id = ?", weg);
        });
        protokoll.schreibe(Art.VEREIN, bleibt, p.bleibt(), "Zusammengeführt mit", null, p.weg());
        return datei;
    }

    public void loeschen(long id) {
        Verein v = laden(id);
        int n = zahl("SELECT COUNT(*) FROM schuetze WHERE verein_id = ?", id);
        if (n > 0) {
            throw new IllegalArgumentException("Zu " + v.getName() + (n == 1 ? " gehört noch 1 Schütze." : " gehören noch " + n + " Schützen.")
                    + " Bitte zuerst dort einen anderen Verein eintragen oder die Vereine zusammenführen.");
        }
        if (zahl("SELECT COUNT(*) FROM mannschaft m JOIN turnier t ON t.id = m.turnier_id WHERE m.verein_id = ? AND t.abgeschlossen = FALSE", id) > 0) {
            throw new IllegalArgumentException(v.getName() + " hat noch Mannschaften in einem offenen Turnier.");
        }
        if (zahl("SELECT COUNT(*) FROM liga_mannschaft m JOIN liga l ON l.id = m.liga_id WHERE m.verein_id = ? AND l.abschluss IS NULL", id) > 0) {
            throw new IllegalArgumentException(v.getName() + " hat noch eine Mannschaft in einer laufenden Liga.");
        }
        jdbc.update("UPDATE mannschaft SET verein_id = NULL WHERE verein_id = ?", id);
        jdbc.update("UPDATE liga_mannschaft SET verein_id = NULL WHERE verein_id = ?", id);
        protokoll.schreibe(Art.VEREIN, id, v.getName(), "Verein", v.getName(), "gelöscht");
        vereine.delete(v);
    }

    private int zahl(String sql, Object... p) {
        Integer n = jdbc.queryForObject(sql, Integer.class, p);
        return n == null ? 0 : n;
    }

    private Verein laden(long id) {
        return vereine.findById(id).orElseThrow(() -> new IllegalArgumentException("Diesen Verein gibt es nicht mehr."));
    }
}
