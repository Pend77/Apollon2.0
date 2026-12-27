package de.apollon.server.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfReader;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Logos und Wappen (14 M13): am Inhalt geprüft, verkleinert, in W1 gewählt, in PDF und Monitor gezeigt. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:logo;DB_CLOSE_DELAY=-1",
        "apollon.datenverzeichnis=target/testdaten/logo"})
@AutoConfigureMockMvc
class LogoTest {

    @Autowired
    MockMvc mvc;

    private static byte[] bild(String format, int breite, int hoehe, int typ) throws Exception {
        BufferedImage b = new BufferedImage(breite, hoehe, typ);
        b.setRGB(0, 0, Color.RED.getRGB());
        ByteArrayOutputStream aus = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(b, format, aus));
        return aus.toByteArray();
    }

    private ResultActions hochladen(byte[] datei, String dateiname, String name) throws Exception {
        return mvc.perform(multipart("/api/logos").file(new MockMultipartFile("datei", dateiname, "image/png", datei))
                .param("name", name).param("art", "VEREIN"));
    }

    private long logo(String name) throws Exception {
        String a = hochladen(bild("png", 300, 200, BufferedImage.TYPE_INT_ARGB), "x.png", name).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(a, "$.id")).longValue();
    }

    private String anlage(Long logo) {
        return "{\"name\":\"Logotest\",\"typ\":\"HALLE\",\"datum\":\"2027-01-16\",\"distanzen\":1,\"logo\":" + logo
                + ",\"klassen\":[{\"bogenart\":\"RECURVE\",\"altersklasse\":\"HERREN\",\"geschlecht\":\"MAENNLICH\"}]}";
    }

    @Test
    void grossesBildWirdVerkleinertUndDurchsichtigesBleibtDurchsichtig() throws Exception {
        // Der Dateiname lügt, es zählt der Inhalt
        String a = hochladen(bild("png", 2400, 1200, BufferedImage.TYPE_INT_ARGB), "wappen.jpg", "Groß").andExpect(status().isOk())
                .andExpect(jsonPath("$.breite").value(600)).andExpect(jsonPath("$.hoehe").value(300))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        byte[] bild = mvc.perform(get("/api/logos/" + JsonPath.read(a, "$.id") + "/bild")).andExpect(content().contentType("image/png"))
                .andReturn().getResponse().getContentAsByteArray();
        BufferedImage b = ImageIO.read(new ByteArrayInputStream(bild));
        assertEquals(600, b.getWidth());
        assertEquals(0, b.getRGB(599, 299) >>> 24, "unten rechts durchsichtig");
        hochladen(bild("jpeg", 100, 50, BufferedImage.TYPE_INT_RGB), "klein.jpg", "Klein").andExpect(status().isOk())
                .andExpect(jsonPath("$.breite").value(100));
    }

    /** Was hinter dem Bild hängt oder als Text darin steht, z. B. der Ort eines Fotos, wird nicht gespeichert. */
    @Test
    void nurDasBildWirdGespeichert() throws Exception {
        ByteArrayOutputStream mitAnhang = new ByteArrayOutputStream();
        mitAnhang.write(bild("png", 20, 20, BufferedImage.TYPE_INT_ARGB));
        mitAnhang.write("<script>GEHEIM</script>".getBytes(StandardCharsets.US_ASCII));
        String a = hochladen(mitAnhang.toByteArray(), "x.png", "Anhang").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        byte[] bild = mvc.perform(get("/api/logos/" + JsonPath.read(a, "$.id") + "/bild")).andReturn().getResponse().getContentAsByteArray();
        assertFalse(new String(bild, StandardCharsets.ISO_8859_1).contains("GEHEIM"));
    }

    @Test
    void anderesAlsPngUndJpegWirdAbgelehnt() throws Exception {
        hochladen("<svg xmlns='http://www.w3.org/2000/svg'><script/></svg>".getBytes(StandardCharsets.UTF_8), "x.png", "SVG")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("SVG")));
        hochladen("GIF89a....".getBytes(StandardCharsets.UTF_8), "x.png", "GIF")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("kein PNG")));
        byte[] kaputt = java.util.Arrays.copyOf(bild("png", 200, 200, BufferedImage.TYPE_INT_ARGB), 40);
        hochladen(kaputt, "x.png", "Kaputt").andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("lässt sich nicht lesen")));
        // Kopf eines PNG, das 40000 mal 40000 Punkte behauptet: abgelehnt, bevor Speicher belegt wird
        byte[] riesig = bild("png", 1, 1, BufferedImage.TYPE_INT_ARGB);
        java.nio.ByteBuffer.wrap(riesig).putInt(16, 40000).putInt(20, 40000);
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(riesig, 12, 17);
        java.nio.ByteBuffer.wrap(riesig).putInt(29, (int) crc.getValue());
        hochladen(riesig, "x.png", "Riesig").andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("zu viele Bildpunkte")));
        mvc.perform(get("/api/logos")).andExpect(jsonPath("$[?(@.name in ['SVG','GIF','Kaputt','Riesig'])]").isEmpty());
    }

    @Test
    void namenSindEindeutigUndAenderbar() throws Exception {
        long id = logo("BSC Eins");
        hochladen(bild("png", 5, 5, BufferedImage.TYPE_INT_ARGB), "x.png", "bsc eins").andExpect(status().isBadRequest());
        mvc.perform(put("/api/logos/" + id).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"BSC Eins\",\"art\":\"KREIS\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/logos")).andExpect(jsonPath("$[?(@.id == " + id + ")].artText", hasItem("Kreis")));
    }

    @Test
    void turnierZeigtSeinLogoAuchImWlanUndImPdf() throws Exception {
        long id = logo("BSC Zwei");
        TestTurnier t = TestTurnier.mit(mvc, anlage(id), "Vorname;Nachname;Verein;Bogen;Geschlecht;Geburtsdatum\nAnton;A;BSC;R;m;01.01.1980\n");
        long turnier = Long.parseLong(t.basis.substring(t.basis.lastIndexOf('/') + 1));
        var tablet = (org.springframework.test.web.servlet.request.RequestPostProcessor) r -> {
            r.setRemoteAddr("192.168.178.44");
            return r;
        };
        mvc.perform(get(t.basis + "/logo").with(tablet)).andExpect(status().isOk()).andExpect(content().contentType("image/png"));
        mvc.perform(get("/api/logos").with(tablet)).andExpect(status().isForbidden());
        assertTrue(hatBild(t.basis + "/pdf/ERGEBNISLISTE"));
        mvc.perform(get("/api/logos")).andExpect(jsonPath("$[?(@.id == " + id + ")].turniere", hasItem(1)));

        // Das nächste Turnier und die eigene Vorlage übernehmen es, die Datei für andere Vereine nicht
        mvc.perform(get("/api/vorlagen/vorbelegung?quelle=turnier:" + turnier)).andExpect(jsonPath("$.logo").value((int) id));
        String quelle = JsonPath.read(mvc.perform(post("/api/vorlagen").contentType(MediaType.APPLICATION_JSON)
                .content("{\"turnier\":" + turnier + ",\"name\":\"Mit Logo\"}")).andReturn().getResponse().getContentAsString(), "$.quelle");
        mvc.perform(get("/api/vorlagen/vorbelegung?quelle=" + quelle)).andExpect(jsonPath("$.logo").value((int) id));
        String datei = mvc.perform(get("/api/vorlagen/" + quelle.substring(8) + "/datei")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNull(JsonPath.read(datei, "$.logo"));

        // Ohne Logo zeigt das Turnier nichts mehr, die Vorlage verweist nicht ins Leere
        mvc.perform(delete("/api/logos/" + id)).andExpect(status().isNoContent());
        mvc.perform(get(t.basis + "/logo")).andExpect(status().isNoContent());
        mvc.perform(get("/api/vorlagen/vorbelegung?quelle=" + quelle)).andExpect(jsonPath("$.logo").isEmpty());
        assertFalse(hatBild(t.basis + "/pdf/ERGEBNISLISTE"));
    }

    private boolean hatBild(String pfad) throws Exception {
        byte[] pdf = mvc.perform(get(pfad)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        PdfReader r = new PdfReader(pdf);
        var res = r.getPageN(1).getAsDict(PdfName.RESOURCES);
        assertNotNull(res);
        var x = res.getAsDict(PdfName.XOBJECT);
        return x != null && x.size() > 0;
    }

    @Test
    void unbekanntesLogoWirdAbgelehnt() throws Exception {
        mvc.perform(post("/api/wizard/turnier").contentType(MediaType.APPLICATION_JSON).content(anlage(99999L)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("Dieses Logo gibt es nicht mehr."));
    }
}
