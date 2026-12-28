package de.apollon.server.stil;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 22 N1: Farben, Lesbarkeit und Token des eigenen Stils. */
class StilCssTest {

    private static final Stil.Oberflaeche O = Stil.STANDARD.oberflaeche();
    private static final Stil.Monitor M = Stil.STANDARD.monitor();

    private static Stil.Oberflaeche oberflaeche(String akzent, String grund) {
        return new Stil.Oberflaeche(true, akzent, grund, Stil.Schriftart.SYSTEM, Stil.Stufe.NORMAL);
    }

    private static Stil.Monitor monitor(String grund, String karte, String text, String ueberschrift, String hervorhebung) {
        return new Stil.Monitor(true, grund, karte, text, ueberschrift, hervorhebung, Stil.Stufe.NORMAL);
    }

    private static double kontrast(String a, String b) {
        return Farbe.aus(a).kontrast(Farbe.aus(b));
    }

    @Test
    void kontrastNachWcag() {
        assertThat(kontrast("#000000", "#ffffff")).isEqualTo(21.0);
        assertThat(kontrast("#777777", "#ffffff")).isBetween(4.47, 4.49);
        assertThat(kontrast("#0062cc", "#ffffff")).isBetween(5.7, 5.9);
    }

    @Test
    void schriftAufKnoepfenWirdSchwarzOderWeissUndIstImmerLesbar() {
        assertThat(StilCss.token(oberflaeche("#0a5c2e", "#ffffff"))).containsEntry("--ds-auf-fuellung", "#ffffff");
        assertThat(StilCss.token(oberflaeche("#ffd60a", "#ffffff"))).containsEntry("--ds-auf-fuellung", "#000000");
        Random zufall = new Random(1);
        for (int i = 0; i < 2000; i++) {
            Map<String, String> t = StilCss.token(oberflaeche(zufallsfarbe(zufall), "#ffffff"));
            assertThat(kontrast(t.get("--ds-fuellung"), t.get("--ds-auf-fuellung"))).isGreaterThanOrEqualTo(StilCss.LESBAR);
            assertThat(kontrast(t.get("--ds-fuellung-aktiv"), t.get("--ds-auf-fuellung"))).isGreaterThanOrEqualTo(StilCss.LESBAR);
        }
    }

    private static String zufallsfarbe(Random z) {
        return new Farbe(z.nextInt(256), z.nextInt(256), z.nextInt(256)).hex();
    }

    private static String gegenfarbe(Random z, Farbe gegen) {
        return Farbe.aus(zufallsfarbe(z)).mit(gegen, z.nextDouble()).hex();
    }

    /** Was die Prüfung durchlässt, muss auch mit den gerechneten Farben lesbar sein. */
    @Test
    void gerechneteFarbenDesMonitorsBleibenLesbar() {
        Random z = new Random(2);
        int gut = 0;
        for (int i = 0; i < 20_000; i++) {
            // Karten nah am Hintergrund, Schrift eher am anderen Ende, sonst fällt fast alles durch
            Farbe grund = Farbe.aus(zufallsfarbe(z)).mit(z.nextBoolean() ? Farbe.WEISS : Farbe.SCHWARZ, z.nextDouble());
            Farbe gegen = grund.schriftDarauf();
            Stil.Monitor m = monitor(grund.hex(), grund.mit(Farbe.aus(zufallsfarbe(z)), z.nextDouble() * 0.4).hex(), gegenfarbe(z, gegen), gegenfarbe(z, gegen), gegenfarbe(z, gegen));
            if (!StilCss.probleme(m).isEmpty()) continue;
            gut++;
            Map<String, String> t = StilCss.token(m);
            for (String schrift : List.of("--mo-leise", "--mo-hoch", "--mo-runter", "--mo-gleich", "--ds-orange", "--mo-kraeftig")) {
                assertThat(kontrast(t.get(schrift), m.karte())).as(schrift + " " + m).isGreaterThanOrEqualTo(StilCss.LESBAR);
            }
            assertThat(kontrast(t.get("--mo-leise"), m.grund())).isGreaterThanOrEqualTo(StilCss.LESBAR);
            for (String schrift : List.of("--mo-text", "--mo-leise", "--mo-hervorhebung")) {
                assertThat(kontrast(t.get(schrift), t.get("--mo-lauf"))).as(schrift + " auf Lauf " + m).isGreaterThanOrEqualTo(StilCss.LESBAR);
            }
            assertThat(kontrast(t.get("--mo-auf-hervorhebung"), m.hervorhebung())).isGreaterThanOrEqualTo(StilCss.LESBAR);
        }
        assertThat(gut).isGreaterThan(2000);
    }

    @Test
    void nenntSchlechtLesbareFarbenDerOberflaeche() {
        assertThat(StilCss.probleme(O)).isEmpty();
        assertThat(StilCss.probleme(oberflaeche("#ffd60a", "#f2f2f7"))).singleElement().asString().contains("Links auf weißen Karten").contains("4,5 zu 1");
        assertThat(StilCss.probleme(oberflaeche("#0062cc", "#202020"))).singleElement().asString().contains("bleibt hell");
        assertThat(StilCss.probleme(oberflaeche("#0062cc", "#bcd4bc"))).singleElement().asString().contains("bleibt hell");
        assertThat(StilCss.probleme(oberflaeche("#7a0019", "#fdf6e3"))).isEmpty();
    }

    @Test
    void nenntSchlechtLesbareFarbenDesMonitorsHelleMonitoreGehen() {
        assertThat(StilCss.probleme(M)).isEmpty();
        assertThat(StilCss.probleme(monitor("#0b0f17", "#151b26", "#303030", "#7cbcff", "#ffd60a"))).hasSize(2)
                .allSatisfy(p -> assertThat(p).startsWith("Text auf"));
        assertThat(StilCss.probleme(monitor("#ffffff", "#f4f4f4", "#111111", "#0a5c2e", "#ffd60a"))).hasSize(2)
                .allSatisfy(p -> assertThat(p).startsWith("Hervorhebung auf"));
        Stil.Monitor hell = monitor("#ffffff", "#f4f4f4", "#111111", "#0a5c2e", "#8a0020");
        assertThat(StilCss.probleme(hell)).isEmpty();
        // Grün bleibt grün, auf hellen Karten nur dunkler
        assertThat(StilCss.token(hell)).containsEntry("--mo-hoch", "#1e7b34").containsEntry("--mo-runter", "#c4281c");
    }

    @Test
    void nurFarbenAlsRrggbb() {
        for (String s : new String[]{null, "", "red", "#fff", "#12345", "#1234567", "#gggggg", "#0062cc;}", " #0062cc", "#0062cc\n"}) {
            Stil stil = new Stil(oberflaeche(s, "#ffffff"), M);
            assertThatThrownBy(stil::geprueft).as(s).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("#0062cc");
        }
        assertThat(new Stil(oberflaeche("#ABCDEF", "#ffffff"), M).geprueft().oberflaeche().akzent()).isEqualTo("#abcdef");
    }

    @Test
    void standardIstLeerUndDruckansichtenBleibenAussenVor() {
        assertThat(StilCss.css(Stil.STANDARD)).isEmpty();
        String css = StilCss.css(new Stil(oberflaeche("#7a0019", "#fdf6e3"), M));
        assertThat(css).startsWith(":root:not(:has(app-druckansicht, app-monitor, app-liga-monitor)) {").doesNotContain("--mo-");
        // Nur Token, keine Eigenschaften
        assertThat(css.lines().filter(z -> z.startsWith("  "))).allMatch(z -> z.matches("  --[a-z0-9-]+: [^;{}]+;"));
    }

    /** Wer die Werte des Standards als eigenen Stil speichert, bekommt genau den Standard aus design.css. */
    @Test
    void standardwerteStimmenMitDesignCssUeberein() throws IOException {
        String design = Files.readString(Path.of("../apollon-web/src/design.css"));
        String root = design.substring(design.indexOf(":root {"), design.indexOf("\n}", design.indexOf(":root {")));
        Map<String, String> datei = new HashMap<>();
        Pattern.compile("(--(?:ds|mo)-[a-z0-9-]+):\\s*([^;]+);").matcher(root).results().forEach(r -> datei.put(r.group(1), r.group(2)));
        Map<String, String> token = new HashMap<>(StilCss.token(O));
        token.putAll(StilCss.token(M));
        assertThat(datei).containsAllEntriesOf(token);
        assertThat(datei.keySet().stream().filter(k -> k.startsWith("--mo-"))).allMatch(token::containsKey);
        // Ein eigener Stil setzt jeden Token des Monitors, sonst bliebe eine dunkle Farbe auf hellem Grund stehen
        assertThat(StilCss.token(monitor("#ffffff", "#f4f4f4", "#111111", "#0a5c2e", "#8a0020")).keySet())
                .containsAll(StilCss.token(M).keySet());
    }
}
