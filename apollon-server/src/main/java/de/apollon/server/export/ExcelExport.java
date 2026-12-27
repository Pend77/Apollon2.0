package de.apollon.server.export;

import de.apollon.domain.export.CsvExport;
import de.apollon.domain.export.ExportVorlage;
import de.apollon.domain.export.ExportVorlage.Spalte;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Schreibt Zeilen nach einer {@link ExportVorlage} als Excel-Datei (14 M12). Zahlen und Daten sind echte Zahlen und Daten,
 * alles andere ist Text. Eine Formel entsteht nie, auch wenn ein Name mit = beginnt: Textzellen führt Excel nicht aus.
 */
final class ExcelExport {

    private ExcelExport() {
    }

    static byte[] schreibe(ExportVorlage v, List<Map<String, Object>> zeilen) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            Sheet blatt = wb.createSheet("Ergebnisse");
            CellStyle text = wb.createCellStyle();
            text.setDataFormat(wb.createDataFormat().getFormat("@"));
            CellStyle[] stil = new CellStyle[v.spalten().size()];
            int[] breite = new int[v.spalten().size()];
            for (int i = 0; i < stil.length; i++) {
                stil[i] = wb.createCellStyle();
                // Java schreibt den Monat groß, Excel klein
                stil[i].setDataFormat(wb.createDataFormat().getFormat(CsvExport.datumsformat(v.spalten().get(i)).toLowerCase(java.util.Locale.ROOT)));
            }
            int nr = 0;
            if (v.kopfzeile()) {
                Font fett = wb.createFont();
                fett.setBold(true);
                CellStyle kopf = wb.createCellStyle();
                kopf.setFont(fett);
                Row r = blatt.createRow(nr++);
                for (int i = 0; i < stil.length; i++) {
                    String u = v.spalten().get(i).ueberschrift();
                    r.createCell(i).setCellValue(u);
                    r.getCell(i).setCellStyle(kopf);
                    breite[i] = u == null ? 0 : u.length();
                }
                blatt.createFreezePane(0, 1);
            }
            for (Map<String, Object> z : zeilen) {
                Row r = blatt.createRow(nr++);
                for (int i = 0; i < stil.length; i++) {
                    Spalte s = v.spalten().get(i);
                    Object o = s.festwert() != null ? s.festwert() : z.get(s.feld());
                    if (o == null) continue;
                    Cell c = r.createCell(i);
                    if (o instanceof Number n) {
                        c.setCellValue(n.doubleValue());
                    } else if (o instanceof LocalDate d) {
                        c.setCellValue(d);
                        c.setCellStyle(stil[i]);
                    } else {
                        c.setCellValue(CsvExport.text(s, z));
                        c.setCellStyle(text);
                    }
                    breite[i] = Math.max(breite[i], CsvExport.text(s, z).length());
                }
            }
            for (int i = 0; i < breite.length; i++) blatt.setColumnWidth(i, (Math.min(breite[i], 50) + 3) * 256);
            wb.write(aus);
            return aus.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
