package de.apollon.domain.util;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * QR-Code nach ISO/IEC 18004, Byte-Modus, Fehlerkorrektur M (rund 15 Prozent), Version 1 bis 10.
 * Für die Adressen der Scheiben (z. B. http://192.168.178.73:8080/eingabe/7/1/12) reicht das bei Weitem.
 * Eigene Umsetzung ohne Fremdbibliothek, damit Apollon offline und ohne zusätzliche Abhängigkeiten läuft.
 * Koordinaten: x = Spalte, y = Zeile, (0,0) oben links.
 */
public final class QrCode {

    /** Je Version (Index) bei Fehlerkorrektur M: Datencodewörter, Fehlerkorrektur je Block, Anzahl Blöcke. */
    static final int[] DATEN_CODEWOERTER = {0, 16, 28, 44, 64, 86, 108, 124, 154, 182, 216};
    static final int[] EC_JE_BLOCK = {0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26};
    static final int[] BLOECKE = {0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5};
    private static final int MAX_VERSION = 10;

    private final int version;
    private final int groesse;
    private final boolean[][] module;
    private final boolean[][] funktion;
    private int maske = -1;

    private QrCode(int version) {
        this.version = version;
        this.groesse = version * 4 + 17;
        this.module = new boolean[groesse][groesse];
        this.funktion = new boolean[groesse][groesse];
    }

    /** Erzeugt den QR-Code für einen Text (UTF-8). Kleinste passende Version, beste Maske. */
    public static QrCode erzeuge(String text) {
        byte[] daten = text.getBytes(StandardCharsets.UTF_8);
        int version = 1;
        while (bitsFuer(version, daten.length) > DATEN_CODEWOERTER[version] * 8) {
            version++;
            if (version > MAX_VERSION) throw new IllegalArgumentException("Der Text ist für einen QR-Code zu lang.");
        }
        byte[] codewoerter = mitFehlerkorrektur(datenCodewoerter(daten, version), version);
        QrCode q = new QrCode(version);
        q.zeichneFunktionsmuster();
        q.zeichneCodewoerter(codewoerter);
        int beste = 0;
        int besteStrafe = Integer.MAX_VALUE;
        for (int m = 0; m < 8; m++) {
            q.wendeMaskeAn(m);
            q.zeichneFormat(m);
            int strafe = q.strafpunkte();
            if (strafe < besteStrafe) {
                beste = m;
                besteStrafe = strafe;
            }
            q.wendeMaskeAn(m);
        }
        q.wendeMaskeAn(beste);
        q.zeichneFormat(beste);
        q.maske = beste;
        return q;
    }

    public int version() { return version; }
    public int groesse() { return groesse; }
    public int maske() { return maske; }

    /** true = dunkles Modul. */
    public boolean dunkel(int x, int y) {
        return x >= 0 && y >= 0 && x < groesse && y < groesse && module[y][x];
    }

    boolean istFunktion(int x, int y) {
        return funktion[y][x];
    }

    /** SVG mit weißem Rand von {@code rand} Modulen (die Norm verlangt mindestens 4). */
    public String svg(int rand) {
        int n = groesse + 2 * rand;
        StringBuilder pfad = new StringBuilder();
        for (int y = 0; y < groesse; y++) {
            for (int x = 0; x < groesse; x++) {
                if (module[y][x]) pfad.append('M').append(x + rand).append(',').append(y + rand).append("h1v1h-1z");
            }
        }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + n + " " + n
                + "\" shape-rendering=\"crispEdges\"><rect width=\"" + n + "\" height=\"" + n + "\" fill=\"#fff\"/>"
                + "<path d=\"" + pfad + "\" fill=\"#000\"/></svg>";
    }

    // ---- Daten

    private static int bitsFuer(int version, int laenge) {
        return 4 + (version <= 9 ? 8 : 16) + 8 * laenge;
    }

    static byte[] datenCodewoerter(byte[] daten, int version) {
        int kapazitaet = DATEN_CODEWOERTER[version] * 8;
        Bits b = new Bits();
        b.add(0b0100, 4);
        b.add(daten.length, version <= 9 ? 8 : 16);
        for (byte d : daten) b.add(d & 0xFF, 8);
        b.add(0, Math.min(4, kapazitaet - b.laenge));
        b.add(0, (8 - b.laenge % 8) % 8);
        for (int pad = 0xEC; b.laenge < kapazitaet; pad ^= 0xEC ^ 0x11) b.add(pad, 8);
        return b.bytes();
    }

    /** Teilt in Blöcke, hängt je Block die Reed-Solomon-Fehlerkorrektur an und verschränkt die Blöcke. */
    static byte[] mitFehlerkorrektur(byte[] daten, int version) {
        int bloecke = BLOECKE[version];
        int ecLaenge = EC_JE_BLOCK[version];
        int roh = rohCodewoerter(version);
        int kurzeBloecke = bloecke - roh % bloecke;
        int kurzLaenge = roh / bloecke;
        byte[] teiler = rsTeiler(ecLaenge);
        byte[][] bl = new byte[bloecke][];
        for (int i = 0, k = 0; i < bloecke; i++) {
            byte[] d = Arrays.copyOfRange(daten, k, k + kurzLaenge - ecLaenge + (i < kurzeBloecke ? 0 : 1));
            k += d.length;
            byte[] ec = rsRest(d, teiler);
            byte[] block = Arrays.copyOf(d, kurzLaenge + 1);
            System.arraycopy(ec, 0, block, block.length - ecLaenge, ecLaenge);
            bl[i] = block;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < bl[0].length; i++) {
            for (int j = 0; j < bloecke; j++) {
                // Kurze Blöcke haben an dieser Stelle eine Lücke
                if (i != kurzLaenge - ecLaenge || j >= kurzeBloecke) out.write(bl[j][i]);
            }
        }
        return out.toByteArray();
    }

    /** Anzahl Codewörter, die in die Datenfläche einer Version passen. */
    static int rohCodewoerter(int version) {
        int ergebnis = (16 * version + 128) * version + 64;
        if (version >= 2) {
            int ausrichtung = version / 7 + 2;
            ergebnis -= (25 * ausrichtung - 10) * ausrichtung - 55;
            if (version >= 7) ergebnis -= 36;
        }
        return ergebnis / 8;
    }

    static byte[] rsTeiler(int grad) {
        byte[] r = new byte[grad];
        r[grad - 1] = 1;
        int wurzel = 1;
        for (int i = 0; i < grad; i++) {
            for (int j = 0; j < grad; j++) {
                r[j] = (byte) mal(r[j] & 0xFF, wurzel);
                if (j + 1 < grad) r[j] ^= r[j + 1];
            }
            wurzel = mal(wurzel, 0x02);
        }
        return r;
    }

    static byte[] rsRest(byte[] daten, byte[] teiler) {
        byte[] r = new byte[teiler.length];
        for (byte b : daten) {
            int faktor = (b ^ r[0]) & 0xFF;
            System.arraycopy(r, 1, r, 0, r.length - 1);
            r[r.length - 1] = 0;
            for (int i = 0; i < r.length; i++) r[i] ^= (byte) mal(teiler[i] & 0xFF, faktor);
        }
        return r;
    }

    /** Multiplikation im Galoisfeld GF(256) mit dem Polynom 0x11D. */
    static int mal(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z;
    }

    // ---- Muster

    private void setze(int x, int y, boolean dunkel) {
        module[y][x] = dunkel;
        funktion[y][x] = true;
    }

    private void zeichneFunktionsmuster() {
        for (int i = 0; i < groesse; i++) {
            setze(6, i, i % 2 == 0);
            setze(i, 6, i % 2 == 0);
        }
        suchmuster(3, 3);
        suchmuster(groesse - 4, 3);
        suchmuster(3, groesse - 4);
        int[] pos = ausrichtungsPositionen();
        int n = pos.length;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                boolean eckeMitSuchmuster = (i == 0 && j == 0) || (i == 0 && j == n - 1) || (i == n - 1 && j == 0);
                if (!eckeMitSuchmuster) ausrichtungsmuster(pos[i], pos[j]);
            }
        }
        zeichneFormat(0); // Platz reservieren, wird nach der Maskenwahl überschrieben
        zeichneVersion();
    }

    private void suchmuster(int x, int y) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int abstand = Math.max(Math.abs(dx), Math.abs(dy));
                int xx = x + dx;
                int yy = y + dy;
                if (xx >= 0 && xx < groesse && yy >= 0 && yy < groesse) setze(xx, yy, abstand != 2 && abstand != 4);
            }
        }
    }

    private void ausrichtungsmuster(int x, int y) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) setze(x + dx, y + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
        }
    }

    int[] ausrichtungsPositionen() {
        if (version == 1) return new int[0];
        int anzahl = version / 7 + 2;
        int schritt = (version * 4 + anzahl * 2 + 1) / (anzahl * 2 - 2) * 2;
        int[] r = new int[anzahl];
        r[0] = 6;
        for (int i = anzahl - 1, p = groesse - 7; i >= 1; i--, p -= schritt) r[i] = p;
        return r;
    }

    /** Formatinformation für Fehlerkorrektur M (Kennung 00) und die Maske, doppelt gesetzt. */
    static int formatBits(int maske) {
        int daten = maske; // M = 00
        int rest = daten;
        for (int i = 0; i < 10; i++) rest = (rest << 1) ^ ((rest >>> 9) * 0x537);
        return ((daten << 10) | rest) ^ 0x5412;
    }

    private void zeichneFormat(int m) {
        int bits = formatBits(m);
        for (int i = 0; i <= 5; i++) setze(8, i, bit(bits, i));
        setze(8, 7, bit(bits, 6));
        setze(8, 8, bit(bits, 7));
        setze(7, 8, bit(bits, 8));
        for (int i = 9; i < 15; i++) setze(14 - i, 8, bit(bits, i));
        for (int i = 0; i < 8; i++) setze(groesse - 1 - i, 8, bit(bits, i));
        for (int i = 8; i < 15; i++) setze(8, groesse - 15 + i, bit(bits, i));
        setze(8, groesse - 8, true); // dunkles Modul
    }

    static int versionBits(int version) {
        int rest = version;
        for (int i = 0; i < 12; i++) rest = (rest << 1) ^ ((rest >>> 11) * 0x1F25);
        return (version << 12) | rest;
    }

    private void zeichneVersion() {
        if (version < 7) return;
        int bits = versionBits(version);
        for (int i = 0; i < 18; i++) {
            boolean b = bit(bits, i);
            int a = groesse - 11 + i % 3;
            int c = i / 3;
            setze(a, c, b);
            setze(c, a, b);
        }
    }

    /** Daten im Zickzack von unten rechts, je zwei Spalten, die Zeitmuster-Spalte 6 wird übersprungen. */
    private void zeichneCodewoerter(byte[] daten) {
        int i = 0;
        for (int rechts = groesse - 1; rechts >= 1; rechts -= 2) {
            if (rechts == 6) rechts = 5;
            for (int v = 0; v < groesse; v++) {
                for (int j = 0; j < 2; j++) {
                    int x = rechts - j;
                    boolean aufwaerts = ((rechts + 1) & 2) == 0;
                    int y = aufwaerts ? groesse - 1 - v : v;
                    if (!funktion[y][x] && i < daten.length * 8) {
                        module[y][x] = bit(daten[i >>> 3], 7 - (i & 7));
                        i++;
                    }
                }
            }
        }
    }

    private void wendeMaskeAn(int m) {
        for (int y = 0; y < groesse; y++) {
            for (int x = 0; x < groesse; x++) {
                if (!funktion[y][x] && maskiert(m, x, y)) module[y][x] = !module[y][x];
            }
        }
    }

    static boolean maskiert(int m, int x, int y) {
        return switch (m) {
            case 0 -> (x + y) % 2 == 0;
            case 1 -> y % 2 == 0;
            case 2 -> x % 3 == 0;
            case 3 -> (x + y) % 3 == 0;
            case 4 -> (x / 3 + y / 2) % 2 == 0;
            case 5 -> x * y % 2 + x * y % 3 == 0;
            case 6 -> (x * y % 2 + x * y % 3) % 2 == 0;
            case 7 -> ((x + y) % 2 + x * y % 3) % 2 == 0;
            default -> throw new IllegalArgumentException("Maske 0 bis 7");
        };
    }

    /**
     * Strafpunkte nach der Norm (Läufe, 2x2-Blöcke, Hell-Dunkel-Verhältnis). Nur für die Maskenwahl,
     * jede Maske ergibt einen gültigen Code.
     */
    private int strafpunkte() {
        int strafe = 0;
        for (int a = 0; a < groesse; a++) {
            int laufZ = 1;
            int laufS = 1;
            for (int b = 1; b < groesse; b++) {
                if (module[a][b] == module[a][b - 1]) laufZ++; else { if (laufZ >= 5) strafe += laufZ - 2; laufZ = 1; }
                if (module[b][a] == module[b - 1][a]) laufS++; else { if (laufS >= 5) strafe += laufS - 2; laufS = 1; }
            }
            if (laufZ >= 5) strafe += laufZ - 2;
            if (laufS >= 5) strafe += laufS - 2;
        }
        int dunkle = 0;
        for (int y = 0; y < groesse; y++) {
            for (int x = 0; x < groesse; x++) {
                if (module[y][x]) dunkle++;
                if (x > 0 && y > 0 && module[y][x] == module[y][x - 1] && module[y][x] == module[y - 1][x]
                        && module[y][x] == module[y - 1][x - 1]) strafe += 3;
            }
        }
        int gesamt = groesse * groesse;
        int k = (Math.abs(dunkle * 20 - gesamt * 10) + gesamt - 1) / gesamt - 1;
        strafe += Math.max(0, k) * 10;
        return strafe;
    }

    private static boolean bit(int x, int i) {
        return ((x >>> i) & 1) != 0;
    }

    private static final class Bits {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private int puffer;
        private int laenge;

        void add(int wert, int anzahl) {
            for (int i = anzahl - 1; i >= 0; i--) {
                puffer = (puffer << 1) | ((wert >>> i) & 1);
                laenge++;
                if (laenge % 8 == 0) {
                    out.write(puffer);
                    puffer = 0;
                }
            }
        }

        byte[] bytes() {
            return out.toByteArray();
        }
    }
}
