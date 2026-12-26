package de.apollon.server.sicherung;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Aufbewahrung der automatischen Sicherungen (04 Nr. 66): die letzten 20 und je Tag eine für 30 Tage. */
class AufbewahrungTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 16);

    private static Aufbewahrung.Datei<String> d(LocalDateTime z) {
        return new Aufbewahrung.Datei<>(z.toString(), z);
    }

    @Test
    void heuteBleibenDieLetzten20() {
        List<Aufbewahrung.Datei<String>> dateien = new ArrayList<>();
        for (int i = 0; i < 30; i++) dateien.add(d(HEUTE.atTime(8, 0).plusMinutes(5L * i)));

        var weg = Aufbewahrung.zuLoeschen(dateien, HEUTE);

        assertThat(weg).hasSize(10);
        assertThat(weg).allMatch(x -> x.zeit().isBefore(HEUTE.atTime(8, 50)));
    }

    @Test
    void jeTagBleibtDieLetzteFuer30Tage() {
        List<Aufbewahrung.Datei<String>> dateien = new ArrayList<>();
        for (int tag = 0; tag < 40; tag++) {
            for (int i = 0; i < 3; i++) dateien.add(d(HEUTE.minusDays(tag).atTime(10 + i, 0)));
        }
        var weg = Aufbewahrung.zuLoeschen(dateien, HEUTE);
        var bleiben = dateien.stream().filter(x -> !weg.contains(x)).toList();

        // 20 neueste (heute und die letzten Tage) plus je Tag die letzte, 30 Tage zurück
        assertThat(bleiben).contains(d(HEUTE.minusDays(29).atTime(12, 0)));
        assertThat(bleiben).doesNotContain(d(HEUTE.minusDays(29).atTime(11, 0)), d(HEUTE.minusDays(30).atTime(12, 0)));
        assertThat(bleiben.stream().filter(x -> x.zeit().toLocalDate().isBefore(HEUTE.minusDays(29)))).isEmpty();
    }

    @Test
    void dieNeuesteBleibtImmer() {
        var alt = d(HEUTE.minusYears(1).atStartOfDay());
        assertThat(Aufbewahrung.zuLoeschen(List.of(alt), HEUTE)).isEmpty();
    }
}
