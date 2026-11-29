package de.apollon.domain;

import de.apollon.domain.export.CsvExport;
import de.apollon.domain.export.ExportVorlage;
import de.apollon.domain.export.ExportVorlage.Spalte;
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
}
