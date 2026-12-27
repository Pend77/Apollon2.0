package de.apollon.server.sicherung;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Welche automatischen Sicherungen bleiben (04 Nr. 66): die letzten 20 und je Tag die letzte für 30 Tage. Die neueste
 * bleibt immer (14 M2 Punkt 4).
 */
public final class Aufbewahrung {

    static final int LETZTE = 20;
    static final int TAGE = 30;

    private Aufbewahrung() {
    }

    public record Datei<T>(T kennung, LocalDateTime zeit) {
    }

    /** @return die Dateien, die weg dürfen */
    public static <T> List<Datei<T>> zuLoeschen(List<Datei<T>> dateien, LocalDate heute) {
        List<Datei<T>> neueste = dateien.stream().sorted(Comparator.comparing((Datei<T> d) -> d.zeit()).reversed()).toList();
        Set<Datei<T>> bleiben = new HashSet<>(neueste.subList(0, Math.min(LETZTE, neueste.size())));
        Set<LocalDate> tage = new HashSet<>();
        for (Datei<T> d : neueste) {
            LocalDate tag = d.zeit().toLocalDate();
            if (!tag.isBefore(heute.minusDays(TAGE - 1)) && tage.add(tag)) bleiben.add(d);
        }
        return neueste.stream().filter(d -> !bleiben.contains(d)).toList();
    }
}
