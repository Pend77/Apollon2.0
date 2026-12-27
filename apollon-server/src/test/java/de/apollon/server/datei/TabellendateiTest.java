package de.apollon.server.datei;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Datumszellen aus Excel, unabhängig vom Format der Zelle (14 M5). */
class TabellendateiTest {

    @Test
    void datumszelleWirdAlsTagGelesen() throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            Row r = wb.createSheet().createRow(0);
            String[] formate = {"m/d/yy", "mm/dd/yyyy", "dd.mm.yyyy", "yyyy-mm-dd", "[$-409]mmmm d, yyyy"};
            for (int i = 0; i < formate.length; i++) {
                CellStyle s = wb.createCellStyle();
                s.setDataFormat(wb.createDataFormat().getFormat(formate[i]));
                Cell c = r.createCell(i);
                c.setCellValue(LocalDate.of(2012, 3, 4));
                c.setCellStyle(s);
            }
            r.createCell(formate.length).setCellValue(2012);
            wb.write(aus);
            assertEquals(List.of(List.of("04.03.2012", "04.03.2012", "04.03.2012", "04.03.2012", "04.03.2012", "2012")),
                    Tabellendatei.lies(aus.toByteArray(), "a.xlsx"));
        }
    }
}
