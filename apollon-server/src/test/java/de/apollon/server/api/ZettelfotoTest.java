package de.apollon.server.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 13 B9: Foto des Papierzettels. Tablets laden nur hoch, ansehen und löschen darf der Laptop. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:zettelfoto;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/zettelfoto"})
@AutoConfigureMockMvc
class ZettelfotoTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    private static final RequestPostProcessor TABLET = r -> {
        r.setRemoteAddr("192.168.178.55");
        return r;
    };

    private static MockMultipartFile foto(int breite, int hoehe) throws Exception {
        ByteArrayOutputStream aus = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(breite, hoehe, BufferedImage.TYPE_INT_RGB), "jpg", aus);
        return new MockMultipartFile("datei", "zettel.jpg", "image/jpeg", aus.toByteArray());
    }

    private TestTurnier turnier(String name) throws Exception {
        TestTurnier t = TestTurnier.mit(mvc, """
                {"name":"%s","typ":"HALLE","datum":"2027-01-16","distanzen":2,
                 "klassen":[{"bogenart":"RECURVE","altersklasse":"HERREN","geschlecht":"MAENNLICH"}]}
                """.formatted(name), """
                Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum
                %1$s1;Foto;BSC;R;m;01.01.1980
                %1$s2;Foto;BSC;R;m;01.01.1980
                """.formatted(name));
        return t;
    }

    private int scheibe(TestTurnier t, String vorname) {
        return jdbc.queryForObject("SELECT scheibe FROM teilnehmer WHERE id = ?", Integer.class, t.ids.get(vorname));
    }

    @Test
    void tabletLaedtHochUndDerLaptopSieht() throws Exception {
        TestTurnier t = turnier("Eins");
        String basis = t.basis + "/zettelfoto";
        int s = scheibe(t, "Eins1");
        mvc.perform(multipart(basis + "/1/" + s + "/2").file(foto(3000, 2000)).with(TABLET))
                .andExpect(status().isOk()).andExpect(jsonPath("$.anzahl").value(1));
        // Ansehen und löschen darf das Tablet nicht
        mvc.perform(get(basis).with(TABLET)).andExpect(status().isForbidden());
        mvc.perform(get(basis))
                .andExpect(jsonPath("$[*].scheibe", contains(s))).andExpect(jsonPath("$[0].distanz").value(2))
                .andExpect(jsonPath("$[0].geraet").value("Tablet"));
        int id = com.jayway.jsonpath.JsonPath.read(t.json(basis), "$[0].id");
        mvc.perform(get(basis + "/" + id + "/bild").with(TABLET)).andExpect(status().isForbidden());
        mvc.perform(delete(basis + "/" + id).with(TABLET)).andExpect(status().isForbidden());
        BufferedImage b = ImageIO.read(new ByteArrayInputStream(mvc.perform(get(basis + "/" + id + "/bild")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray()));
        assertEquals(1600, b.getWidth());
        // Kein Weg an das Foto über ein anderes Turnier
        mvc.perform(get("/api/turnier/99999/zettelfoto/" + id + "/bild")).andExpect(status().isNotFound());
        mvc.perform(delete(basis + "/" + id)).andExpect(status().isNoContent());
        mvc.perform(get(basis)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void falscheFotosWerdenAbgelehnt() throws Exception {
        TestTurnier t = turnier("Zwei");
        String basis = t.basis + "/zettelfoto/1/";
        int s = scheibe(t, "Zwei1");
        mvc.perform(multipart(basis + "99/1").file(foto(50, 50))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("schießt niemand")));
        mvc.perform(multipart(basis + s + "/3").file(foto(50, 50))).andExpect(status().isBadRequest());
        mvc.perform(multipart(basis + s + "/1").file(new MockMultipartFile("datei", "x.jpg", "image/jpeg", "<html>".getBytes())))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(containsString("Foto")));
        for (int i = 0; i < 6; i++) mvc.perform(multipart(basis + s + "/1").file(foto(50, 50))).andExpect(status().isOk());
        mvc.perform(multipart(basis + s + "/1").file(foto(50, 50))).andExpect(status().isBadRequest());
    }

    /** Auf dem Foto steht der Name. Wird der Schütze oder das Turnier gelöscht, geht es mit (04 Nr. 67). */
    @Test
    void fotoGehtMitDemSchuetzenUndDemTurnier() throws Exception {
        TestTurnier t = turnier("Drei");
        int s = scheibe(t, "Drei1");
        mvc.perform(multipart(t.basis + "/zettelfoto/1/" + s + "/1").file(foto(50, 50))).andExpect(status().isOk());
        for (String n : new String[]{"Drei1", "Drei2"}) for (int d = 1; d <= 2; d++) t.ergebnis(n, d, 270, 5, 20);
        mvc.perform(post(t.basis + "/abschliessen")).andExpect(status().isOk());
        mvc.perform(multipart(t.basis + "/zettelfoto/1/" + s + "/1").file(foto(50, 50))).andExpect(status().isBadRequest());
        long schuetze = jdbc.queryForObject("SELECT schuetze_id FROM teilnehmer WHERE id = ?", Long.class, t.ids.get("Drei1"));
        mvc.perform(get("/api/stammpflege/schuetzen/" + schuetze + "/loeschen")).andExpect(jsonPath("$.zettelfotos").value(1));
        mvc.perform(delete("/api/stammpflege/schuetzen/" + schuetze)).andExpect(status().is2xxSuccessful());
        mvc.perform(get(t.basis + "/zettelfoto")).andExpect(jsonPath("$.length()").value(0));

        TestTurnier v = turnier("Vier");
        mvc.perform(multipart(v.basis + "/zettelfoto/1/" + scheibe(v, "Vier1") + "/1").file(foto(50, 50))).andExpect(status().isOk());
        for (String n : new String[]{"Vier1", "Vier2"}) for (int d = 1; d <= 2; d++) v.ergebnis(n, d, 270, 5, 20);
        mvc.perform(post(v.basis + "/abschliessen")).andExpect(status().isOk());
        mvc.perform(delete(v.basis)).andExpect(status().isOk());
        long id = Long.parseLong(v.basis.substring(v.basis.lastIndexOf('/') + 1));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM zettelfoto WHERE turnier_id = ?", Integer.class, id));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM zettelfoto_person WHERE foto_id NOT IN (SELECT id FROM zettelfoto)", Integer.class));
    }
}
