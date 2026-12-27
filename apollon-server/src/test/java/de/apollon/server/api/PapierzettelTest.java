package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Der unterschriebene Papierzettel ist führend (07_Neue_Anforderungen D1, 04_Offene_Fragen Nr. 37 bis 40).
 * Halle nach DSB, eine Distanz, Finale mit 4: Dora, Egon und Fritz stechen um den letzten Platz.
 */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:papierzettel;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/papierzettel"})
@AutoConfigureMockMvc
class PapierzettelTest {

    /** Ein Tablet im WLAN, nicht der Laptop. */
    private static final RequestPostProcessor TABLET = r -> {
        r.setRemoteAddr("192.0.2.31");
        return r;
    };

    @Autowired
    MockMvc mvc;

    TestTurnier t;

    @BeforeEach
    void vorbereiten() throws Exception {
        t = TestTurnier.mit(mvc, """
                {"name":"Papierzettel","typ":"HALLE","datum":"2027-01-16","distanzen":1,"finale":true,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":4}]}
                """, """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                Anton;A;BSC;R;m;01.01.1980
                Bert;B;BSC;R;m;01.01.1980
                Carl;C;BSC;R;m;01.01.1980
                Dora;D;SV;R;m;01.01.1980
                Egon;E;SV;R;m;01.01.1980
                Fritz;F;SV;R;m;01.01.1980
                """);
    }

    /** Summen am Laptop: Zettel erfasst, aber noch ohne Unterschriften. */
    private void alleErgebnisse() throws Exception {
        t.ergebnis("Anton", 1, 290, 20, 10);
        t.ergebnis("Bert", 1, 280, 10, 20);
        t.ergebnis("Carl", 1, 280, 10, 20);
        t.ergebnis("Dora", 1, 270, 0, 30);
        t.ergebnis("Egon", 1, 270, 0, 30);
        t.ergebnis("Fritz", 1, 270, 0, 30);
    }

    /** Hakt auf allen Zetteln beide Unterschriften ab, außer bei den genannten Schützen. */
    private void unterschreiben(String... ohne) throws Exception {
        List<Map<String, Object>> blaetter = JsonPath.read(t.json(t.basis + "/zettel"), "$.blaetter");
        for (Map<String, Object> b : blaetter) {
            String pfad = t.basis + "/zettel/" + b.get("startgruppe") + "/" + b.get("scheibe") + "/" + b.get("durchgang");
            List<Integer> ids = JsonPath.read(t.json(pfad), "$.zeilen[*].teilnehmerId");
            StringBuilder s = new StringBuilder();
            for (int id : ids) {
                if (List.of(ohne).stream().anyMatch(n -> t.ids.get(n) == id)) continue;
                s.append(s.isEmpty() ? "" : ",").append("{\"teilnehmerId\":").append(id).append(",\"schuetze\":true,\"schreiber\":true}");
            }
            mvc.perform(put(pfad + "/unterschriften").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"unterschriften\":[" + s + "]}")).andExpect(status().isOk());
        }
    }

    private void frist(Integer minuten) throws Exception {
        mvc.perform(post(t.basis + "/gleichstaende/aushangfrist").contentType(MediaType.APPLICATION_JSON)
                .content("{\"minuten\":" + minuten + "}")).andExpect(status().isOk());
    }

    private static String pfeile(int zehner, int neuner) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < zehner; i++) s.append(s.isEmpty() ? "" : ",").append("\"10\"");
        for (int i = 0; i < neuner; i++) s.append(",\"9\"");
        return s.toString();
    }

    /**
     * 14 M22 Fund P3: Das Tablet erfährt schon beim Öffnen der Scheibe, dass der Zettel erfasst ist, nicht erst beim
     * Speichern. Der Laptop darf Summen weiter korrigieren.
     */
    @Test
    void tabletErfaehrtVomErfasstenZettel() throws Exception {
        long anton = t.ids.get("Anton");
        mvc.perform(put(t.basis + "/eingabe/1/1").with(TABLET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + anton + ",\"pfeile\":[" + pfeile(15, 15) + "]}]}"))
                .andExpect(status().isOk());
        String e = "$.schuetzen[?(@.teilnehmerId == " + anton + ")].ergebnisse[0]";
        mvc.perform(get(t.basis + "/eingabe/1/1").with(TABLET))
                .andExpect(jsonPath(e + ".zettel").value(false))
                .andExpect(jsonPath(e + ".nurBuero").value(false));
        zettelOhneTablet("Anton", 283, 13, 17, true).andExpect(status().isOk());
        mvc.perform(get(t.basis + "/eingabe/1/1").with(TABLET))
                .andExpect(jsonPath(e + ".ringe").value(283))
                .andExpect(jsonPath(e + ".zettel").value(true))
                .andExpect(jsonPath(e + ".nurBuero").value(true));
        mvc.perform(get(t.basis + "/eingabe/1/1"))
                .andExpect(jsonPath(e + ".zettel").value(true))
                .andExpect(jsonPath(e + ".nurBuero").value(false));
    }

    /** 07 D1 Test: Tablet 285, Zettel 283, es gilt 283 ohne Wahl. Danach ändert das Tablet nichts mehr. */
    @Test
    void zettelGiltOhneWahl() throws Exception {
        long anton = t.ids.get("Anton");
        mvc.perform(put(t.basis + "/eingabe/1/1").with(TABLET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + anton + ",\"pfeile\":[" + pfeile(15, 15) + "]}]}"))
                .andExpect(status().isOk());
        mvc.perform(get(t.basis + "/zettel/1/1/1")).andExpect(jsonPath("$.zeilen[0].status").value("VORLAEUFIG"));
        mvc.perform(put(t.basis + "/zettel/1/1/1").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"eintraege\":[{\"teilnehmerId\":" + anton + ",\"ringe\":283,\"zaehler1\":13,\"zaehler2\":17}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zeilen[0].zettel.ringe").value(283))
                .andExpect(jsonPath("$.zeilen[0].tablet.ringe").value(285))
                .andExpect(jsonPath("$.zeilen[0].gleich").value(false));
        mvc.perform(get(t.basis + "/eingabe/1/1")).andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].ringe").value(283));
        // Das Tablet kann den Zettel nicht mehr überschreiben
        String daten = t.json(t.basis + "/eingabe/1/1");
        int version = JsonPath.<Integer>read(daten, "$.schuetzen[0].ergebnisse[0].version");
        mvc.perform(put(t.basis + "/eingabe/1/1").with(TABLET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + anton + ",\"pfeile\":[" + pfeile(16, 14)
                                + "],\"version\":" + version + "}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Der Zettel ist schon im Büro erfasst")));
        // „Tablet gilt“ gibt es nicht mehr
        mvc.perform(post(t.basis + "/zettel/entscheiden").contentType(MediaType.APPLICATION_JSON)
                .content("{\"teilnehmerId\":" + anton + ",\"durchgang\":1,\"gilt\":\"TABLET\"}")).andExpect(status().is4xxClientError());
    }

    /** DSB SpO 6.3.6.7.2: Pfeile vom Zettel eingetippt, Summe auf dem Zettel verrechnet, es gilt die Pfeilsumme. */
    @Test
    void zettelregelMitEingetipptenPfeilen() throws Exception {
        long anton = t.ids.get("Anton");
        mvc.perform(put(t.basis + "/eingabe/1/1").with(TABLET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + anton + ",\"pfeile\":[" + pfeile(15, 15) + "]}]}"))
                .andExpect(status().isOk());
        mvc.perform(put(t.basis + "/zettel/1/1/1").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"eintraege\":[{\"teilnehmerId\":" + anton + ",\"ringe\":290,\"pfeile\":[" + pfeile(15, 15) + "]}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zeilen[0].zettelSumme").value(290))
                .andExpect(jsonPath("$.zeilen[0].zettel.ringe").value(285))
                .andExpect(jsonPath("$.zeilen[0].gleich").value(true));
    }

    // ---- 09 K4: Zettelkontrolle ohne Tablet

    /** Speichert den Zettel eines Schützen am Laptop, ohne dass ein Tablet etwas geschickt hat. */
    private org.springframework.test.web.servlet.ResultActions zettelOhneTablet(String name, int ringe, int zehner,
                                                                               int neuner, boolean unterschrieben) throws Exception {
        long id = t.ids.get(name);
        String blatt = null;
        List<Map<String, Object>> blaetter = JsonPath.read(t.json(t.basis + "/zettel"), "$.blaetter");
        for (Map<String, Object> b : blaetter) {
            String pfad = t.basis + "/zettel/" + b.get("startgruppe") + "/" + b.get("scheibe") + "/" + b.get("durchgang");
            List<Integer> ids = JsonPath.read(t.json(pfad), "$.zeilen[*].teilnehmerId");
            if (ids.contains((int) id)) blatt = pfad;
        }
        return mvc.perform(put(blatt).contentType(MediaType.APPLICATION_JSON).content(
                "{\"eintraege\":[{\"teilnehmerId\":" + id + ",\"ringe\":" + ringe + ",\"zaehler1\":" + zehner
                        + ",\"zaehler2\":" + neuner + ",\"unterschriftSchuetze\":" + unterschrieben
                        + ",\"unterschriftSchreiber\":" + unterschrieben + "}]}"));
    }

    /** Turnier ohne jede Tablet-Eingabe: Die Übersicht zeigt alle Blätter aus dem Scheibenplan als offen. */
    @Test
    void ohneTabletAlleBlaetterAusDemScheibenplan() throws Exception {
        String json = t.json(t.basis + "/zettel");
        List<String> status = JsonPath.read(json, "$.blaetter[*].status");
        List<Integer> schuetzen = JsonPath.read(json, "$.blaetter[*].schuetzen");
        assertFalse(status.isEmpty());
        assertTrue(status.stream().allMatch("OFFEN"::equals), status.toString());
        assertEquals(6, schuetzen.stream().mapToInt(Integer::intValue).sum());
        assertEquals(status.size(), JsonPath.<Integer>read(json, "$.offen"));
        // Ein Blatt ohne Ergebnis lässt sich öffnen, die Zeilen haben noch keinen Status
        mvc.perform(get(t.basis + "/zettel/1/1/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zeilen[0].status").doesNotExist());
    }

    /** Zettel ohne Tablet mit 285, Zählern und beiden Unterschriften ergibt AMTLICH mit 285, protokolliert. */
    @Test
    void zettelOhneTabletWirdAmtlich() throws Exception {
        long anton = t.ids.get("Anton");
        zettelOhneTablet("Anton", 285, 15, 15, true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + anton + ")].status").value("AMTLICH"))
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + anton + ")].zettel.ringe").value(285))
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + anton + ")].ohneTablet").value(true))
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + anton + ")].tablet").value(org.hamcrest.Matchers.contains((Object) null)))
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + anton + ")].gleich").value(org.hamcrest.Matchers.contains((Object) null)));
        mvc.perform(get(t.basis + "/eingabe/1/1")).andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].ringe").value(285));
        // Unplausible Werte vom Zettel werden wie jede Eingabe abgewiesen
        zettelOhneTablet("Bert", 301, 0, 0, true).andExpect(status().isBadRequest());
    }

    /** Ohne Unterschrift bleibt der Zettel ohne Tablet ZETTEL_ERFASST, W6 lässt kein Stechen zu (wie 07 D1). */
    @Test
    void zettelOhneTabletOhneUnterschriftKeinStechen() throws Exception {
        zettelOhneTablet("Anton", 290, 20, 10, false).andExpect(status().isOk());
        zettelOhneTablet("Bert", 280, 10, 20, false);
        zettelOhneTablet("Carl", 280, 10, 20, false);
        zettelOhneTablet("Dora", 270, 0, 30, false);
        zettelOhneTablet("Egon", 270, 0, 30, false);
        zettelOhneTablet("Fritz", 270, 0, 30, false).andExpect(status().isOk());
        String json = t.json(t.basis + "/zettel");
        assertEquals(0, JsonPath.<Integer>read(json, "$.offen"));
        assertTrue(JsonPath.<Integer>read(json, "$.unterschrift") > 0);
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"weiter\":[" + t.ids.get("Fritz") + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Noch nicht alle Ergebnisse sind amtlich")));
    }

    /** Ein später eingehender Tablet-Wert 287 ändert das amtliche Ergebnis 285 nicht, er steht nur zum Vergleich da. */
    @Test
    void spaeteresTabletAendertDenZettelNicht() throws Exception {
        long anton = t.ids.get("Anton");
        zettelOhneTablet("Anton", 285, 15, 15, true).andExpect(status().isOk());
        int version = JsonPath.<Integer>read(t.json(t.basis + "/eingabe/1/1"), "$.schuetzen[0].ergebnisse[0].version");
        mvc.perform(put(t.basis + "/eingabe/1/1").with(TABLET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + anton + ",\"pfeile\":[" + pfeile(17, 13)
                                + "],\"version\":" + version + "}]}"))
                .andExpect(status().isOk());
        mvc.perform(get(t.basis + "/eingabe/1/1")).andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].ringe").value(285));
        mvc.perform(get(t.basis + "/zettel/1/1/1"))
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + anton + ")].status").value("AMTLICH"))
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + anton + ")].zettel.ringe").value(285))
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + anton + ")].tablet.ringe").value(287))
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + anton + ")].gleich").value(false))
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + anton + ")].ohneTablet").value(false));
        assertEquals(1, JsonPath.<Integer>read(t.json(t.basis + "/zettel"), "$.abweichungen"));
    }

    /** 07 D1 Test: Ohne Unterschrift bleibt das Ergebnis ZETTEL_ERFASST und W6 lässt kein Stechen zu. */
    @Test
    void ohneUnterschriftKeinStechen() throws Exception {
        alleErgebnisse();
        mvc.perform(get(t.basis + "/zettel/1/2/1"))
                .andExpect(jsonPath("$.zeilen[*].status", everyItem(is("ZETTEL_ERFASST"))))
                .andExpect(jsonPath("$.zeilen[0].meldung").value("Zettel zur Unterschrift zurückgeben."));
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].faelle[0].art").value("STECHEN"))
                .andExpect(jsonPath("$.klassen[0].gesperrt", containsString("Scheibe 1 und Scheibe 2")));
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"weiter\":[" + t.ids.get("Fritz") + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Noch nicht alle Ergebnisse sind amtlich")));
        unterschreiben("Fritz");
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].gesperrt", containsString("Zettel von Scheibe 2.")));
        mvc.perform(post(t.basis + "/finale/1/erstellen"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Scheibe 2")));
        // Ein amtliches Ergebnis lässt sich nicht beanstanden
        mvc.perform(post(t.basis + "/zettel/beanstanden").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + t.ids.get("Anton") + ",\"durchgang\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("amtlich")));
        mvc.perform(get(t.basis + "/ablauf")).andExpect(jsonPath("$.stationen[4].ampel").value("GELB"));
    }

    /** Beanstandet: Das Ergebnis zählt nicht, Fritz nimmt nicht mehr am Stechen teil (04 Nr. 37). */
    @Test
    void beanstandetesErgebnisZaehltNicht() throws Exception {
        alleErgebnisse();
        mvc.perform(post(t.basis + "/zettel/beanstanden").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teilnehmerId\":" + t.ids.get("Fritz") + ",\"durchgang\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zeilen[?(@.teilnehmerId == " + t.ids.get("Fritz") + ")].status").value("BEANSTANDET"));
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.klassen[0].schuetzen").value(5))
                .andExpect(jsonPath("$.klassen[0].faelle[?(@.art == 'STECHEN')].beteiligte[*].name",
                        containsInAnyOrder("Dora D", "Egon E")));
        String liste = t.json(t.basis + "/ergebnisse");
        assertEquals(java.util.Arrays.asList((Object) null), JsonPath.read(liste, "$.klassen[0].zeilen[?(@.vorname == 'Fritz')].platz"),
                "ohne gezähltes Ergebnis steht Fritz ohne Platz auf der Liste");
    }

    /** 07 D1 Test: „Vorläufige Ergebnisliste“, bis das letzte Ergebnis amtlich ist. */
    @Test
    void vorlaeufigeErgebnislisteBisAllesAmtlich() throws Exception {
        alleErgebnisse();
        assertFalse(JsonPath.<Boolean>read(t.json(t.basis + "/ergebnisse"), "$.amtlich"));
        assertTrue(pdfText().contains("Vorläufige Ergebnisliste"));
        mvc.perform(get(t.basis + "/monitor")).andExpect(jsonPath("$.klassen[0].zeilen[0].vorlaeufig").value(true));
        unterschreiben("Egon");
        assertFalse(JsonPath.<Boolean>read(t.json(t.basis + "/ergebnisse"), "$.amtlich"));
        unterschreiben();
        assertTrue(JsonPath.<Boolean>read(t.json(t.basis + "/ergebnisse"), "$.amtlich"));
        String text = pdfText();
        assertTrue(text.contains("Ergebnisliste") && !text.contains("Vorläufige"), text);
        mvc.perform(get(t.basis + "/monitor")).andExpect(jsonPath("$.klassen[0].zeilen[0].vorlaeufig").value(false));
        mvc.perform(get(t.basis + "/ablauf")).andExpect(jsonPath("$.stationen[4].ampel").value("GRUEN"));
    }

    /** 04 Nr. 39: Die Frist beginnt mit dem Aushang einer amtlichen Liste. Eine vorläufige Liste zählt nicht. */
    @Test
    void fristBeginntMitDemAmtlichenAushang() throws Exception {
        alleErgebnisse();
        mvc.perform(post(t.basis + "/aushang")).andExpect(status().isNoContent());
        unterschreiben();
        frist(0);
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.aushangfrist").value(0))
                .andExpect(jsonPath("$.aushangfristRegelwerk").value(20))
                .andExpect(jsonPath("$.klassen[0].gesperrt", containsString("Bitte erst die amtliche Ergebnisliste aushängen")));
        mvc.perform(post(t.basis + "/aushang")).andExpect(status().isNoContent());
        mvc.perform(get(t.basis + "/aenderungen")).andExpect(jsonPath("$.aushaenge[*].amtlich", containsInAnyOrder(false, true)));
        // DSB SpO 6.3.6.1.7: 20 Minuten nach der Veröffentlichung
        frist(null);
        mvc.perform(get(t.basis + "/gleichstaende"))
                .andExpect(jsonPath("$.aushangfrist").value(20))
                .andExpect(jsonPath("$.klassen[0].gesperrt", containsString("Einsprüche sind noch bis")));
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"weiter\":[" + t.ids.get("Fritz") + "]}"))
                .andExpect(status().isBadRequest());
        frist(0);
        mvc.perform(get(t.basis + "/gleichstaende")).andExpect(jsonPath("$.klassen[0].gesperrt").doesNotExist());
        mvc.perform(post(t.basis + "/gleichstaende/stechen").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"klasse\":1,\"weiter\":[" + t.ids.get("Fritz") + "]}"))
                .andExpect(status().isOk());
        mvc.perform(post(t.basis + "/gleichstaende/aushangfrist").contentType(MediaType.APPLICATION_JSON)
                .content("{\"minuten\":-5}")).andExpect(status().isBadRequest());
    }

    private String pdfText() throws Exception {
        byte[] pdf = mvc.perform(get(t.basis + "/pdf/ERGEBNISLISTE")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        return new PdfTextExtractor(new PdfReader(pdf)).getTextFromPage(1);
    }
}
