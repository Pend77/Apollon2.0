package de.apollon.server.api;

import de.apollon.server.sicherung.AutoSicherung;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Messung für 14 M2 Punkt 7: Wie lange dauert eine Sicherung mit 200 Teilnehmern und allen Pfeilen, und wartet die
 * Eingabe dabei? Läuft nur mit {@code -Dmessung=true}, sie gehört nicht zu jedem Build.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "messung", matches = "true")
class SicherungMessungTest {

    static final Path DATEN = Path.of("target/testdaten/messung-" + System.nanoTime()).toAbsolutePath();

    @DynamicPropertySource
    static void einstellungen(DynamicPropertyRegistry r) {
        r.add("apollon.datenverzeichnis", DATEN::toString);
        r.add("spring.datasource.url", () -> "jdbc:h2:file:" + DATEN.toString().replace('\\', '/') + "/apollon;DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0");
        r.add("apollon.sicherung.abstand-ms", () -> "3600000");
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    AutoSicherung automatisch;

    @Test
    void sicherungMit200Teilnehmern() throws Exception {
        String csv = "Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n" + IntStream.rangeClosed(1, 200)
                .mapToObj(i -> "V" + i + ";N" + i + ";Verein " + (i % 20) + ";R;m;01.01.1980").collect(Collectors.joining("\n"));
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Messung","typ":"FREILUFT","datum":"2027-06-16","distanzen":2,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """, csv);
        // Alle Pfeile: 2 Durchgänge zu 36 Pfeilen, Tablet und Zettel
        String pfeile = String.join(",", Collections.nCopies(36, "9"));
        for (long id : t.ids.values()) {
            for (int d = 1; d <= 2; d++) {
                jdbc.update("INSERT INTO ergebnis (teilnehmer_id, distanz, ringe, zaehler1, zaehler2, erfasst_am, pfeile, zettel_pfeile) "
                        + "VALUES (?, ?, 324, 0, 0, CURRENT_TIMESTAMP, ?, ?)", id, d, pfeile, pfeile);
            }
        }
        long einTeilnehmer = t.ids.get("V1");

        // Eingabe ohne Sicherung
        List<Long> ohne = schreibe(einTeilnehmer, 200, null);

        // Eingabe während laufender Sicherungen
        List<Long> dauer = new ArrayList<>();
        AtomicBoolean laeuft = new AtomicBoolean(true);
        Thread sichern = new Thread(() -> {
            int n = 0;
            while (laeuft.get() && n++ < 10) {
                jdbc.update("UPDATE turnier SET ort = ? WHERE name = 'Messung'", "Ort " + n);
                mvc_aenderung();
                long a = System.nanoTime();
                automatisch.sichereWennGeaendert();
                synchronized (dauer) {
                    dauer.add((System.nanoTime() - a) / 1_000_000);
                }
            }
        });
        sichern.start();
        List<Long> mit = schreibe(einTeilnehmer, 400, sichern);
        laeuft.set(false);
        sichern.join();

        long groesse = Files.size(DATEN.resolve("apollon.mv.db"));
        long zip;
        try (Stream<Path> s = Files.list(DATEN.resolve("sicherungen"))) {
            zip = s.mapToLong(p -> p.toFile().length()).max().orElse(0);
        }
        System.out.printf("MESSUNG Datenbank %d KB, Sicherung %d KB, Dauer je Sicherung ms %s%n", groesse / 1024, zip / 1024, dauer);
        System.out.printf("MESSUNG Schreiben ohne Sicherung: Median %.1f ms, Maximum %.1f ms%n", median(ohne), max(ohne));
        System.out.printf("MESSUNG Schreiben während Sicherung: Median %.1f ms, Maximum %.1f ms%n", median(mit), max(mit));
    }

    private void mvc_aenderung() {
        try {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/plausibilitaet")
                    .contentType("application/json").content("{}"));
        } catch (Exception ignored) {
            // zählt nur als Änderung für die automatische Sicherung
        }
    }

    /** Schreibt ein Ergebnis wie ein Tablet und misst die Dauer jedes Schreibens in Mikrosekunden. */
    private List<Long> schreibe(long teilnehmer, int mal, Thread solange) {
        List<Long> zeiten = new ArrayList<>();
        for (int i = 0; i < mal && (solange == null || solange.isAlive() || i < 50); i++) {
            long a = System.nanoTime();
            jdbc.update("UPDATE ergebnis SET ringe = ?, version = version + 1 WHERE teilnehmer_id = ? AND distanz = 1", 300 + (i % 20), teilnehmer);
            zeiten.add((System.nanoTime() - a) / 1000);
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return zeiten;
    }

    private static double median(List<Long> us) {
        List<Long> s = us.stream().sorted().toList();
        return s.get(s.size() / 2) / 1000.0;
    }

    private static double max(List<Long> us) {
        return us.stream().mapToLong(Long::longValue).max().orElse(0) / 1000.0;
    }
}
