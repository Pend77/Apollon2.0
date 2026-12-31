package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Der Monitor mit ?durchgang=n zeigt im Finale nur die Klassen dieser Startgruppe, im Baum und in der Laufleiste. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:monitorgruppe;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/monitorgruppe"})
@AutoConfigureMockMvc
class MonitorFinaleStartgruppeTest {

    @Autowired
    MockMvc mvc;

    /** Herren schießen in Startgruppe 1, Damen in 2, Master in 3. Je ein Einzelfinale, dazu das Mixed-Finale der Herren und Damen. */
    @Test
    void nurKlassenDerStartgruppe() throws Exception {
        StringBuilder csv = new StringBuilder("Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\n");
        for (char v : "ABCD".toCharArray()) {
            csv.append("Herr").append(v).append(";X;SV ").append(v).append(";R;m;01.01.1995\n");
            csv.append("Frau").append(v).append(";X;SV ").append(v).append(";R;w;01.01.1995\n");
            csv.append("Alt").append(v).append(";X;SV ").append(v).append(";R;m;01.01.1970\n");
        }
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"Gruppen","typ":"FREILUFT","datum":"2027-06-05","distanzen":2,"finale":true,"mannschaften":true,
                 "durchgaenge":3,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH","finalgroesse":4,"durchgang":1},
                            {"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"WEIBLICH","finalgroesse":4,"durchgang":2},
                            {"bogenart":"RECURVE","altersklasse":"MASTER","geschlecht":"MAENNLICH","finalgroesse":4,"durchgang":3}]}
                """, csv.toString());
        int ringe = 300;
        for (char v : "ABCD".toCharArray()) {
            mvc.perform(post(t.basis + "/mannschaften/mixed").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"teilnehmer\":[" + t.ids.get("Herr" + v) + "," + t.ids.get("Frau" + v) + "]}")).andExpect(status().isCreated());
            ringe -= 10;
            for (String n : List.of("Herr", "Frau", "Alt")) for (int d = 1; d <= 2; d++) t.ergebnis(n + v, d, ringe, 10, 4);
        }
        t.amtlich();
        for (int k = 1; k <= 3; k++) mvc.perform(post(t.basis + "/finale/" + k + "/erstellen")).andExpect(status().isOk());
        mvc.perform(post(t.basis + "/finale/1/erstellen?wettbewerb=MIXED")).andExpect(status().isOk());

        assertEquals(List.of("1-EINZEL", "2-EINZEL", "3-EINZEL", "1-MIXED"), baeume(t, ""));
        assertEquals(List.of("1-EINZEL", "1-MIXED"), baeume(t, "?durchgang=1"));
        // Das Mixed-Finale hängt an der Klasse der Männer und gehört auch zur Startgruppe der Frauen
        assertEquals(List.of("2-EINZEL", "1-MIXED"), baeume(t, "?durchgang=2"));
        assertEquals(List.of("3-EINZEL"), baeume(t, "?durchgang=3"));

        // Alle vier laufen, die Laufleiste der Startgruppe nennt nur ihre
        for (Object id : JsonPath.<List<Object>>read(t.json(t.basis + "/finale"), "$[*].runden[?(@.runde == 1)].matches[0].id")) {
            int version = JsonPath.<List<Integer>>read(t.json(t.basis + "/finale"), "$[*].runden[*].matches[?(@.id == " + id + ")].version").get(0);
            mvc.perform(put(t.basis + "/finale/match/" + id).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"passenA\":[27],\"passenB\":[26],\"version\":" + version + "}")).andExpect(status().isOk());
        }
        assertEquals(4, leiste(t, "").size());
        assertEquals(2, leiste(t, "?durchgang=1").size());
        // Das Mixed-Finale heißt überall „Recurve Mixed“ (13 B11)
        assertEquals(List.of("Recurve Herren", "Recurve Mixed"),
                leiste(t, "?durchgang=1").stream().map(x -> x.substring(0, x.indexOf(':'))).toList());
        assertEquals(2, leiste(t, "?durchgang=2").size());
        assertEquals(1, leiste(t, "?durchgang=3").size());
        // Auch die Frauen sehen das Mixed-Finale, der Monitor schaltet für sie auf das Finale um
        assertEquals("FINALE", JsonPath.read(t.json(t.basis + "/monitor?durchgang=2"), "$.ansicht"));
    }

    private List<String> baeume(TestTurnier t, String frage) throws Exception {
        String j = t.json(t.basis + "/finalbaum" + frage);
        List<Integer> nummern = JsonPath.read(j, "$.baeume[*].klasse");
        List<String> w = JsonPath.read(j, "$.baeume[*].wettbewerb");
        return java.util.stream.IntStream.range(0, w.size()).mapToObj(i -> nummern.get(i) + "-" + w.get(i)).toList();
    }

    private List<String> leiste(TestTurnier t, String frage) throws Exception {
        return JsonPath.read(t.json(t.basis + "/monitor" + frage), "$.laufleiste");
    }
}
