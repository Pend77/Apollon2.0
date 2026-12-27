package de.apollon.server;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vergleicht die Bibliotheken im fertigen apollon-neu.jar mit den Lizenzangaben. Kommt eine Bibliothek dazu, fällt eine weg
 * oder ändert sich eine Version, schlägt der Test fehl, bis lizenzen.md, lizenztexte und QUELLTEXTE.txt wieder passen.
 * Er braucht das gebaute JAR und läuft deshalb erst nach dem Packen (mvnw verify, eigener Lauf in der pom.xml).
 */
class MitgelieferteBibliothekenTest {

    private static final Path JAR = Path.of("target/apollon-neu.jar");
    private static final Path LISTE = Path.of("../apollon-web/public/anleitung/lizenzen.md");
    private static final Path TEXTE = Path.of("../installer/lizenztexte");
    private static final Path QUELLTEXTE = Path.of("../installer/vorlage/QUELLTEXTE.txt");

    /** Zeilen der Liste, die keine Java-Bibliothek sind. */
    private static final Set<String> KEINE_BIBLIOTHEK = Set.of("Angular, RxJS, tslib", "flag-icons", "Java");

    /** Woran installer/lizenzen-sammeln.ps1 einen Lizenztext erkennt, hier gleich halten. */
    private static final Pattern LIZENZNAME = Pattern.compile(
            "(licen[sc]e|notice|copying|copyright|authors)|(^|[^a-z])(l?gpl|mpl|epl|edl|ofl|bsd)([^a-z]|$)", Pattern.CASE_INSENSITIVE);
    private static final Pattern KEIN_TEXT = Pattern.compile("\\.(class|java|xsb|properties|ttf)$", Pattern.CASE_INSENSITIVE);

    /** Name mit Version, zum Beispiel h2-2.2.224, dazu ob ein Lizenztext in der Bibliothek steckt. */
    private static final Map<String, Boolean> BIBLIOTHEKEN = new TreeMap<>();

    @BeforeAll
    static void bibliothekenLesen() throws IOException {
        assertThat(JAR).as("erst bauen, der Test läuft mit mvnw verify").exists();
        try (ZipFile jar = new ZipFile(JAR.toFile())) {
            for (ZipEntry e : jar.stream().filter(x -> x.getName().matches("BOOT-INF/lib/.+\\.jar")).toList()) {
                String name = e.getName().substring("BOOT-INF/lib/".length()).replaceAll("\\.jar$", "");
                if (!name.startsWith("apollon-")) {
                    BIBLIOTHEKEN.put(name, mitText(jar.getInputStream(e)));
                }
            }
        }
        assertThat(BIBLIOTHEKEN).hasSizeGreaterThan(50);
    }

    private static boolean mitText(InputStream bibliothek) throws IOException {
        try (ZipInputStream innen = new ZipInputStream(bibliothek)) {
            for (ZipEntry e = innen.getNextEntry(); e != null; e = innen.getNextEntry()) {
                String datei = e.getName().substring(e.getName().lastIndexOf('/') + 1);
                if (!e.isDirectory() && !KEIN_TEXT.matcher(datei).find()
                        && (LIZENZNAME.matcher(datei).find() || e.getName().matches("(?i)META-INF/licen[sc]es?/.*"))) {
                    return true;
                }
            }
            return false;
        }
    }

    private static String ohneVersion(String bibliothek) {
        return bibliothek.replaceAll("-\\d[\\w.\\-]*$", "");
    }

    /** Bibliothek und Lizenz aus der Tabelle in lizenzen.md. */
    private static Map<String, String> liste() throws IOException {
        Map<String, String> zeilen = new TreeMap<>();
        for (String zeile : Files.readAllLines(LISTE)) {
            String[] z = zeile.split("\\|");
            if (z.length == 4 && !z[1].isBlank() && !z[1].contains("---") && !z[1].strip().equals("Bibliothek")) {
                assertThat(zeilen.put(z[1].strip(), z[3].strip())).as("doppelt in lizenzen.md: " + z[1]).isNull();
            }
        }
        return zeilen;
    }

    @Test
    void listeNenntGenauDieBibliothekenImJar() throws IOException {
        Set<String> genannt = new TreeSet<>(liste().keySet());
        assertThat(genannt).containsAll(KEINE_BIBLIOTHEK);
        genannt.removeAll(KEINE_BIBLIOTHEK);
        assertThat(genannt).isEqualTo(BIBLIOTHEKEN.keySet().stream().map(MitgelieferteBibliothekenTest::ohneVersion)
                .collect(Collectors.toCollection(TreeSet::new)));
        assertThat(liste().values()).as("jede Zeile nennt eine Lizenz").noneMatch(String::isBlank);
    }

    @Test
    void ohneEigenenLizenztextLiegtEinerGenauZurVersionBei() throws IOException {
        Set<String> ohne = BIBLIOTHEKEN.entrySet().stream().filter(b -> !b.getValue()).map(Map.Entry::getKey)
                .collect(Collectors.toCollection(TreeSet::new));
        try (Stream<Path> ordner = Files.list(TEXTE)) {
            Set<String> geholt = ordner.filter(Files::isDirectory).map(p -> p.getFileName().toString())
                    .collect(Collectors.toCollection(TreeSet::new));
            assertThat(geholt).isEqualTo(ohne);
        }
    }

    @Test
    void lizenztexteSindUnveraendertUndIhreHerkunftSteht() throws Exception {
        String herkunft = Files.readString(TEXTE.resolve("HERKUNFT.txt"));
        Map<String, String> notiert = new TreeMap<>();
        Matcher m = Pattern.compile("(?m)^(\\S+/\\S+)\\R  https://\\S+\\R  SHA-256 ([0-9a-f]{64})\\R").matcher(herkunft);
        while (m.find()) {
            notiert.put(m.group(1), m.group(2));
        }
        Map<String, String> vorhanden = new TreeMap<>();
        try (Stream<Path> dateien = Files.walk(TEXTE, 2)) {
            for (Path p : dateien.filter(Files::isRegularFile).filter(p -> !p.getParent().equals(TEXTE)).toList()) {
                vorhanden.put(p.getParent().getFileName() + "/" + p.getFileName(),
                        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p))));
            }
        }
        assertThat(notiert).isEqualTo(vorhanden).isNotEmpty();
    }

    @Test
    void quelltexteNennenJedeBibliothekUnterLgplMplUndEplMitVersion() throws IOException {
        Map<String, String> lizenzen = liste();
        List<String> erwartet = new ArrayList<>();
        for (String b : BIBLIOTHEKEN.keySet()) {
            String name = ohneVersion(b);
            if (lizenzen.getOrDefault(name, "").matches(".*\\b(LGPL|MPL|EPL)\\b.*")) {
                erwartet.add(name + " " + b.substring(name.length() + 1));
            }
        }
        String text = Files.readString(QUELLTEXTE, StandardCharsets.UTF_8);
        List<String> genannt = new ArrayList<>();
        Matcher m = Pattern.compile("(?m)^(\\S.*)\\R  Lizenz +\\S.*\\R  Quelltext +https://(\\S+)\\R  Projekt +https://\\S+\\R").matcher(text);
        while (m.find()) {
            if (m.group(1).startsWith("Java (Eclipse Temurin) 25.")) {
                continue;
            }
            genannt.add(m.group(1));
            assertThat(m.group(2)).endsWith("/" + m.group(1).replace(' ', '-') + "-sources.jar");
        }
        assertThat(text).contains("Java (Eclipse Temurin) 25.");
        assertThat(genannt).containsExactlyInAnyOrderElementsOf(erwartet).isNotEmpty();
    }
}
