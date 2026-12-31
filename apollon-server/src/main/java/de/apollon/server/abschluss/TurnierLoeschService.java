package de.apollon.server.abschluss;

import de.apollon.server.protokoll.AenderungsprotokollPdf;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Löscht ein abgeschlossenes Turnier mit allen Teilnahmen, Ergebnissen, Mannschaften und Finals.
 * Schützenstamm und Vereine bleiben erhalten, sie gehören keinem Turnier.
 * Gelöscht wird in fester Reihenfolge, weil nicht jede Fremdschlüssel-Beziehung kaskadiert.
 * <p>
 * Das Änderungsprotokoll wird vorher als PDF in den Datenordner geschrieben (Unterordner {@code protokolle},
 * 04_Offene_Fragen Nr. 36). Geht das nicht, wird nichts gelöscht.
 */
@Service
@Transactional
public class TurnierLoeschService {

    private final TurnierRepository turniere;
    private final JdbcTemplate jdbc;
    private final EntityManager em;
    private final AenderungsprotokollPdf protokollPdf;
    private final Path protokollOrdner;

    public TurnierLoeschService(TurnierRepository turniere, JdbcTemplate jdbc, EntityManager em,
                                AenderungsprotokollPdf protokollPdf,
                                @Value("${apollon.datenverzeichnis}") String datenverzeichnis) {
        this.turniere = turniere;
        this.jdbc = jdbc;
        this.em = em;
        this.protokollPdf = protokollPdf;
        this.protokollOrdner = Path.of(datenverzeichnis, "protokolle");
    }

    /** Wo das Änderungsprotokoll beim Löschen landet. Die Oberfläche nennt den Ort im Löschdialog. */
    public Path protokollOrdner() {
        return protokollOrdner.toAbsolutePath();
    }

    /** @return die gesicherte PDF-Datei des Änderungsprotokolls, null wenn es keine Einträge gab */
    public Path loeschen(long turnierId) {
        Turnier t = turniere.findById(turnierId).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
        if (!t.isAbgeschlossen()) {
            throw new IllegalArgumentException("Nur abgeschlossene Turniere lassen sich löschen. Vorher in der Station Abschluss abschließen.");
        }
        turniere.findByErsteRundeId(turnierId).ifPresent(z -> {
            throw new IllegalArgumentException("Dieses Turnier zählt zu „" + z.getName() + "“. Bitte zuerst die zweite Runde löschen.");
        });
        Path gesichert = protokollSichern(turnierId);
        em.flush();
        em.clear();
        String teilnehmer = "SELECT id FROM teilnehmer WHERE turnier_id = ?";
        jdbc.update("DELETE FROM aenderung WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM aenderung_stand WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM aushang WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM zettelfoto WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM ergebnis_protokoll WHERE ergebnis_id IN (SELECT id FROM ergebnis WHERE teilnehmer_id IN (" + teilnehmer + "))", turnierId);
        jdbc.update("DELETE FROM ergebnis WHERE teilnehmer_id IN (" + teilnehmer + ")", turnierId);
        jdbc.update("DELETE FROM finalpfeil WHERE finalmatch_id IN (SELECT id FROM finalmatch WHERE turnier_id = ?)", turnierId);
        jdbc.update("DELETE FROM finalmatch WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM auslosung WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM mannschaft_mitglied WHERE mannschaft_id IN (SELECT id FROM mannschaft WHERE turnier_id = ?)", turnierId);
        jdbc.update("DELETE FROM mannschaft WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM turnier_rekordwertung WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM ausschreibung WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM meldung_herkunft WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM teilnehmer WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM klasse WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM durchgang WHERE turnier_id = ?", turnierId);
        jdbc.update("DELETE FROM turnier WHERE id = ?", turnierId);
        return gesichert;
    }

    private Path protokollSichern(long turnierId) {
        Integer anzahl = jdbc.queryForObject("SELECT COUNT(*) FROM aenderung WHERE turnier_id = ?", Integer.class, turnierId);
        if (anzahl == null || anzahl == 0) return null;
        try {
            Files.createDirectories(protokollOrdner);
            Path ziel = protokollOrdner.resolve(protokollPdf.dateiname(turnierId));
            // Gleicher Name schon da (zweites Turnier mit gleichem Namen und Datum): nicht überschreiben
            for (int n = 2; Files.exists(ziel); n++) {
                ziel = protokollOrdner.resolve(protokollPdf.dateiname(turnierId).replace(".pdf", " (" + n + ").pdf"));
            }
            Files.write(ziel, protokollPdf.erzeuge(turnierId, null, null));
            return ziel.toAbsolutePath();
        } catch (IOException e) {
            // IllegalArgumentException, damit die Fehlerbehandlung den Text verständlich anzeigt
            throw new IllegalArgumentException("Das Änderungsprotokoll konnte nicht im Ordner " + protokollOrdner()
                    + " gesichert werden. Das Turnier wurde nicht gelöscht.", e);
        }
    }
}
