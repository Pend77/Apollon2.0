package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import de.apollon.server.finale.FinaleService;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Finale mit Freilosen vom Finalbaum bis zu Ergebnisliste, Siegerehrung und Urkunde. Wer keinen Gegner mehr bekommen
 * kann, kommt ohne Match weiter, auch um Platz 3 (World Archery Book 2, 4.5.1.2, und Book 3, 11.4.2).
 */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:finalefreilos;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/finalefreilos"})
@AutoConfigureMockMvc
class FinaleFreilosTest {

    static final String HALLE = """
            {"name":"Freilos","typ":"HALLE","datum":"2027-01-16","distanzen":1,"finale":true,
             "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":16}]}
            """;
    static final String WA_FREILUFT = """
            {"name":"Freilos WA","typ":"FREILUFT","regelwerk":"WA","runde":"FREI_72","datum":"2026-06-13","finale":true,
             "klassen":[{"bogenklasse":"RECURVE","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH","finalgroesse":32}]}
            """;
    static final String WA_3D = """
            {"name":"Freilos 3D","typ":"DREI_D","regelwerk":"WA","runde":"DREI_D","datum":"2026-07-04","finale":true,
             "klassen":[{"bogenklasse":"COMPOUND","altersgruppe":"ALLGEMEIN","geschlecht":"MAENNLICH"}]}
            """;

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    FinaleService service;

    // ---- Aufbau

    /** Schützen S1 bis Sn, S1 ist Setzplatz 1. Finale in der gewünschten Größe erstellt. */
    private TestTurnier finale(String turnier, int schuetzen, int groesse) throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum\n");
        for (int i = 1; i <= schuetzen; i++) csv.append("S").append(i).append(";N;")
                .append(turnier.contains("COMPOUND") ? "Compound" : "Recurve").append(";m;01.01.1990\n");
        TestTurnier t = TestTurnier.mit(mvc, turnier, csv.toString());
        int distanzen = turnier.contains("\"WA\"") ? 2 : 1;
        for (int i = 1; i <= schuetzen; i++) for (int d = 1; d <= distanzen; d++) t.ergebnis("S" + i, d, 200 - i, 10, 5);
        t.amtlich();
        mvc.perform(post(t.basis + "/gleichstaende/finalgroesse").contentType(MediaType.APPLICATION_JSON)
                .content("{\"klasse\":1,\"groesse\":" + groesse + "}")).andExpect(status().isOk());
        mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isOk());
        return t;
    }

    private static <T> T wert(String json, String pfad) {
        List<T> l = JsonPath.read(json, pfad);
        return l.isEmpty() ? null : l.get(0);
    }

    private Object match(TestTurnier t, int runde, int nummer, String feld) throws Exception {
        return wert(t.json(t.basis + "/finale"), "$[0].runden[?(@.runde == " + runde + ")].matches[" + (nummer - 1) + "]." + feld);
    }

    private long id(TestTurnier t, int runde, int nummer) throws Exception {
        return ((Number) match(t, runde, nummer, "id")).longValue();
    }

    /** Trägt die Summen ein, so dass die genannte Seite klar gewinnt. */
    private void summen(TestTurnier t, int runde, int nummer, String sieger) throws Exception {
        boolean satz = wert(t.json(t.basis + "/finale"), "$[*].satzsystem");
        int passen = satz ? 3 : (Integer) match(t, runde, nummer, "maxPassen");
        String hoch = String.join(",", java.util.Collections.nCopies(passen, String.valueOf(match(t, runde, nummer, "maxProPasse"))));
        String tief = String.join(",", java.util.Collections.nCopies(passen, "10"));
        mvc.perform(put(t.basis + "/finale/match/" + id(t, runde, nummer)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"passenA\":[" + (sieger.equals("A") ? hoch : tief) + "],\"passenB\":[" + (sieger.equals("A") ? tief : hoch)
                        + "],\"version\":" + match(t, runde, nummer, "version") + "}")).andExpect(status().isOk());
    }

    private void spiele(TestTurnier t, int runde, int nummer, String sieger) throws Exception {
        summen(t, runde, nummer, sieger);
        t.matchAmtlich(id(t, runde, nummer));
    }

    private String text(TestTurnier t, String dokument) throws Exception {
        PdfReader r = new PdfReader(mvc.perform(get(t.basis + "/pdf/" + dokument)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= r.getNumberOfPages(); i++) out.append(new PdfTextExtractor(r).getTextFromPage(i)).append('\n');
        return out.toString();
    }

    /** Ergebnisliste, Siegerehrung, Urkunden und die Rückfrage beim Abschluss. */
    private void fertig(TestTurnier t, List<String> reihenfolge, int ausFinale) throws Exception {
        assertEquals(true, JsonPath.read(t.json(t.basis + "/finale"), "$[0].fertig"));
        String e = t.json(t.basis + "/ergebnisse");
        assertEquals(List.of(), JsonPath.read(e, "$.offeneFinals"), "keine Rückfrage beim Abschluss");
        assertEquals(false, JsonPath.read(e, "$.klassen[0].finaleOffen"));
        assertEquals(true, JsonPath.read(e, "$.amtlich"));
        assertEquals(reihenfolge, JsonPath.read(e, "$.klassen[0].zeilen[*].vorname"));
        for (int i = 0; i < reihenfolge.size(); i++) {
            assertEquals(i + 1, (Integer) JsonPath.read(e, "$.klassen[0].zeilen[" + i + "].platz"));
            assertEquals(i < ausFinale, JsonPath.read(e, "$.klassen[0].zeilen[" + i + "].ausFinale"), reihenfolge.get(i));
        }
        String ehrung = text(t, "SIEGEREHRUNG?bis=3");
        String urkunden = text(t, "URKUNDEN?bis=3");
        for (String s : reihenfolge.subList(0, Math.min(3, reihenfolge.size()))) {
            assertTrue(ehrung.contains(s + " N"), ehrung);
            assertTrue(urkunden.contains(s + " N"), urkunden);
        }
        assertFalse(ehrung.contains("nicht zu Ende geschossen"), ehrung);
        assertFalse(urkunden.contains("Qualifikation"), urkunden);
        assertEquals("GRUEN", JsonPath.read(t.json(t.basis + "/ablauf"), "$.stationen[6].ampel"));
    }

    // ---- Größen

    /** Der gemeldete Fall: Setzplatz 1 hat ein Freilos im Halbfinale, der Verlierer des anderen ist Dritter. */
    @Test
    void dreiSchuetzenImViererfeld() throws Exception {
        TestTurnier t = finale(HALLE, 3, 4);
        spiele(t, 1, 2, "B");
        assertEquals("S3 N", match(t, 0, 1, "b.name"));
        assertEquals("B", match(t, 0, 1, "sieger"));
        spiele(t, 2, 1, "B");
        fertig(t, List.of("S2", "S1", "S3"), 3);
    }

    @Test
    void zweiSchuetzenImViererfeldOhnePlatzDrei() throws Exception {
        TestTurnier t = finale(HALLE, 2, 4);
        assertEquals(List.of(), JsonPath.read(t.json(t.basis + "/finale"), "$[0].runden[?(@.runde == 0)]"));
        spiele(t, 2, 1, "A");
        fertig(t, List.of("S1", "S2"), 2);
    }

    @Test
    void vierSchuetzenSchiessenUmPlatzDrei() throws Exception {
        TestTurnier t = finale(HALLE, 4, 4);
        spiele(t, 1, 1, "A");
        spiele(t, 1, 2, "B");
        spiele(t, 2, 1, "A");
        assertEquals(null, match(t, 0, 1, "sieger"));
        assertEquals(false, JsonPath.read(t.json(t.basis + "/finale"), "$[0].fertig"));
        assertEquals(1, JsonPath.<List<?>>read(t.json(t.basis + "/ergebnisse"), "$.offeneFinals").size());
        spiele(t, 0, 1, "A");
        fertig(t, List.of("S1", "S2", "S4", "S3"), 4);
    }

    /** World Archery, Feld für 8: Setzplatz 1 kommt ohne Match bis ins Finale, im Halbfinale fehlt der Gegner ganz. */
    @Test
    void dreiImAchterfeldNachWorldArchery() throws Exception {
        TestTurnier t = finale(WA_FREILUFT, 3, 8);
        assertEquals("S1 N", match(t, 3, 1, "a.name"));
        spiele(t, 2, 2, "A");
        spiele(t, 3, 1, "A");
        fertig(t, List.of("S1", "S3", "S2"), 3);
    }

    @Test
    void vierImAchterfeldNachWorldArchery() throws Exception {
        TestTurnier t = finale(WA_FREILUFT, 4, 8);
        spiele(t, 2, 1, "A");
        spiele(t, 2, 2, "B");
        spiele(t, 3, 1, "B");
        spiele(t, 0, 1, "B");
        fertig(t, List.of("S2", "S1", "S3", "S4"), 4);
    }

    @Test
    void fuenfImAchterfeldNachWorldArchery() throws Exception {
        TestTurnier t = finale(WA_FREILUFT, 5, 8);
        // Viertelfinale 5 gegen 4, alle anderen haben ein Freilos
        spiele(t, 1, 2, "A");
        spiele(t, 2, 1, "A");
        spiele(t, 2, 2, "B");
        spiele(t, 3, 1, "A");
        spiele(t, 0, 1, "A");
        fertig(t, List.of("S1", "S2", "S5", "S3", "S4"), 5);
    }

    /** World Archery 3D kennt kein Feld unter 16. Im Achtelfinale sind drei Matches ganz leer (9 und 8, 11 und 6, 7 und 10). */
    @Test
    void fuenfImSechzehnerfeldImDreiD() throws Exception {
        TestTurnier t = finale(WA_3D, 5, 16);
        spiele(t, 2, 2, "B");
        spiele(t, 3, 1, "A");
        spiele(t, 3, 2, "B");
        spiele(t, 4, 1, "A");
        spiele(t, 0, 1, "B");
        fertig(t, List.of("S1", "S2", "S3", "S4", "S5"), 5);
    }

    // ---- Verhalten

    /** Ein Finalbaum mit Freilos, aber ohne Pfeil, hat nicht begonnen. */
    @Test
    void nurFreiloseLassenSichNeuErstellen() throws Exception {
        TestTurnier t = finale(HALLE, 3, 4);
        mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isOk());
        spiele(t, 1, 2, "B");
        mvc.perform(post(t.basis + "/finale/1/erstellen")).andExpect(status().isBadRequest());
    }

    /** Der Dritte ohne Gegner ist vorläufig, bis der Zettel seines Halbfinales unterschrieben ist. */
    @Test
    void dritterErstMitDemHalbfinaleAmtlich() throws Exception {
        TestTurnier t = finale(HALLE, 3, 4);
        assertEquals("OFFEN", match(t, 0, 1, "zettel"));
        assertEquals(true, match(t, 0, 1, "freilos"));
        summen(t, 1, 2, "B");
        assertEquals("VORLAEUFIG", match(t, 0, 1, "zettel"));
        assertEquals("S3 N", match(t, 0, 1, "b.name"));
        assertEquals(List.of(), JsonPath.read(t.json(t.basis + "/finale"), "$[0].platzierung"));
        assertEquals(true, wert(t.json(t.basis + "/finalbaum"), "$.baeume[0].runden[?(@.runde == 0)].matches[0].vorlaeufig"));
        t.matchAmtlich(id(t, 1, 2));
        assertEquals("AMTLICH", match(t, 0, 1, "zettel"));
        assertEquals(List.of(3), JsonPath.read(t.json(t.basis + "/finale"), "$[0].platzierung[*].platz"));
        assertEquals(false, wert(t.json(t.basis + "/finalbaum"), "$.baeume[0].runden[?(@.runde == 0)].matches[0].vorlaeufig"));
    }

    /** Wird das Halbfinale berichtigt, wechselt der Dritte mit, ohne Frage nach einem begonnenen Folgematch. */
    @Test
    void berichtigtesHalbfinaleTauschtDenDritten() throws Exception {
        TestTurnier t = finale(HALLE, 3, 4);
        spiele(t, 1, 2, "B");
        zettelNeu(t, 1, 2);
        assertEquals("VORLAEUFIG", match(t, 0, 1, "zettel"));
        spiele(t, 1, 2, "A");
        assertEquals(false, match(t, 1, 2, "siegerStrittig"));
        assertEquals("S2 N", match(t, 0, 1, "b.name"));
        assertEquals("S3 N", match(t, 2, 1, "b.name"));
        spiele(t, 2, 1, "A");
        fertig(t, List.of("S1", "S3", "S2"), 3);
        // Hat das Finale begonnen, wird weiter gefragt
        zettelNeu(t, 1, 2);
        summen(t, 1, 2, "B");
        assertEquals(true, match(t, 1, 2, "siegerStrittig"));
        mvc.perform(post(t.basis + "/finale/match/" + id(t, 1, 2) + "/sieger").header("X-Apollon-Grund", "Zettel gilt")
                .contentType(MediaType.APPLICATION_JSON).content("{\"sieger\":\"B\"}")).andExpect(status().isOk());
        assertEquals("S3 N", match(t, 0, 1, "b.name"));
        assertEquals("S2 N", match(t, 2, 1, "b.name"));
        assertEquals(null, match(t, 2, 1, "sieger"));
    }

    private void zettelNeu(TestTurnier t, int runde, int nummer) throws Exception {
        mvc.perform(post(t.basis + "/finale/match/" + id(t, runde, nummer) + "/zettel/neu").header("X-Apollon-Grund", "vertauscht"))
                .andExpect(status().isOk());
    }

    /** Für ein Freilos gibt es kein Blatt, vor und nach dem Erstellen. */
    @Test
    void keinZettelFuerFreilose() throws Exception {
        TestTurnier t = finale(HALLE, 3, 4);
        assertEquals(2, seiten(t), "Halbfinale 2 und Finale");
        mvc.perform(get(t.basis + "/pdf/FINALZETTEL?klasse=1&runde=0")).andExpect(status().isBadRequest());
        jdbc.update("DELETE FROM finalmatch WHERE turnier_id = ?", turnier(t));
        assertEquals(2, seiten(t), "leere Zettel vor dem Erstellen");

        TestTurnier zwei = finale(HALLE, 2, 4);
        assertEquals(1, seiten(zwei), "nur das Finale");
        mvc.perform(get(zwei.basis + "/pdf/FINALZETTEL?klasse=1&runde=0")).andExpect(status().isBadRequest());
        assertEquals(4, seiten(finale(HALLE, 4, 4)));
    }

    private int seiten(TestTurnier t) throws Exception {
        return new PdfReader(mvc.perform(get(t.basis + "/pdf/FINALZETTEL?klasse=1")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray()).getNumberOfPages();
    }

    @Test
    void tabletUndLaufleisteKennenDasFreilos() throws Exception {
        TestTurnier t = finale(HALLE, 3, 4);
        summen(t, 1, 2, "B");
        String m = t.json(t.basis + "/eingabe/finale/" + id(t, 0, 1));
        assertEquals(true, JsonPath.read(m, "$.freilos"));
        assertEquals("S3 N", JsonPath.read(m, "$.b.name"));
        assertTrue(((String) JsonPath.read(m, "$.gesperrt")).contains("keinen Gegner"), m);
        mvc.perform(put(t.basis + "/eingabe/finale/" + id(t, 0, 1)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"saetzeA\":[],\"saetzeB\":[[\"10\"]],\"version\":" + match(t, 0, 1, "version") + "}")).andExpect(status().isBadRequest());
        List<String> l = JsonPath.read(t.json(t.basis + "/monitor"), "$.laufleiste");
        assertEquals(1, l.size(), l.toString());
        assertTrue(l.get(0).contains("Gold"), l.get(0));
    }

    /** Eine Klasse mit Finale, in der niemand schießt, hält die Station nicht offen. Mit Schützen schon. */
    @Test
    void leereKlasseHaeltDieStationNichtOffen() throws Exception {
        String zwei = HALLE.replace("\"klassen\":[", "\"klassen\":[{\"bogenart\":\"COMPOUND\",\"altersklasse\":\"HERREN\","
                + "\"geschlecht\":\"MAENNLICH\",\"finalgroesse\":16},");
        TestTurnier t = TestTurnier.mit(mvc, zwei, "Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum\n"
                + "S1;N;Recurve;m;01.01.1990\nS2;N;Recurve;m;01.01.1990\n");
        t.ergebnis("S1", 1, 200, 10, 5);
        t.ergebnis("S2", 1, 190, 10, 5);
        t.amtlich();
        mvc.perform(post(t.basis + "/gleichstaende/finalgroesse").contentType(MediaType.APPLICATION_JSON)
                .content("{\"klasse\":2,\"groesse\":4}")).andExpect(status().isOk());
        assertEquals("GELB", ampelFinale(t).replace("GRAU", "GELB"), "noch kein Finale");
        mvc.perform(post(t.basis + "/finale/2/erstellen")).andExpect(status().isOk());
        assertEquals("GELB", ampelFinale(t));
        String gold = "$[?(@.nummer == 2)].runden[?(@.runde == 2)].matches[0].";
        String f = t.json(t.basis + "/finale");
        mvc.perform(post(t.basis + "/finale/match/" + wert(f, gold + "id") + "/nicht-angetreten").contentType(MediaType.APPLICATION_JSON)
                .content("{\"abwesend\":\"B\",\"version\":" + wert(f, gold + "version") + "}")).andExpect(status().isOk());
        assertEquals("GRUEN", ampelFinale(t));
        mvc.perform(post(t.basis + "/teilnehmer/import?nurPruefen=false").contentType(MediaType.TEXT_PLAIN)
                .content("Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum\nC1;N;Compound;m;01.01.1990\n").header("X-Apollon-Grund", "Nachmeldung"))
                .andExpect(status().isOk());
        assertEquals("GELB", ampelFinale(t), "jetzt schießt dort jemand");
    }

    private String ampelFinale(TestTurnier t) throws Exception {
        return JsonPath.read(t.json(t.basis + "/ablauf"), "$.stationen[6].ampel");
    }

    // ---- Gegner nicht angetreten

    private ResultActions fehlt(TestTurnier t, int runde, int nummer, String abwesend) throws Exception {
        return mvc.perform(post(t.basis + "/finale/match/" + id(t, runde, nummer) + "/nicht-angetreten").contentType(MediaType.APPLICATION_JSON)
                .content("{\"abwesend\":\"" + abwesend + "\",\"version\":" + match(t, runde, nummer, "version") + "}"));
    }

    private ResultActions zurueck(TestTurnier t, int runde, int nummer) throws Exception {
        return mvc.perform(delete(t.basis + "/finale/match/" + id(t, runde, nummer) + "/nicht-angetreten?version="
                + match(t, runde, nummer, "version")));
    }

    /** World Archery Book 3, 11.4.2: Der Anwesende gewinnt ohne Zettel, der andere bekommt den Platz des Verlierers. */
    @Test
    void gegnerNichtAngetreten() throws Exception {
        TestTurnier t = finale(HALLE, 4, 4);
        fehlt(t, 2, 1, "A").andExpect(status().isBadRequest());
        fehlt(t, 1, 1, "B").andExpect(status().isOk());
        assertEquals("AMTLICH", match(t, 1, 1, "zettel"));
        assertEquals("B", match(t, 1, 1, "nichtAngetreten"));
        assertEquals("ENTSCHIEDEN", match(t, 1, 1, "status"));
        assertEquals("S4 N", match(t, 0, 1, "a.name"));
        assertEquals(3, seiten(t), "kein Zettel für das Match ohne Gegner");
        // Dort ist nichts mehr einzutragen
        mvc.perform(put(t.basis + "/finale/match/" + id(t, 1, 1)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"passenA\":[30],\"passenB\":[20],\"version\":" + match(t, 1, 1, "version") + "}")).andExpect(status().isBadRequest());
        String protokoll = t.json(t.basis + "/aenderungen");
        assertTrue(protokoll.contains("S4 N ist nicht angetreten. S1 N gewinnt ohne Zettel."), protokoll);

        // Zurücknehmen, dann wieder eintragen
        zurueck(t, 1, 1).andExpect(status().isOk());
        assertEquals(null, match(t, 1, 1, "sieger"));
        assertEquals(null, match(t, 2, 1, "a"));
        assertEquals(null, match(t, 0, 1, "a"));
        fehlt(t, 1, 1, "B").andExpect(status().isOk());

        spiele(t, 1, 2, "B");
        fehlt(t, 1, 2, "A").andExpect(status().isBadRequest());
        fehlt(t, 0, 1, "A").andExpect(status().isOk());
        zurueck(t, 1, 1).andExpect(status().isBadRequest());
        spiele(t, 2, 1, "A");
        fertig(t, List.of("S1", "S2", "S3", "S4"), 4);
    }

    /** Fehlt der Gegner im Halbfinale mit einem Freilos daneben, ist er ohne Match Dritter. */
    @Test
    void nichtAngetretenUndFreilos() throws Exception {
        TestTurnier t = finale(HALLE, 3, 4);
        fehlt(t, 1, 2, "A").andExpect(status().isOk());
        assertEquals("AMTLICH", match(t, 0, 1, "zettel"));
        assertEquals("S3 N", match(t, 0, 1, "b.name"));
        zurueck(t, 1, 2).andExpect(status().isOk());
        assertEquals(null, match(t, 0, 1, "b"));
        fehlt(t, 1, 2, "B").andExpect(status().isOk());
        fehlt(t, 0, 1, "A").andExpect(status().isBadRequest());
        fehlt(t, 2, 1, "B").andExpect(status().isOk());
        fertig(t, List.of("S1", "S3", "S2"), 3);
        assertEquals("FINALE", JsonPath.read(t.json(t.basis + "/monitor"), "$.ansicht"));
    }

    /** Sobald ein Pfeil eingetragen ist, zählt der Zettel. Eintragen darf es nur das Büro. */
    @Test
    void nichtAngetretenNurOhnePfeileUndNurImBuero() throws Exception {
        TestTurnier t = finale(HALLE, 4, 4);
        mvc.perform(put(t.basis + "/eingabe/finale/" + id(t, 1, 1)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"saetzeA\":[[\"10\"]],\"saetzeB\":[],\"version\":" + match(t, 1, 1, "version") + "}")).andExpect(status().isOk());
        fehlt(t, 1, 1, "B").andExpect(status().isBadRequest());
        mvc.perform(post(t.basis + "/finale/match/" + id(t, 1, 2) + "/nicht-angetreten").contentType(MediaType.APPLICATION_JSON)
                .content("{\"abwesend\":\"B\",\"version\":0}").with(r -> {
                    r.setRemoteAddr("192.0.2.31");
                    return r;
                })).andExpect(status().isForbidden());
        mvc.perform(delete(t.basis + "/finale/match/" + id(t, 1, 2) + "/nicht-angetreten?version=0").with(r -> {
            r.setRemoteAddr("192.0.2.31");
            return r;
        })).andExpect(status().isForbidden());
    }

    // ---- Finalbäume aus dem alten Stand

    /** So sah ein Finalbaum vor V61 aus: Freilose nur in Runde 1, alles andere ohne Gegner blieb offen. */
    private void alterStand(TestTurnier t) {
        jdbc.update("UPDATE finalmatch SET ausgang = NULL, sieger = NULL, entschieden_am = NULL WHERE turnier_id = ? AND runde <> 1 "
                + "AND ausgang IN ('FREILOS', 'ENTFALLEN')", turnier(t));
        jdbc.update("UPDATE finalmatch SET ausgang = NULL WHERE turnier_id = ? AND ausgang = 'ENTFALLEN'", turnier(t));
    }

    private static long turnier(TestTurnier t) {
        return Long.parseLong(t.basis.replaceAll("\\D", ""));
    }

    @Test
    void haengenderFinalbaumRepariertSich() throws Exception {
        TestTurnier t = finale(HALLE, 3, 4);
        spiele(t, 1, 2, "B");
        spiele(t, 2, 1, "B");
        alterStand(t);
        String vorher = zettel(t);
        assertEquals(false, JsonPath.read(t.json(t.basis + "/finale"), "$[0].fertig"));
        assertTrue(service.offeneTurniereMitFinale().contains(turnier(t)));
        service.freiloseErgaenzen(turnier(t));
        assertEquals(vorher, zettel(t), "Ergebnisse, Zettel und Unterschriften bleiben");
        fertig(t, List.of("S2", "S1", "S3"), 3);
        String p = t.json(t.basis + "/aenderungen");
        assertTrue(p.contains("Bronze ohne Gegner: S3 N"), p);
        assertEquals(true, JsonPath.read(p, "$.pruefung.unveraendert"));
        // Beim nächsten Start gibt es nichts mehr zu tun
        service.freiloseErgaenzen(turnier(t));
        assertEquals(p, t.json(t.basis + "/aenderungen"));
    }

    @Test
    void haengenderBaumMitZweiUndImAchterfeld() throws Exception {
        TestTurnier zwei = finale(HALLE, 2, 4);
        spiele(zwei, 2, 1, "A");
        alterStand(zwei);
        service.freiloseErgaenzen(turnier(zwei));
        fertig(zwei, List.of("S1", "S2"), 2);

        TestTurnier drei = finale(WA_FREILUFT, 3, 8);
        spiele(drei, 2, 2, "A");
        alterStand(drei);
        jdbc.update("UPDATE finalmatch SET teilnehmer_a = NULL, setz_a = NULL WHERE turnier_id = ? AND runde = 3", turnier(drei));
        assertEquals(null, match(drei, 3, 1, "a"));
        service.freiloseErgaenzen(turnier(drei));
        spiele(drei, 3, 1, "A");
        fertig(drei, List.of("S1", "S3", "S2"), 3);
    }

    /** Ein abgeschlossenes Turnier bleibt, wie es war. Erst das Wiederöffnen ergänzt das Finale. */
    @Test
    void abgeschlossenesTurnierBleibt() throws Exception {
        TestTurnier t = finale(HALLE, 3, 4);
        spiele(t, 1, 2, "B");
        spiele(t, 2, 1, "B");
        alterStand(t);
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().is2xxSuccessful());
        String liste = t.json(t.basis + "/ergebnisse");
        assertEquals(List.of("S1", "S2", "S3"), JsonPath.read(liste, "$.klassen[0].zeilen[*].vorname"));
        assertFalse(service.offeneTurniereMitFinale().contains(turnier(t)));
        service.freiloseErgaenzen(turnier(t));
        assertEquals(liste, t.json(t.basis + "/ergebnisse"));
        mvc.perform(post(t.basis + "/abschliessen?abgeschlossen=false").header("X-Apollon-Grund", "Finale fehlt")
                .header("X-Apollon-Bestaetigt", "true")).andExpect(status().is2xxSuccessful());
        fertig(t, List.of("S2", "S1", "S3"), 3);
    }

    private String zettel(TestTurnier t) {
        return jdbc.queryForList("SELECT id, passen_a, passen_b, sieger, erfassung, zettel_erfasst, zettel_am, unterschrift_a, unterschrift_b, "
                + "unterschrift_schreiber FROM finalmatch WHERE turnier_id = ? AND passen_a <> '' ORDER BY id", turnier(t)).toString();
    }

    // ---- Mannschaften und Mixed

    /**
     * Bei Teams ist das Feld nie größer als ihre Zahl, ein Freilos entsteht so nicht. Fehlt ein Team im Baum, gilt dieselbe
     * Regel. Tritt eins nicht an, gewinnt das andere.
     */
    @Test
    void mannschaftenUndMixed() throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n");
        for (char v : "ABCD".toCharArray()) {
            for (int i = 1; i <= 3; i++) csv.append(v).append(i).append(";X;SV ").append(v).append(";R;m;01.01.1990\n");
            csv.append(v).append("w;X;SV ").append(v).append(";R;w;01.01.1990\n");
        }
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Teams","typ":"FREILUFT","datum":"2027-06-05","distanzen":2,"finale":true,"mannschaften":true,"mannschaftsregel":"SPO",
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":0},
                            {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH","finalgroesse":0}]}
                """, csv.toString());
        int ringe = 300;
        for (char v : "ABCD".toCharArray()) {
            mvc.perform(post(t.basis + "/mannschaften").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + v + "\",\"teilnehmer\":["
                    + t.ids.get(v + "1") + "," + t.ids.get(v + "2") + "," + t.ids.get(v + "3") + "]}")).andExpect(status().isCreated());
            mvc.perform(post(t.basis + "/mannschaften/mixed").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"teilnehmer\":[" + t.ids.get(v + "w") + "," + t.ids.get(v + "1") + "]}")).andExpect(status().isCreated());
            ringe -= 10;
            for (String n : List.of("1", "2", "3", "w")) for (int d = 1; d <= 2; d++) t.ergebnis(v + n, d, ringe, 10, 4);
        }
        t.amtlich();

        for (String w : List.of("MANNSCHAFT", "MIXED")) {
            mvc.perform(post(t.basis + "/finale/1/erstellen?wettbewerb=" + w)).andExpect(status().isOk());
            // Setzplatz 4 fehlt im Baum
            assertEquals(1, jdbc.update("UPDATE finalmatch SET mannschaft_b = NULL, setz_b = NULL WHERE turnier_id = ? AND wettbewerb = ? "
                    + "AND runde = 1 AND nummer = 1", turnier(t), w));
        }
        service.freiloseErgaenzen(turnier(t));
        for (String w : List.of("MANNSCHAFT", "MIXED")) {
            String finale = "$[?(@.wettbewerb == '" + w + "')]";
            for (int runde : new int[]{1, 2}) {
                String m = finale + ".runden[?(@.runde == " + runde + ")].matches[" + (runde == 1 ? 1 : 0) + "].";
                String f = t.json(t.basis + "/finale");
                mvc.perform(post(t.basis + "/finale/match/" + wert(f, m + "id") + "/nicht-angetreten").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"abwesend\":\"" + (runde == 1 ? "A" : "B") + "\",\"version\":" + wert(f, m + "version") + "}")).andExpect(status().isOk());
            }
            String f = t.json(t.basis + "/finale");
            assertEquals(List.of(true), JsonPath.read(f, finale + ".fertig"));
            assertEquals(List.of(1, 2, 3), JsonPath.read(f, finale + ".platzierung[*].platz"));
        }
        String e = t.json(t.basis + "/ergebnisse");
        assertEquals(List.of(), JsonPath.read(e, "$.offeneFinals"));
        assertEquals(List.of("A", "B", "C", "D"), JsonPath.read(e, "$.mannschaften[?(@.titel == 'Recurve Herren')].zeilen[*].name"));
    }
}
