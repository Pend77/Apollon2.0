package de.apollon.domain.protokoll;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * Verkettete Prüfsummen für das Änderungsprotokoll (07_Neue_Anforderungen A2). Jeder Eintrag trägt SHA-256 über
 * seine eigenen Felder und die Prüfsumme seines Vorgängers. Wird ein Eintrag nachträglich in der Datenbank geändert
 * oder mittendrin gelöscht, passt ab dieser Stelle keine Prüfsumme mehr.
 * <p>
 * Das Entfernen des letzten Eintrags fällt der Kette allein nicht auf. Dafür merkt sich Apollon getrennt den {@link Stand},
 * also wie viele Einträge es gibt und wie der letzte endet ({@link #ende}, 13 B10). Wer beides zugleich passend fälscht,
 * bleibt unentdeckt, die Datenbank liegt offen auf dem Laptop.
 */
public final class Pruefkette {

    /** Ein Eintrag der Kette: seine Felder in fester Reihenfolge und die gespeicherte Prüfsumme. */
    public record Glied(List<String> felder, String pruefsumme) {
    }

    /** Was nach dem letzten Eintrag gemerkt wurde. */
    public record Stand(int anzahl, String pruefsumme) {
    }

    /** Wie das Ende der Kette zum gemerkten Stand passt. */
    public enum Ende {
        PASST, EINTRAEGE_FEHLEN, VERAENDERT
    }

    /** @param stand null, wenn nichts gemerkt ist */
    public static Ende ende(List<Glied> kette, Stand stand) {
        if (stand == null) return kette.isEmpty() ? Ende.PASST : Ende.VERAENDERT;
        if (kette.size() < stand.anzahl()) return Ende.EINTRAEGE_FEHLEN;
        return kette.size() == stand.anzahl() && kette.getLast().pruefsumme().equals(stand.pruefsumme()) ? Ende.PASST : Ende.VERAENDERT;
    }

    private static final char TRENNER = '\u001f';
    private static final String LEER = "\u0000";

    private Pruefkette() {
    }

    /** @param vorgaenger Prüfsumme des vorigen Eintrags, beim ersten null */
    public static String pruefsumme(String vorgaenger, List<String> felder) {
        StringBuilder s = new StringBuilder(vorgaenger == null ? LEER : vorgaenger);
        for (String f : felder) s.append(TRENNER).append(f == null ? LEER : f);
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(s.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 fehlt in dieser Java-Installation.", e);
        }
    }

    /**
     * Rechnet die Kette nach dem Löschen persönlicher Daten neu (04 Nr. 67). Einträge, deren Prüfsumme schon vorher nicht
     * stimmte, bleiben unstimmig: Das Löschen eines Schützen darf eine frühere Veränderung von außen nicht verdecken.
     *
     * @param alt  Kette vor dem Löschen
     * @param neu  Felder nach dem Löschen, gleiche Reihenfolge
     * @return neue Prüfsummen
     */
    public static List<String> neuRechnen(List<Glied> alt, List<List<String>> neu) {
        List<String> summen = new java.util.ArrayList<>();
        String vorAlt = null;
        String vorNeu = null;
        for (int i = 0; i < alt.size(); i++) {
            Glied g = alt.get(i);
            boolean heil = pruefsumme(vorAlt, g.felder()).equals(g.pruefsumme());
            vorNeu = heil ? pruefsumme(vorNeu, neu.get(i)) : g.pruefsumme();
            vorAlt = g.pruefsumme();
            summen.add(vorNeu);
        }
        return summen;
    }

    /** Index des ersten Eintrags, dessen Prüfsumme nicht stimmt, oder -1, wenn die Kette heil ist. */
    public static int ersterBruch(List<Glied> kette) {
        String vorgaenger = null;
        for (int i = 0; i < kette.size(); i++) {
            Glied g = kette.get(i);
            if (!pruefsumme(vorgaenger, g.felder()).equals(g.pruefsumme())) return i;
            vorgaenger = g.pruefsumme();
        }
        return -1;
    }
}
