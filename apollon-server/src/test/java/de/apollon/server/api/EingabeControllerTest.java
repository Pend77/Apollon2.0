package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Wizard 5 über die REST-API: zwei Herren und ein Schüler C auf je einer Scheibe. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:wizard5;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class EingabeControllerTest {

    @Autowired
    MockMvc mvc;

    String basis;
    long a;
    long b;
    long kind;

    @BeforeEach
    void vorbereiten() throws Exception {
        String t = mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Eingabetest","typ":"HALLE","datum":"2027-01-16",
                         "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"},
                                    {"bogenart":"RECURVE","altersklasse":"SCHUELER_C","geschlecht":"GEMISCHT"}]}
                        """)).andReturn().getResponse().getContentAsString();
        basis = "/api/turnier/" + JsonPath.read(t, "$.id");
        mvc.perform(post(basis + "/teilnehmer/import?nurPruefen=false").contentType(MediaType.TEXT_PLAIN).content("""
                Vorname;Nachname;Bogen;Geschlecht;Geburtsdatum
                Anton;A;R;m;01.01.1980
                Bert;B;R;m;01.01.1981
                Kim;Kind;R;w;01.01.2019
                """));
        mvc.perform(post(basis + "/scheibenplan/erstellen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"proScheibe\":4,\"verteilung\":\"MELDEREIHENFOLGE\"}"));
        String liste = mvc.perform(get(basis + "/teilnehmer")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        a = ((Number) JsonPath.<List<Object>>read(liste, "$.teilnehmer[?(@.vorname == 'Anton')].id").get(0)).longValue();
        b = ((Number) JsonPath.<List<Object>>read(liste, "$.teilnehmer[?(@.vorname == 'Bert')].id").get(0)).longValue();
        kind = ((Number) JsonPath.<List<Object>>read(liste, "$.teilnehmer[?(@.vorname == 'Kim')].id").get(0)).longValue();
    }

    /** Schütze und Schreiber haben auf Scheibe 1 unterschrieben (07 D1). */
    private void unterschreiben(int scheibe, int durchgang, long... ids) throws Exception {
        StringBuilder s = new StringBuilder();
        for (long id : ids) s.append(s.isEmpty() ? "" : ",").append("{\"teilnehmerId\":").append(id).append(",\"schuetze\":true,\"schreiber\":true}");
        mvc.perform(put(basis + "/zettel/1/" + scheibe + "/" + durchgang + "/unterschriften").contentType(MediaType.APPLICATION_JSON)
                .content("{\"unterschriften\":[" + s + "]}")).andExpect(status().isOk());
    }

    private String speichern(int scheibe, int distanz, String eintraege) {
        return "{\"distanz\":" + distanz + ",\"geraet\":\"Tablet 1\",\"eintraege\":[" + eintraege + "]}";
    }

    @Test
    void erfasstPrueftKorrigiertMitProtokollUndZeigtStand() throws Exception {
        mvc.perform(get(basis + "/eingabe"))
                .andExpect(jsonPath("$.zaehler1").value("10er"))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben.length()").value(2))
                .andExpect(jsonPath("$.durchgaenge[0].scheiben[0].status").value("LEER"));
        mvc.perform(get(basis + "/eingabe/1/1"))
                .andExpect(jsonPath("$.schuetzen.length()").value(2))
                .andExpect(jsonPath("$.schuetzen[0].distanzen").value(2));
        // SpO 6.4.1.2.1: Schüler C schießt nur 30 Pfeile, also eine Distanz
        mvc.perform(get(basis + "/eingabe/1/2")).andExpect(jsonPath("$.schuetzen[0].distanzen").value(1));

        // unplausibel: 12 Zehner, aber nur 100 Ringe. Nichts wird gespeichert.
        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(speichern(1, 1,
                        "{\"teilnehmerId\":" + a + ",\"ringe\":280,\"zaehler1\":10,\"zaehler2\":8}," +
                        "{\"teilnehmerId\":" + b + ",\"ringe\":100,\"zaehler1\":12,\"zaehler2\":0}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Bert B: Mit diesen 10er/9er sind mindestens 120 Ringe nötig.")));

        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(speichern(1, 1,
                        "{\"teilnehmerId\":" + a + ",\"ringe\":280,\"zaehler1\":14,\"zaehler2\":12}," +
                        "{\"teilnehmerId\":" + b + ",\"ringe\":250,\"zaehler1\":5,\"zaehler2\":15}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].ringe").value(280))
                .andExpect(jsonPath("$.naechsteScheibe").value(2));
        mvc.perform(get(basis + "/eingabe")).andExpect(jsonPath("$.durchgaenge[0].scheiben[0].status").value("TEIL"));

        // zweites Gerät mit veraltetem Stand (ohne Version) wird abgewiesen
        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(speichern(1, 1,
                        "{\"teilnehmerId\":" + a + ",\"ringe\":281,\"zaehler1\":10,\"zaehler2\":8}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("anderes Gerät")));

        // Korrektur mit aktueller Version
        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(speichern(1, 1,
                        "{\"teilnehmerId\":" + a + ",\"ringe\":282,\"zaehler1\":15,\"zaehler2\":12,\"version\":0}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].ringe").value(282));

        // zweite Distanz und Schüler C
        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(speichern(1, 2,
                "{\"teilnehmerId\":" + a + ",\"ringe\":285,\"zaehler1\":17,\"zaehler2\":11}," +
                        "{\"teilnehmerId\":" + b + ",\"ringe\":250,\"zaehler1\":2,\"zaehler2\":10}"))).andExpect(status().isOk());
        mvc.perform(put(basis + "/eingabe/1/2").contentType(MediaType.APPLICATION_JSON).content(speichern(2, 2,
                        "{\"teilnehmerId\":" + kind + ",\"ringe\":200,\"zaehler1\":1,\"zaehler2\":2}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("keinen 2. Durchgang")));
        mvc.perform(put(basis + "/eingabe/1/2").contentType(MediaType.APPLICATION_JSON).content(speichern(2, 1,
                "{\"teilnehmerId\":" + kind + ",\"ringe\":200,\"zaehler1\":1,\"zaehler2\":2}"))).andExpect(status().isOk());

        mvc.perform(get(basis + "/eingabe")).andExpect(jsonPath("$.durchgaenge[0].fertig").value(2));
        // Summen am Laptop gelten als erfasster Zettel. Grün erst mit beiden Unterschriften (07 D1)
        mvc.perform(get(basis + "/ablauf")).andExpect(jsonPath("$.stationen[4].ampel").value("GELB"));
        unterschreiben(1, 1, a, b);
        unterschreiben(1, 2, a, b);
        mvc.perform(put(basis + "/zettel/1/2/1/unterschriften").contentType(MediaType.APPLICATION_JSON).content(
                "{\"unterschriften\":[{\"teilnehmerId\":" + kind + ",\"schuetze\":true,\"schreiber\":true}]}")).andExpect(status().isOk());
        mvc.perform(get(basis + "/ablauf")).andExpect(jsonPath("$.stationen[4].ampel").value("GRUEN"));
        mvc.perform(get(basis + "/monitor"))
                .andExpect(jsonPath("$.erfasst").value(5))
                .andExpect(jsonPath("$.gesamt").value(5))
                .andExpect(jsonPath("$.klassen[0].zeilen[0].name").value("Anton A"))
                .andExpect(jsonPath("$.klassen[0].zeilen[0].ringe").value(567))
                .andExpect(jsonPath("$.klassen[0].zeilen[0].platz").value(1));

        mvc.perform(delete(basis + "/eingabe/1")).andExpect(jsonPath("$.geloescht").value(5));
        mvc.perform(get(basis + "/ablauf")).andExpect(jsonPath("$.stationen[4].ampel").value("GRAU"));
    }

    /** Elektronische Erfassung: jeder Pfeil wird eingegeben, Summen und Zähler rechnet das Programm. */
    @Test
    void pfeilFuerPfeil() throws Exception {
        // nach der ersten Passe: Zwischenstand, Distanz noch nicht fertig
        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + a + ",\"pfeile\":[\"10\",\"9\",\"m\"]}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].ringe").value(19))
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].zaehler1").value(1))
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].zaehler2").value(1))
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].pfeile[2]").value("M"));
        mvc.perform(get(basis + "/eingabe")).andExpect(jsonPath("$.durchgaenge[0].scheiben[0].status").value("TEIL"))
                .andExpect(jsonPath("$.pfeileProPasse").value(3))
                .andExpect(jsonPath("$.pfeilwerte[0]").value("10"));
        mvc.perform(get(basis + "/monitor")).andExpect(jsonPath("$.klassen[0].zeilen[0].ringe").value(19))
                .andExpect(jsonPath("$.klassen[0].zeilen[0].vollstaendig").value(false));

        // alle 30 Pfeile: Distanz fertig, Ergänzen wird nicht als Korrektur gezählt
        StringBuilder dreissig = new StringBuilder("\"10\",\"9\",\"M\"");
        for (int i = 3; i < 30; i++) dreissig.append(",\"9\"");
        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + a + ",\"pfeile\":[" + dreissig + "],\"version\":0}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].ringe").value(19 + 27 * 9))
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].zaehler2").value(28));

        // ungültiger Wert und zu viele Pfeile
        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"distanz\":2,\"eintraege\":[{\"teilnehmerId\":" + a + ",\"pfeile\":[\"X\"]}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Eine X gibt es auf der Auflage 40er nicht")));
    }

    /** Auch bei elektronischer Erfassung wird der Zettel am Laptop erfasst und verglichen. */
    @Test
    void zettelkontrolle() throws Exception {
        StringBuilder a30 = new StringBuilder("\"10\"");
        StringBuilder b30 = new StringBuilder("\"9\"");
        for (int i = 1; i < 30; i++) { a30.append(",\"9\""); b30.append(",\"8\""); }
        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(
                "{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + a + ",\"pfeile\":[" + a30 + "]},"
                        + "{\"teilnehmerId\":" + b + ",\"pfeile\":[" + b30 + "]}]}")).andExpect(status().isOk());
        // Alle Blätter kommen aus dem Scheibenplan, auch die ohne Tablet-Eingabe (09 K4). Scheibe 1 steht vorne.
        mvc.perform(get(basis + "/zettel"))
                .andExpect(jsonPath("$.blaetter.length()").value(3))
                .andExpect(jsonPath("$.blaetter[0].scheibe").value(1))
                .andExpect(jsonPath("$.blaetter[0].status").value("OFFEN"))
                .andExpect(jsonPath("$.offen").value(3));
        mvc.perform(get(basis + "/ablauf")).andExpect(jsonPath("$.stationen[4].ampel").value("GELB"));
        // Vor dem Erfassen sieht das Büro die Tablet-Werte nicht
        mvc.perform(get(basis + "/zettel/1/1/1")).andExpect(jsonPath("$.zeilen[0].tablet").isEmpty());

        // Anton stimmt (271, 1, 29) und ist unterschrieben. Bei Bert steht 240 statt 241, Unterschriften fehlen.
        mvc.perform(put(basis + "/zettel/1/1/1").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"eintraege\":[{\"teilnehmerId\":" + a + ",\"ringe\":271,\"zaehler1\":1,\"zaehler2\":29,"
                                + "\"unterschriftSchuetze\":true,\"unterschriftSchreiber\":true},"
                                + "{\"teilnehmerId\":" + b + ",\"ringe\":240,\"zaehler1\":0,\"zaehler2\":1}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zeilen[0].gleich").value(true))
                .andExpect(jsonPath("$.zeilen[0].status").value("AMTLICH"))
                .andExpect(jsonPath("$.zeilen[1].gleich").value(false))
                .andExpect(jsonPath("$.zeilen[1].tablet.ringe").value(241))
                .andExpect(jsonPath("$.zeilen[1].status").value("ZETTEL_ERFASST"))
                .andExpect(jsonPath("$.zeilen[1].meldung").value("Zettel zur Unterschrift zurückgeben."));
        // 07 D1: Bei Abweichung gilt immer der Zettel, ohne Wahl
        mvc.perform(get(basis + "/eingabe/1/1")).andExpect(jsonPath("$.schuetzen[1].ergebnisse[0].ringe").value(240));
        mvc.perform(get(basis + "/zettel"))
                .andExpect(jsonPath("$.blaetter[0].status").value("UNTERSCHRIFT"))
                .andExpect(jsonPath("$.abweichungen").value(1));
        mvc.perform(get(basis + "/ablauf")).andExpect(jsonPath("$.stationen[4].ampel").value("GELB"));
        // „Tablet gilt“ gibt es über die API nicht mehr
        mvc.perform(post(basis + "/zettel/entscheiden").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"teilnehmerId\":" + b + ",\"durchgang\":1,\"gilt\":\"TABLET\"}"))
                .andExpect(status().is4xxClientError());

        // Das Büro hat falsch abgetippt: Zettel neu erfassen, dann gilt wieder der richtige Wert
        mvc.perform(post(basis + "/zettel/neu-erfassen").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"teilnehmerId\":" + b + ",\"durchgang\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zeilen[1].zettel").isEmpty())
                .andExpect(jsonPath("$.zeilen[1].status").value("VORLAEUFIG"));
        mvc.perform(put(basis + "/zettel/1/1/1").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"eintraege\":[{\"teilnehmerId\":" + b + ",\"ringe\":241,\"zaehler1\":0,\"zaehler2\":1,"
                                + "\"unterschriftSchuetze\":true,\"unterschriftSchreiber\":true}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zeilen[1].status").value("AMTLICH"));
        mvc.perform(get(basis + "/eingabe/1/1")).andExpect(jsonPath("$.schuetzen[1].ergebnisse[0].ringe").value(241));
        mvc.perform(get(basis + "/zettel")).andExpect(jsonPath("$.blaetter[0].status").value("AMTLICH"));
    }

    @Test
    void zettelGiltUeberschreibtDasTablet() throws Exception {
        StringBuilder a30 = new StringBuilder("\"9\"");
        for (int i = 1; i < 30; i++) a30.append(",\"9\"");
        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(
                "{\"distanz\":1,\"eintraege\":[{\"teilnehmerId\":" + a + ",\"pfeile\":[" + a30 + "]}]}")).andExpect(status().isOk());
        mvc.perform(put(basis + "/zettel/1/1/1").contentType(MediaType.APPLICATION_JSON).content(
                "{\"eintraege\":[{\"teilnehmerId\":" + a + ",\"ringe\":271,\"zaehler1\":1,\"zaehler2\":29}]}")).andExpect(status().isOk());
        // Der Zettel gilt sofort, ohne Entscheidung (07 D1)
        mvc.perform(get(basis + "/eingabe/1/1"))
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].ringe").value(271))
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].pfeile").isEmpty());
        // Ohne Tablet-Eingabe legt der Zettel das Ergebnis an, ohne Vergleich (09 K4)
        mvc.perform(put(basis + "/zettel/1/1/1").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"eintraege\":[{\"teilnehmerId\":" + b + ",\"ringe\":250,\"zaehler1\":2,\"zaehler2\":10}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zeilen[1].ohneTablet").value(true))
                .andExpect(jsonPath("$.zeilen[1].status").value("ZETTEL_ERFASST"));
        mvc.perform(get(basis + "/eingabe/1/1")).andExpect(jsonPath("$.schuetzen[1].ergebnisse[0].ringe").value(250));
    }

    @Test
    void nurRingeOhneZaehler() throws Exception {
        mvc.perform(put(basis + "/eingabe/1/1").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"distanz\":1,\"nurRinge\":true,\"eintraege\":[{\"teilnehmerId\":" + a + ",\"ringe\":290}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schuetzen[0].ergebnisse[0].zaehler1").value(0));
    }
}
