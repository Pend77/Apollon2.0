package de.apollon.server.altdaten;

import com.healthmarketscience.jackcess.Database;
import com.healthmarketscience.jackcess.DatabaseBuilder;
import com.healthmarketscience.jackcess.Row;
import de.apollon.domain.altdaten.Altbestand;
import de.apollon.domain.altdaten.Altzeile;
import de.apollon.server.datei.Tabellendatei;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Liest Dateien des alten Apollon in einen {@link Altbestand} (14 M15): die Datenbank ({@code .mdb}), das Archiv
 * ({@code Ergebnisse.xml}, {@code Turnierdaten.xml}) und die Namenstabelle ({@code Namen_v10_1.xlsx}).
 * <p>
 * Gelesen wird immer nur, was in {@link Altbestand#TABELLEN} steht. Verknüpfte Tabellen zeigen auf andere Rechner und
 * werden nie verfolgt. Für das Archiv lag beim Bau kein Muster vor. Angenommen ist das Format, in dem Access Tabellen als
 * XML ausgibt: ein Wurzelelement, darunter je Zeile ein Element mit dem Namen der Tabelle.
 */
final class AltLeser {

    private AltLeser() {
    }

    /** @param pfad die eigene Kopie, nie das Original */
    static void lies(Path pfad, String dateiname, Altbestand ziel) throws IOException {
        byte[] anfang;
        try (InputStream in = Files.newInputStream(pfad)) {
            anfang = in.readNBytes(32);
        }
        String kopf = new String(anfang, StandardCharsets.ISO_8859_1);
        if (kopf.contains("Standard Jet DB") || kopf.contains("Standard ACE DB")) mdb(pfad, dateiname, ziel);
        else if (dateiname.toLowerCase(Locale.ROOT).endsWith(".xml")) xml(pfad, dateiname, ziel);
        else if (kopf.startsWith("PK") || (anfang.length > 1 && (anfang[0] & 0xFF) == 0xD0 && (anfang[1] & 0xFF) == 0xCF)) namen(pfad, dateiname, ziel);
        else throw new IllegalArgumentException("„" + dateiname + "“ ist keine Datei des alten Apollon. Möglich sind die Datenbank (.mdb) und die Dateien aus dem Ordner Archivfiles (.xml und .xlsx).");
    }

    private static void mdb(Path pfad, String dateiname, Altbestand ziel) {
        boolean gefunden = false;
        try (Database db = new DatabaseBuilder(pfad.toFile()).setReadOnly(true).open()) {
            // Doppelte Sicherung: Selbst wenn eine Tabelle doch verknüpft ist, wird keine andere Datei geöffnet
            db.setLinkResolver((quelle, name) -> {
                throw new IOException("Verknüpfte Tabellen werden nicht gelesen.");
            });
            for (String name : db.getTableNames()) {
                String tabelle = Altbestand.bekannt(name);
                if (tabelle == null || db.getTableMetaData(name).isLinked()) continue;
                List<Altzeile> zeilen = new ArrayList<>();
                for (Row r : db.getTable(name)) {
                    Map<String, String> w = new HashMap<>();
                    r.forEach((k, v) -> w.put(k, v == null ? null : v.toString()));
                    zeilen.add(new Altzeile(w));
                }
                ziel.ergaenze(tabelle, zeilen);
                gefunden = true;
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("„" + dateiname + "“ lässt sich nicht lesen. Ist die Datei vollständig kopiert und nicht mit einem Kennwort geschützt?", e);
        }
        if (!gefunden) throw new IllegalArgumentException("„" + dateiname + "“ ist eine Access-Datei, aber nicht vom alten Apollon.");
    }

    private static final Pattern ZEICHEN = Pattern.compile("_x([0-9A-Fa-f]{4})_");

    /** Access schreibt „Start_Nr 00“ als Start_Nr_x0020_00. */
    static String klartext(String element) {
        Matcher m = ZEICHEN.matcher(element);
        StringBuilder sb = new StringBuilder();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(m.group(1), 16))));
        return m.appendTail(sb).toString();
    }

    private static void xml(Path pfad, String dateiname, Altbestand ziel) throws IOException {
        XMLInputFactory f = XMLInputFactory.newFactory();
        // Die Datei kommt von außen: keine DTD und keine Verweise auf andere Dateien
        f.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        f.setProperty(XMLInputFactory.IS_COALESCING, true);
        Map<String, List<Altzeile>> gelesen = new HashMap<>();
        TreeSet<String> andere = new TreeSet<>();
        try (InputStream in = Files.newInputStream(pfad)) {
            XMLStreamReader r = f.createXMLStreamReader(in);
            int tiefe = 0;
            String tabelle = null;
            Map<String, String> zeile = new HashMap<>();
            String spalte = null;
            StringBuilder text = new StringBuilder();
            while (r.hasNext()) {
                switch (r.next()) {
                    case XMLStreamConstants.START_ELEMENT -> {
                        tiefe++;
                        if (tiefe == 2) {
                            tabelle = Altbestand.bekannt(klartext(r.getLocalName()));
                            if (tabelle == null) andere.add(klartext(r.getLocalName()));
                            zeile = new HashMap<>();
                        } else if (tiefe == 3) {
                            spalte = klartext(r.getLocalName());
                            text.setLength(0);
                        }
                    }
                    case XMLStreamConstants.CHARACTERS -> {
                        if (tiefe == 3) text.append(r.getText());
                    }
                    case XMLStreamConstants.END_ELEMENT -> {
                        if (tiefe == 3) zeile.put(spalte, text.toString());
                        if (tiefe == 2 && tabelle != null) gelesen.computeIfAbsent(tabelle, t -> new ArrayList<>()).add(new Altzeile(zeile));
                        tiefe--;
                    }
                    default -> {
                    }
                }
            }
        } catch (XMLStreamException e) {
            throw new IllegalArgumentException("„" + dateiname + "“ lässt sich nicht lesen. Die Datei ist beschädigt oder keine XML-Datei.", e);
        }
        if (gelesen.isEmpty()) {
            throw new IllegalArgumentException("In „" + dateiname + "“ steht keine Tabelle, die Apollon kennt."
                    + (andere.isEmpty() ? "" : " Gefunden: " + String.join(", ", andere.stream().limit(10).toList()) + "."));
        }
        gelesen.forEach(ziel::ergaenze);
    }

    private static void namen(Path pfad, String dateiname, Altbestand ziel) throws IOException {
        List<List<String>> t = Tabellendatei.lies(Files.readAllBytes(pfad), dateiname);
        int kopf = 0;
        while (kopf < t.size() && t.get(kopf).stream().noneMatch("NameT"::equalsIgnoreCase)) kopf++;
        if (kopf == t.size()) {
            throw new IllegalArgumentException("„" + dateiname + "“ ist nicht die Namenstabelle des alten Apollon, die Spalte NameT fehlt. Andere Listen liest Station 2 „Teilnehmer“ ein.");
        }
        List<Altzeile> zeilen = new ArrayList<>();
        for (List<String> w : t.subList(kopf + 1, t.size())) {
            Map<String, String> z = new HashMap<>();
            for (int i = 0; i < Math.min(w.size(), t.get(kopf).size()); i++) z.put(t.get(kopf).get(i), w.get(i));
            zeilen.add(new Altzeile(z));
        }
        ziel.ergaenze("NamenTabelle", zeilen);
    }
}
