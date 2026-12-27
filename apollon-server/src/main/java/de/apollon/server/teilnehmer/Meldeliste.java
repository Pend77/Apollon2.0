package de.apollon.server.teilnehmer;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.DataValidationConstraint;
import org.apache.poi.ss.usermodel.DataValidationHelper;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Leere Meldeliste als Excel für die Vereine (14 M5). Bogen, Geschlecht und Startgruppe sind Auswahllisten, das
 * Geburtsdatum ist eine Datumsspalte. W2 liest die ausgefüllte Datei ohne Zuordnung ein.
 */
final class Meldeliste {

    private static final int ZEILEN = 300;

    private Meldeliste() {
    }

    static byte[] datei(List<String> boegen, int startgruppen, boolean international) {
        List<String> kopf = new ArrayList<>(List.of("Vorname", "Nachname", "Verein", "Bogen", "Geschlecht", "Geburtsdatum", "Passnummer"));
        if (startgruppen > 1) kopf.add("Startgruppe");
        if (international) kopf.add("Land");
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            Sheet blatt = wb.createSheet("Meldung");
            // Die Bögen stehen auf einem eigenen Blatt, weil eine Liste in der Zelle höchstens 255 Zeichen fasst
            Sheet auswahl = wb.createSheet("Auswahl");
            for (int i = 0; i < boegen.size(); i++) auswahl.createRow(i).createCell(0).setCellValue(boegen.get(i));
            wb.setSheetHidden(1, true);

            Font fett = wb.createFont();
            fett.setBold(true);
            CellStyle kopfstil = wb.createCellStyle();
            kopfstil.setFont(fett);
            CellStyle datum = wb.createCellStyle();
            datum.setDataFormat(wb.createDataFormat().getFormat("dd.mm.yyyy"));
            CellStyle text = wb.createCellStyle();
            text.setDataFormat(wb.createDataFormat().getFormat("@"));

            Row r = blatt.createRow(0);
            for (int i = 0; i < kopf.size(); i++) {
                r.createCell(i).setCellValue(kopf.get(i));
                r.getCell(i).setCellStyle(kopfstil);
                blatt.setColumnWidth(i, (kopf.get(i).equals("Verein") ? 30 : 18) * 256);
            }
            blatt.setDefaultColumnStyle(kopf.indexOf("Geburtsdatum"), datum);
            // Als Text, damit führende Nullen der Passnummer bleiben
            blatt.setDefaultColumnStyle(kopf.indexOf("Passnummer"), text);
            blatt.createFreezePane(0, 1);

            DataValidationHelper h = blatt.getDataValidationHelper();
            pruefung(blatt, h, h.createFormulaListConstraint("Auswahl!$A$1:$A$" + boegen.size()), kopf.indexOf("Bogen"),
                    "Bitte einen Bogen aus der Liste wählen.");
            pruefung(blatt, h, h.createExplicitListConstraint(new String[]{"m", "w"}), kopf.indexOf("Geschlecht"),
                    "Bitte m für männlich oder w für weiblich wählen.");
            pruefung(blatt, h, h.createDateConstraint(DataValidationConstraint.OperatorType.BETWEEN, "DATE(1900,1,1)", "TODAY()", null),
                    kopf.indexOf("Geburtsdatum"), "Bitte ein Datum wie 31.12.2010 eingeben.");
            if (startgruppen > 1) {
                String[] nummern = new String[startgruppen];
                for (int i = 0; i < startgruppen; i++) nummern[i] = String.valueOf(i + 1);
                pruefung(blatt, h, h.createExplicitListConstraint(nummern), kopf.indexOf("Startgruppe"), "Bitte eine Startgruppe aus der Liste wählen.");
            }
            wb.write(aus);
            return aus.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void pruefung(Sheet blatt, DataValidationHelper h, DataValidationConstraint regel, int spalte, String fehler) {
        DataValidation v = h.createValidation(regel, new CellRangeAddressList(1, ZEILEN, spalte, spalte));
        v.setShowErrorBox(true);
        v.createErrorBox("Das passt nicht", fehler);
        blatt.addValidationData(v);
    }
}
