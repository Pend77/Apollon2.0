package de.apollon.domain;

import de.apollon.domain.export.CsvExport;
import de.apollon.domain.export.ExportVorlage;
import de.apollon.domain.export.ExportVorlage.Spalte;
import de.apollon.domain.export.ExportVorlage.Zeilenart;
import de.apollon.domain.export.Feldkatalog;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportTest {

    @Test
    void apollonVorlageHatDieAltenSpalten() {
        String csv = CsvExport.schreibe(ExportVorlage.apollonEinzel(), List.of());
        assertEquals("Start_Nr;Name;Verein;Klasse;K_Name;k_Zif;Pass_Nr;VereinsNrV;Land;Geb_datum;"
                + "Ring1;Ring2;Ring3;Ring4;GesSum;ZehnG;NeunG;Rang\r\n", csv);
        assertTrue(CsvExport.pruefe(ExportVorlage.apollonEinzel()).isEmpty());
    }

    @Test
    void eigeneVorlageMitDatumFestwertUndMaskierung() {
        ExportVorlage v = new ExportVorlage("DSB", ',', false, "UTF-8", List.of(
                Spalte.feld("Name", "name"), Spalte.datum("Geb", "geburtsdatum", "yyyy-MM-dd"),
                Spalte.fest("Quelle", "Apollon"), Spalte.feld("Abm", "abmeldung_einzel")));
        Map<String, Object> z = new HashMap<>();
        z.put("name", "Müller, Anna");
        z.put("geburtsdatum", LocalDate.of(1985, 3, 7));
        z.put("abmeldung_einzel", true);
        assertEquals("\"Müller, Anna\",1985-03-07,Apollon,X\r\n", CsvExport.schreibe(v, List.of(z)));
    }

    @Test
    void unbekanntesFeldWirdGemeldet() {
        ExportVorlage v = new ExportVorlage("x", ';', true, "UTF-8", List.of(Spalte.feld("A", "gibtsnicht")));
        assertEquals(1, CsvExport.pruefe(v).size());
    }

    /** Spalten der Tabelle Exp_excel_mann der alten Datenbank und Handbuch 13.2.4. */
    @Test
    void apollonMannschaftHatDieAltenSpalten() {
        assertEquals("Mannschaft;M_Klasse;M_K_Name;M_k_Zif;VereinsNrV;Land;MGesSum;MZehnG;MNeunG;"
                + "Teiln_1;Pass_nr_1;GesSum_1;E_Klasse_1;E_K_Zif_1;Teiln_2;Pass_nr_2;GesSum_2;E_Klasse_2;E_K_Zif_2;"
                + "Teiln_3;Pass_nr_3;GesSum_3;E_Klasse_3;E_K_Zif_3;E_Teiln_4;Pass_nr_4;GesSum_4;E_Klasse_4;E_K_Zif_4;rang\r\n",
                CsvExport.schreibe(ExportVorlage.apollonMannschaft(), List.of()));
        assertTrue(CsvExport.pruefe(ExportVorlage.apollonMannschaft()).isEmpty());
        assertTrue(CsvExport.pruefe(ExportVorlage.mannschaften()).isEmpty());
    }

    /** 14 M12 Punkt 3: Excel darf keinen Namen als Formel ausführen. */
    @Test
    void formelnWerdenText() {
        List<Spalte> spalten = List.of(Spalte.feld("=Kopf", "name"), Spalte.feld("P", "passnummer"), Spalte.feld("R", "rang"), Spalte.fest("F", "-"));
        ExportVorlage v = new ExportVorlage("x", ';', true, "UTF-8", spalten);
        assertEquals("'=Kopf;P;R;F\r\n'=1+1;'@SUM(A1);-3;-\r\n'\t=2;'+49;;-\r\n",
                CsvExport.schreibe(v, List.of(Map.of("name", "=1+1", "passnummer", "@SUM(A1)", "rang", -3), Map.of("name", "\t=2", "passnummer", "+49"))));
    }

    @Test
    void ueberschriftenEinerBeispieldateiFindenIhrFeld() {
        for (Spalte s : ExportVorlage.apollonEinzel().spalten()) {
            assertEquals(s.feld(), Feldkatalog.ausUeberschrift(Zeilenart.EINZEL, s.ueberschrift()).orElseThrow().schluessel(), s.ueberschrift());
        }
        for (Spalte s : ExportVorlage.apollonMannschaft().spalten()) {
            assertEquals(s.feld(), Feldkatalog.ausUeberschrift(Zeilenart.MANNSCHAFT, s.ueberschrift()).orElseThrow().schluessel(), s.ueberschrift());
        }
        assertEquals("geburtsdatum", Feldkatalog.ausUeberschrift(Zeilenart.EINZEL, "date of birth").orElseThrow().schluessel());
        assertTrue(Feldkatalog.ausUeberschrift(Zeilenart.EINZEL, "Schuhgröße").isEmpty());
        assertTrue(Feldkatalog.ausUeberschrift(Zeilenart.EINZEL, " ").isEmpty());
        // Ein Mannschaftsfeld gibt es in der Einzelliste nicht
        assertTrue(Feldkatalog.feld(Zeilenart.EINZEL, "m1_name").isEmpty());
    }

    @Test
    void falscheAngabenZurDateiWerdenGemeldet() {
        List<Spalte> s = List.of(Spalte.datum("G", "geburtsdatum", "HH:mm"));
        assertEquals(3, CsvExport.pruefe(new ExportVorlage("x", 'a', true, "UTF-7", s)).size());
        assertEquals(1, CsvExport.pruefe(new ExportVorlage("x", 'a', true, "UTF-7", s).mitDatei(ExportVorlage.Dateiart.EXCEL)).size());
    }
}
