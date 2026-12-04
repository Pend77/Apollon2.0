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
 * Grenze: Das Entfernen des letzten Eintrags fällt so nicht auf.
 */
public final class Pruefkette {

    /** Ein Eintrag der Kette: seine Felder in fester Reihenfolge und die gespeicherte Prüfsumme. */
    public record Glied(List<String> felder, String pruefsumme) {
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
