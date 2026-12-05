package de.apollon.domain.zettel;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Optional;

/**
 * Stechen, Los und Finale erst nach Ablauf der Einspruchsfrist (04_Offene_Fragen Nr. 39). Alle Ergebnisse müssen
 * amtlich sein, dann muss die amtliche Ergebnisliste ausgehängt sein und die Frist abgelaufen. Die Frist kommt aus dem
 * Regelwerk: DSB 20 Minuten (SpO 6.3.6.1.7), WA 5 Minuten (Book 2, 3.12.3.1), DBSV 15 Minuten (WKO 1.10.4),
 * IFAA 60 Minuten (DFBV 9.6). Zwischen den Finalrunden gilt keine Frist (Nr. 40).
 */
public final class Aushangfrist {

    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");

    private Aushangfrist() {
    }

    /**
     * @param offen           Scheiben mit Ergebnissen, die noch nicht amtlich sind, z. B. „Scheibe 3“
     * @param ausgehaengt     true, wenn für alle beteiligten Startgruppen eine amtliche Liste aushängt
     * @param letzterAushang  der späteste dieser ersten amtlichen Aushänge, null wenn keiner
     * @param frist           Einspruchsfrist
     * @param jetzt           Zeit des Servers
     * @return Grund, warum es noch nicht weitergeht, leer wenn alles frei ist
     */
    public static Optional<String> sperre(Collection<String> offen, boolean ausgehaengt, LocalDateTime letzterAushang,
                                          Duration frist, LocalDateTime jetzt) {
        if (!offen.isEmpty()) {
            return Optional.of("Noch nicht alle Ergebnisse sind amtlich. Es fehlen erfasste und unterschriebene Zettel von "
                    + aufzaehlung(offen) + ".");
        }
        if (!ausgehaengt || letzterAushang == null) {
            return Optional.of("Bitte erst die amtliche Ergebnisliste aushängen. Danach können " + minuten(frist)
                    + " lang Einsprüche erhoben werden.");
        }
        LocalDateTime bis = letzterAushang.plus(frist);
        if (jetzt.isBefore(bis)) {
            return Optional.of("Einsprüche sind noch bis " + UHRZEIT.format(bis) + " Uhr möglich. Danach geht es weiter.");
        }
        return Optional.empty();
    }

    /** Ende der Frist, null ohne amtlichen Aushang. */
    public static LocalDateTime ende(LocalDateTime letzterAushang, Duration frist) {
        return letzterAushang == null ? null : letzterAushang.plus(frist);
    }

    static String minuten(Duration frist) {
        long m = frist.toMinutes();
        return m == 1 ? "1 Minute" : m + " Minuten";
    }

    /** „Scheibe 3“, „Scheibe 3 und Scheibe 5“, „Scheibe 3, Scheibe 5 und Scheibe 7“ */
    static String aufzaehlung(Collection<String> teile) {
        var liste = teile.stream().toList();
        if (liste.size() == 1) return liste.get(0);
        return String.join(", ", liste.subList(0, liste.size() - 1)) + " und " + liste.get(liste.size() - 1);
    }
}
