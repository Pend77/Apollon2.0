package de.apollon.server.datei;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Liest eine Tabelle aus CSV oder Excel als Zeilen mit Texten (07 E2). Excel über Apache POI
 * (04_Offene_Fragen Nr. 27), es zählt das erste Blatt. CSV in UTF-8 oder im Windows-Zeichensatz, Trennzeichen
 * Semikolon, Tab oder Komma, erkannt an der ersten Zeile.
 */
public final class Tabellendatei {

    private Tabellendatei() {
    }

    public static List<List<String>> lies(byte[] daten, String dateiname) {
        if (daten == null || daten.length == 0) throw new IllegalArgumentException("Die Datei ist leer.");
        String name = dateiname == null ? "" : dateiname.toLowerCase(Locale.ROOT);
        if (name.endsWith(".pdf") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png")) {
            throw new IllegalArgumentException("PDF-Dateien und Fotos lassen sich erst mit der KI einlesen. "
                    + "Bitte die Zahlen als CSV oder Excel speichern oder von Hand eintragen.");
        }
        if (name.endsWith(".xlsx") || name.endsWith(".xls") || istExcel(daten)) return excel(daten);
        return csv(text(daten));
    }

    /** Excel-Dateien beginnen mit PK (xlsx ist ein Zip) oder der OLE-Kennung (xls). */
    private static boolean istExcel(byte[] d) {
        return d.length > 4 && ((d[0] == 'P' && d[1] == 'K') || ((d[0] & 0xFF) == 0xD0 && (d[1] & 0xFF) == 0xCF));
    }

    private static List<List<String>> excel(byte[] daten) {
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(daten))) {
            Sheet blatt = wb.getSheetAt(0);
            DataFormatter format = new DataFormatter(Locale.GERMANY);
            var auswerter = wb.getCreationHelper().createFormulaEvaluator();
            List<List<String>> out = new ArrayList<>();
            for (Row r : blatt) {
                List<String> zeile = new ArrayList<>();
                int ende = Math.max(r.getLastCellNum(), 0);
                for (int i = 0; i < ende; i++) {
                    Cell c = r.getCell(i);
                    zeile.add(c == null ? "" : format.formatCellValue(c, auswerter).trim());
                }
                // Leere Zeilen davor bleiben als leere Zeile stehen, damit die Zeilennummern passen
                while (out.size() < r.getRowNum()) out.add(List.of());
                out.add(zeile);
            }
            return out;
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("Die Excel-Datei lässt sich nicht lesen. Ist sie vielleicht mit einem Kennwort geschützt?");
        }
    }

    /** Text in UTF-8 oder im Windows-Zeichensatz, z. B. für die KI (07 I1). */
    public static String alsText(byte[] daten) {
        return text(daten);
    }

    private static String text(byte[] daten) {
        int start = daten.length >= 3 && (daten[0] & 0xFF) == 0xEF && (daten[1] & 0xFF) == 0xBB && (daten[2] & 0xFF) == 0xBF ? 3 : 0;
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(daten, start, daten.length - start)).toString();
        } catch (CharacterCodingException e) {
            return new String(daten, Charset.forName("windows-1252"));
        }
    }

    static List<List<String>> csv(String text) {
        List<String> zeilen = text.lines().toList();
        List<List<String>> out = new ArrayList<>();
        if (zeilen.isEmpty()) return out;
        String kopf = zeilen.get(0);
        char trenner = kopf.contains(";") ? ';' : kopf.contains("\t") ? '\t' : ',';
        for (String z : zeilen) out.add(zerlege(z, trenner));
        return out;
    }

    /** Einfaches CSV mit Anführungszeichen. */
    static List<String> zerlege(String zeile, char trenner) {
        List<String> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inZitat = false;
        for (int i = 0; i < zeile.length(); i++) {
            char c = zeile.charAt(i);
            if (c == '"') {
                if (inZitat && i + 1 < zeile.length() && zeile.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    inZitat = !inZitat;
                }
            } else if (c == trenner && !inZitat) {
                out.add(sb.toString().trim());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        out.add(sb.toString().trim());
        return out;
    }
}
