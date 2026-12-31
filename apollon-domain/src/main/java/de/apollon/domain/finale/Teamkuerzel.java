package de.apollon.domain.finale;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Kürzel der Mitglieder im Mannschafts- und Mixed-Finale (13 B1). Der Zettel und das Tablet zeigen dieselben, damit
 * erkennbar ist, wer welchen Pfeil geschossen hat. Die Angabe ist freiwillig und ändert keine Wertung.
 */
public final class Teamkuerzel {

    private Teamkuerzel() {
    }

    /**
     * Anfangsbuchstaben von Vor- und Nachname, z. B. „AB“. Sind zwei gleich, kommt eine Zahl dazu: „AB1“, „AB2“.
     *
     * @param namen „Vorname Nachname“ in der Reihenfolge des Teams
     */
    public static List<String> fuer(List<String> namen) {
        List<String> roh = namen.stream().map(Teamkuerzel::initialen).toList();
        List<String> out = new ArrayList<>();
        for (int i = 0; i < roh.size(); i++) {
            String k = roh.get(i);
            if (roh.stream().filter(k::equals).count() == 1) {
                out.add(k);
                continue;
            }
            out.add(k + (roh.subList(0, i).stream().filter(k::equals).count() + 1));
        }
        return out;
    }

    private static String initialen(String name) {
        String[] t = name == null ? new String[0] : name.trim().split("\\s+");
        if (t.length == 0 || t[0].isEmpty()) return "?";
        String k = anfang(t[0]) + (t.length > 1 ? anfang(t[t.length - 1]) : "");
        return k.toUpperCase(Locale.GERMAN);
    }

    private static String anfang(String wort) {
        return wort.substring(0, wort.offsetByCodePoints(0, 1));
    }
}
