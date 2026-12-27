package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Meldekette (14 M9): Kreise an den Bezirk und Bezirk an das Land, wie in 02_Wizards beschrieben. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:meldekette;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/meldekette"})
@AutoConfigureMockMvc
class MeldeketteTest {

    private static final String KOPF = "Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum;Passnummer;Vorleistung;Herkunft;Stand der Datei\n";
    private static final String KLASSEN = """
            "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                       {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH"},
                       {"bogenart":"RECURVE","altersklasse":"MASTER","geschlecht":"MAENNLICH"}]""";

    @Autowired
    MockMvc mvc;

    String bezirk;

    @BeforeEach
    void vorbereiten() throws Exception {
        bezirk = anlegen("Bezirk", "BEZIRK", "2027-01-30", KLASSEN);
    }

    private String anlegen(String name, String ebene, String datum, String klassen) throws Exception {
        String t = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + name
                        + "\",\"typ\":\"HALLE\",\"datum\":\"" + datum + "\",\"distanzen\":1,\"meisterschaft\":true,\"ebene\":\"" + ebene + "\"," + klassen + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return "/api/turnier/" + JsonPath.read(t, "$.id");
    }

    private static String zeile(String vorname, String g, int jahr, String pass, int ringe, String herkunft) {
        return vorname + ";Muster;BSC " + herkunft + ";R;" + g + ";01.01." + jahr + ";" + pass + ";" + ringe + ";Kreis " + herkunft + ";12.01.2027 18:40\n";
    }

    private static final String HAMM = KOPF + zeile("Anna", "w", 1990, "A1", 512, "Hamm") + zeile("Dora", "w", 1991, "D1", 501, "Hamm")
            + zeile("Emil", "m", 1992, "E1", 490, "Hamm") + zeile("Fritz", "m", 1970, "F1", 480, "Hamm");
    private static final String UNNA = KOPF + zeile("Anna", "w", 1990, "A1", 524, "Unna") + zeile("Gerd", "m", 1985, "G1", 470, "Unna");

    private static MockMultipartFile datei(String csv) {
        return new MockMultipartFile("datei", "meldung.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
    }

    private String pruefen(String csv) throws Exception {
        return mvc.perform(multipart(bezirk + "/meldungen/pruefen").file(datei(csv))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** Übernimmt die vorgewählten Zeilen und dazu {@code auch}, aber nicht {@code ohne}. */
    private void uebernehmen(String csv, List<String> auch, List<String> ohne) throws Exception {
        String v = pruefen(csv);
        List<Map<String, Object>> zeilen = JsonPath.read(v, "$.zeilen");
        String[] wahl = zeilen.stream().filter(z -> !ohne.contains(z.get("name")) && ((Boolean) z.get("vorgewaehlt") || auch.contains(z.get("name"))))
                .map(z -> (String) z.get("id")).toArray(String[]::new);
        mvc.perform(multipart(bezirk + "/meldungen").file(datei(csv)).param("herkunft", JsonPath.<String>read(v, "$.herkunft"))
                .param("kennung", JsonPath.<String>read(v, "$.kennung")).param("wahl", wahl)).andExpect(status().isOk());
    }

    /** „DOPPELT Anna Muster: ... → ...“ je Zeile der Vorschau. */
    private static List<String> kurz(String vorschau) {
        List<Map<String, Object>> zeilen = JsonPath.read(vorschau, "$.zeilen");
        return zeilen.stream().map(z -> z.get("art") + " " + z.get("name") + ": " + z.get("vorher") + " → " + z.get("nachher")
                + ((Boolean) z.get("vorgewaehlt") ? " x" : "")).toList();
    }

    private Map<String, Object> teilnehmer(String vorname) throws Exception {
        String l = mvc.perform(get(bezirk + "/teilnehmer")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.<List<Map<String, Object>>>read(l, "$.teilnehmer[?(@.vorname == '" + vorname + "')]").stream().findFirst().orElse(null);
    }

    private long id(String vorname) throws Exception {
        return ((Number) teilnehmer(vorname).get("id")).longValue();
    }

    /** Beispiel 1: zwei Kreise, Anna steht in beiden Dateien, Unna meldet mehr Ringe. */
    @Test
    void zweiKreiseUndEineDoppelte() throws Exception {
        uebernehmen(HAMM, List.of(), List.of());
        String v = pruefen(UNNA);
        assertEquals(List.of("DOPPELT Anna Muster: Kreis Hamm: Recurve Damen, 512 Ringe → Kreis Unna: Recurve Damen, 524 Ringe x",
                "NEU Gerd Muster: null → 470 Ringe x"), kurz(v));
        assertTrue(JsonPath.<String>read(v, "$.zeilen[0].hinweis").contains("SpO 0.7.4.1"));
        uebernehmen(UNNA, List.of(), List.of());
        mvc.perform(get(bezirk + "/meldungen"))
                .andExpect(jsonPath("$.aktiv").value(true))
                .andExpect(jsonPath("$.herkuenfte[0].name").value("Kreis Hamm"))
                .andExpect(jsonPath("$.herkuenfte[0].stand").value("2027-01-12T18:40:00"))
                .andExpect(jsonPath("$.herkuenfte[0].gemeldet").value(4))
                .andExpect(jsonPath("$.herkuenfte[0].woanders").value(1))
                .andExpect(jsonPath("$.herkuenfte[1].gemeldet").value(2));
        assertEquals(524, teilnehmer("Anna").get("vorleistung"));
        // Der Limitrechner zählt sie nur einmal
        mvc.perform(get(bezirk + "/limit")).andExpect(jsonPath("$.klassen[1].meldungen").value(2));
        // Dieselben Dateien noch einmal: nichts zu tun
        assertEquals(List.of(), kurz(pruefen(HAMM)));
        assertEquals(List.of(), kurz(pruefen(UNNA)));
    }

    /** Berichtigte Datei derselben Herkunft: nur der Unterschied, von Hand Geändertes bleibt. */
    @Test
    void erneutesEinlesenDerselbenHerkunft() throws Exception {
        uebernehmen(HAMM, List.of(), List.of());
        // Das Büro setzt Fritz von Master zu den Herren
        mvc.perform(put(bezirk + "/teilnehmer/" + id("Fritz")).contentType(MediaType.APPLICATION_JSON).content("{\"klasseNummer\":1}"))
                .andExpect(status().isOk());
        String neu = KOPF + zeile("Anna", "w", 1990, "A1", 512, "Hamm") + zeile("Dora", "w", 1991, "D1", 511, "Hamm")
                + zeile("Carl", "m", 1993, "C1", 498, "Hamm") + zeile("Fritz", "m", 1970, "F1", 480, "Hamm");
        assertEquals(List.of("GEAENDERT Dora Muster: 501 Ringe → 511 Ringe x", "NEU Carl Muster: null → 498 Ringe x",
                "VON_HAND Fritz Muster: Recurve Herren → Recurve Master", "ENTFAELLT Emil Muster: gemeldet → nicht mehr in der Datei"), kurz(pruefen(neu)));
        uebernehmen(neu, List.of(), List.of());
        assertEquals(511, teilnehmer("Dora").get("vorleistung"));
        assertEquals("Recurve Herren", teilnehmer("Fritz").get("klasse"));
        assertTrue(teilnehmer("Emil") != null, "ohne Haken bleibt Emil");
        // Mit Haken wird er gelöscht, und Fritz folgt der Datei
        uebernehmen(neu, List.of("Emil Muster", "Fritz Muster"), List.of());
        assertTrue(teilnehmer("Emil") == null);
        assertEquals("Recurve Master", teilnehmer("Fritz").get("klasse"));
        assertEquals(List.of(), kurz(pruefen(neu)));
    }

    /** Fällt die geltende Meldung weg, zählt wieder die andere. Beim Entfernen einer Herkunft ebenso. */
    @Test
    void andereMeldungGiltWieder() throws Exception {
        uebernehmen(HAMM, List.of(), List.of());
        uebernehmen(UNNA, List.of(), List.of());
        String ohneAnna = KOPF + zeile("Gerd", "m", 1985, "G1", 470, "Unna");
        assertEquals(List.of("ENTFAELLT Anna Muster: gemeldet → es gilt wieder Kreis Hamm: Recurve Damen, 512 Ringe"), kurz(pruefen(ohneAnna)));
        uebernehmen(ohneAnna, List.of("Anna Muster"), List.of());
        assertEquals(512, teilnehmer("Anna").get("vorleistung"));

        String u = mvc.perform(get(bezirk + "/meldungen")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        mvc.perform(delete(bezirk + "/meldungen/" + JsonPath.read(u, "$.herkuenfte[1].id"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.herkuenfte.length()").value(1));
        assertTrue(teilnehmer("Gerd") == null);
        assertTrue(teilnehmer("Anna") != null);
    }

    /** Entscheidet sich das Büro gegen die zweite Meldung, bleibt die erste und die Datei fragt nicht wieder. */
    @Test
    void doppelteAbgelehnt() throws Exception {
        uebernehmen(HAMM, List.of(), List.of());
        uebernehmen(UNNA, List.of(), List.of("Anna Muster"));
        assertEquals(512, teilnehmer("Anna").get("vorleistung"));
        assertEquals(List.of(), kurz(pruefen(UNNA)));
    }

    /** Wer schon ein Ergebnis hat, bleibt immer. */
    @Test
    void mitErgebnisBleibt() throws Exception {
        uebernehmen(HAMM, List.of(), List.of());
        mvc.perform(post(bezirk + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"MELDEREIHENFOLGE\"}")).andExpect(status().isOk());
        String platz = (String) teilnehmer("Emil").get("startplatz");
        mvc.perform(put(bezirk + "/eingabe/1/" + platz.substring(0, platz.length() - 1)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + id("Emil") + ",\"ringe\":280,\"zaehler1\":10,\"zaehler2\":20,\"version\":null}]}"))
                .andExpect(status().isOk());
        String ohneEmil = HAMM.lines().filter(z -> !z.startsWith("Emil")).collect(Collectors.joining("\n"));
        String v = pruefen(ohneEmil);
        assertFalse(JsonPath.<Boolean>read(v, "$.zeilen[0].waehlbar"));
        uebernehmen(ohneEmil, List.of("Emil Muster"), List.of());
        assertTrue(teilnehmer("Emil") != null);
        String u = mvc.perform(get(bezirk + "/meldungen")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        mvc.perform(delete(bezirk + "/meldungen/" + JsonPath.read(u, "$.herkuenfte[0].id"))).andExpect(status().isOk());
        assertTrue(teilnehmer("Emil") != null);
        assertTrue(teilnehmer("Dora") == null);
    }

    /** Hat sich seit der Vorschau etwas geändert, wird nicht blind übernommen. */
    @Test
    void veralteteVorschau() throws Exception {
        String v = pruefen(HAMM);
        uebernehmen(HAMM, List.of(), List.of());
        mvc.perform(multipart(bezirk + "/meldungen").file(datei(HAMM)).param("herkunft", "Kreis Hamm")
                .param("kennung", JsonPath.<String>read(v, "$.kennung")).param("wahl", "N2")).andExpect(status().isBadRequest());
    }

    /** Beispiel 2: Das Land bekommt die vom Bezirk festgelegte Klasse, das neue Sportjahr wechselt die Altersklasse. */
    @Test
    void bezirkAnDasLand() throws Exception {
        TestTurnier b = TestTurnier.mit(mvc, """
                {"name":"Bezirk West","typ":"HALLE","datum":"2026-11-14","distanzen":1,"meisterschaft":true,"ebene":"BEZIRK",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"JUGEND","geschlecht":"MAENNLICH"},
                            {"bogenart":"RECURVE","altersklasse":"MASTER","geschlecht":"MAENNLICH"}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Jonas;J;BSC;R;m;01.06.2009
                Max;M;BSC;R;m;01.01.1970
                """);
        b.ergebnis("Jonas", 1, 270, 10, 10);
        b.ergebnis("Max", 1, 280, 14, 12);
        mvc.perform(get(b.basis + "/meldeklassen")).andExpect(jsonPath("$.naechste").value("Landesmeisterschaft"))
                .andExpect(jsonPath("$.sportjahr").value(2027))
                .andExpect(jsonPath("$.klassen[1].wahl[1].text").value("Recurve Herren"));
        mvc.perform(put(b.basis + "/meldeklassen/2").contentType(MediaType.APPLICATION_JSON).content("{\"als\":\"HERREN\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.klassen[1].als").value("HERREN"));
        mvc.perform(put(b.basis + "/meldeklassen/2").contentType(MediaType.APPLICATION_JSON).content("{\"als\":\"JUGEND\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(b.basis + "/ergebnisse"))
                .andExpect(jsonPath("$.qualifikation[0].meldungen[0].meldeklasse").value("Recurve Junioren"))
                .andExpect(jsonPath("$.qualifikation[0].meldungen[0].meldehinweis").value("Wechselt mit dem Sportjahr von Jugend zu Junioren, "
                        + "geschossen auf 40er, dort ist es Spot. Die Ringe sind nicht vergleichbar."))
                .andExpect(jsonPath("$.qualifikation[1].meldungen[0].meldeklasse").value("Recurve Herren"));

        String csv = new String(mvc.perform(get(b.basis + "/meldung.csv")).andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        bezirk = anlegen("Land", "LAND", "2027-02-20", """
                "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                           {"bogenart":"RECURVE","altersklasse":"MASTER","geschlecht":"MAENNLICH"}]""");
        String v = pruefen(csv);
        assertEquals("Bezirk West", JsonPath.read(v, "$.herkunft"));
        uebernehmen(csv, List.of(), List.of());
        // Max wäre nach Alter Master, gemeldet ist er für die Herren
        assertEquals("Recurve Herren", teilnehmer("Max").get("klasse"));
        // Junioren gibt es beim Land nicht: nach Alter die nächsthöhere, mit Hinweis
        assertEquals("Recurve Herren", teilnehmer("Jonas").get("klasse"));
        assertTrue(JsonPath.<List<String>>read(v, "$.zeilen[?(@.name == 'Jonas J')].hinweis").get(0).contains("wird hier nicht angeboten"));
    }

    /** Beim Verein und bei Turnieren ohne Meisterschaft gibt es keine Ansicht. */
    @Test
    void nurUeberDerVereinsebene() throws Exception {
        String verein = anlegen("Verein", "VEREIN", "2027-01-10", KLASSEN);
        mvc.perform(get(verein + "/meldungen")).andExpect(jsonPath("$.aktiv").value(false));
        mvc.perform(multipart(verein + "/meldungen/pruefen").file(datei(HAMM))).andExpect(status().isBadRequest());
    }
}
