package de.apollon.server.ki;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * „Andere“: Anbieter mit einer Schnittstelle wie OpenAI Chat Completions unter eigener Adresse (11 L5 Punkt 7 und 8),
 * zum Beispiel Mistral oder ein Modell auf diesem Rechner (Ollama, LM Studio). Quelle für die Form der Anfrage:
 * developers.openai.com/api/reference/chat (POST /chat/completions, {@code response_format} mit {@code json_schema},
 * gelesen am 26.12.2026). Die Adresse trägt den Pfad mit, zum Beispiel {@code http://localhost:11434/v1}.
 * <p>
 * PDF liest Apollon vorher mit OpenPDF aus und schickt nur den Text, weil diese Schnittstellen PDF meist nicht
 * annehmen. Ein Scan ohne Text geht nicht. Fotos gehen als {@code image_url}, das kann nicht jedes Modell.
 * Lehnt der Anbieter {@code response_format} ab, fragt Apollon ein zweites Mal mit dem Schema im Text, die Prüfung
 * übernimmt dann allein {@link Schemapruefung}. Ein Schlüssel ist freiwillig.
 */
class AndereAnbieter implements KiAnbieter {

    /** Text, wenn ein PDF keinen Text enthält (L5 Punkt 8). */
    static final String SCAN = "In der PDF-Datei steht kein lesbarer Text, sie ist wohl eingescannt. Bitte als Foto einlesen oder von Hand eingeben.";

    private final ObjectMapper json;
    private final OpenAiAnbieter openai;

    AndereAnbieter(ObjectMapper json) {
        this.json = json;
        this.openai = new OpenAiAnbieter(json);
    }

    @Override
    public Anbieter art() {
        return Anbieter.ANDERE;
    }

    @Override
    public HttpRequest.Builder lesen(Zugang z, Dokument d, Zielschema ziel) {
        return anfrage(z, d, ziel, true);
    }

    /** Zweiter Versuch ohne {@code response_format}, das Schema steht dann im Text. */
    @Override
    public HttpRequest.Builder ohneStruktur(Zugang z, Dokument d, Zielschema ziel) {
        return anfrage(z, d, ziel, false);
    }

    /** Abgelehnt wird meist mit 400 oder 422 und einer Meldung, die das Format nennt. */
    @Override
    public boolean strukturAbgelehnt(int code, Fehlerangaben f) {
        String n = f.klein();
        return (code == 400 || code == 422) && (n.contains("response_format") || n.contains("json_schema") || n.contains("schema"));
    }

    private HttpRequest.Builder anfrage(Zugang z, Dokument d, Zielschema ziel, boolean mitStruktur) {
        return anmelden(HttpRequest.newBuilder(URI.create(z.adresse() + "/chat/completions"))
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(koerper(z.modell(), alsText(d), ziel, mitStruktur), StandardCharsets.UTF_8)), z);
    }

    /** PDF wird zu Text (L5 Punkt 8). Ohne Text ein Hinweis, nichts geht hinaus. */
    static Dokument alsText(Dokument d) {
        if (d.art() != Dokument.Art.PDF) return d;
        StringBuilder text = new StringBuilder();
        try {
            PdfReader reader = new PdfReader(d.daten());
            try {
                PdfTextExtractor extractor = new PdfTextExtractor(reader);
                for (int i = 1; i <= reader.getNumberOfPages(); i++) {
                    if (i > 1) text.append("\n\n");
                    text.append(extractor.getTextFromPage(i));
                }
            } finally {
                reader.close();
            }
        } catch (IOException | RuntimeException ex) {
            throw new IllegalArgumentException("Die PDF-Datei lässt sich nicht lesen. Bitte als Foto einlesen oder von Hand eingeben.");
        }
        if (text.toString().isBlank()) throw new IllegalArgumentException(SCAN);
        return Dokument.text(text.toString(), d.name());
    }

    String koerper(String modell, Dokument dokument, Zielschema ziel, boolean mitStruktur) {
        ObjectNode a = json.createObjectNode();
        a.put("model", modell);
        ArrayNode nachrichten = a.putArray("messages");
        nachrichten.addObject().put("role", "system").put("content", SYSTEM);
        String anweisung = ziel.anweisung();
        if (!mitStruktur) {
            anweisung += "\n\nAntworte nur mit einem JSON-Objekt nach diesem JSON-Schema, ohne weiteren Text:\n" + ziel.schema();
        }
        ObjectNode nutzer = nachrichten.addObject().put("role", "user");
        if (dokument.art() == Dokument.Art.BILD) {
            ArrayNode teile = nutzer.putArray("content");
            teile.addObject().put("type", "image_url").putObject("image_url")
                    .put("url", "data:" + dokument.medienart() + ";base64," + Base64.getEncoder().encodeToString(dokument.daten()));
            teile.addObject().put("type", "text").put("text", anweisung);
        } else {
            // Text als einfache Zeichenkette, das nehmen alle diese Schnittstellen an
            nutzer.put("content", "<dokument>\n" + dokument.text() + "\n</dokument>\n\n" + anweisung);
        }
        if (mitStruktur) {
            ObjectNode format = a.putObject("response_format");
            format.put("type", "json_schema");
            ObjectNode js = format.putObject("json_schema");
            js.put("name", "apollon");
            js.put("strict", true);
            js.set("schema", Schemaform.streng(ziel.schema()));
        }
        try {
            return json.writeValueAsString(a);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static HttpRequest.Builder anmelden(HttpRequest.Builder b, Zugang z) {
        if (z.mitSchluessel()) b.header("authorization", "Bearer " + z.schluessel());
        return b;
    }

    /** {@code choices[0].message.content}. Steht das JSON in einem Codeblock, zählt nur das Objekt darin. */
    @Override
    public String ergebnis(JsonNode antwort) {
        JsonNode wahl = antwort.path("choices").path(0);
        JsonNode nachricht = wahl.path("message");
        String grund = wahl.path("finish_reason").asText("");
        if (nachricht.hasNonNull("refusal") && !nachricht.get("refusal").asText().isBlank() || grund.equals("content_filter")) {
            throw new KiFehler("Die KI wertet dieses Dokument nicht aus. Bitte von Hand eingeben.");
        }
        if (grund.equals("length")) {
            throw new KiFehler("Das Dokument ist zu lang für die KI. Bitte in Teilen einlesen oder von Hand eingeben.");
        }
        String text = nachricht.path("content").asText("");
        int von = text.indexOf('{');
        int bis = text.lastIndexOf('}');
        return von >= 0 && bis > von ? text.substring(von, bis + 1) : text;
    }

    @Override
    public HttpRequest.Builder erreichbar(Zugang z) {
        return HttpRequest.newBuilder(URI.create(z.adresse() + "/models")).GET();
    }

    @Override
    public HttpRequest.Builder modellliste(Zugang z) {
        return anmelden(HttpRequest.newBuilder(URI.create(z.adresse() + "/models")).GET(), z);
    }

    /** Nicht jeder dieser Anbieter kennt /models/{id}, deshalb die Liste. Ob das Modell darin steht, prüft der Dienst. */
    @Override
    public HttpRequest.Builder modell(Zugang z) {
        return modellliste(z);
    }

    @Override
    public boolean modellAusListe() {
        return true;
    }

    @Override
    public List<String> modelle(JsonNode liste) {
        List<String> m = new ArrayList<>();
        for (JsonNode e : liste.path("data")) if (e.hasNonNull("id")) m.add(e.get("id").asText());
        return m;
    }

    @Override
    public Fehlerangaben fehler(JsonNode antwort) {
        JsonNode f = antwort.path("error");
        if (f.isTextual()) return new Fehlerangaben(null, null, HttpKiDienst.ohneSchluessel(f.asText()));
        return openai.fehler(antwort);
    }

    @Override
    public KiFehlerart art(int code, Fehlerangaben f, Zugang z) {
        return openai.art(code, f, z);
    }

    /** Nur der Text geht hinaus, die Datei selbst darf so groß sein wie jede andere. */
    @Override
    public long hoechstensPdf() {
        return Dokument.HOECHSTENS;
    }

    @Override
    public long hoechstensBild() {
        return 20L * 1024 * 1024;
    }
}
