package de.apollon.domain.util;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Prüft den QR-Erzeuger gegen bekannte Werte aus der Norm und liest einen erzeugten Code zurück. */
class QrCodeTest {

    /** Reed-Solomon: bekanntes Beispiel "HELLO WORLD", Version 1-Q (13 Daten-, 13 Fehlerkorrektur-Codewörter). */
    @Test
    void reedSolomonBekanntesBeispiel() {
        int[] daten = {32, 91, 11, 120, 209, 114, 220, 77, 67, 64, 236, 17, 236};
        int[] erwartet = {168, 72, 22, 82, 217, 54, 156, 0, 46, 15, 180, 122, 16};
        byte[] d = new byte[daten.length];
        for (int i = 0; i < d.length; i++) d[i] = (byte) daten[i];
        byte[] ec = QrCode.rsRest(d, QrCode.rsTeiler(13));
        assertArrayEquals(erwartet, Arrays.stream(toInts(ec)).toArray());
    }

    /** Formatinformation für Fehlerkorrektur M, Masken 0 bis 7 (Tabelle der Norm). */
    @Test
    void formatBits() {
        String[] erwartet = {"101010000010010", "101000100100101", "101111001111100", "101101101001011",
                "100010111111001", "100000011001110", "100111110010111", "100101010100000"};
        for (int m = 0; m < 8; m++) assertEquals(erwartet[m], binaer(QrCode.formatBits(m), 15), "Maske " + m);
    }

    @Test
    void versionBits() {
        assertEquals("000111110010010100", binaer(QrCode.versionBits(7), 18));
        assertEquals("001010010011010011", binaer(QrCode.versionBits(10), 18));
    }

    /** Die Tabelle der Codewörter passt zur Fläche jeder Version. */
    @Test
    void kapazitaetstabelle() {
        int[] roh = {0, 26, 44, 70, 100, 134, 172, 196, 242, 292, 346};
        for (int v = 1; v <= 10; v++) {
            assertEquals(roh[v], QrCode.rohCodewoerter(v), "Version " + v);
            assertEquals(roh[v], QrCode.DATEN_CODEWOERTER[v] + QrCode.BLOECKE[v] * QrCode.EC_JE_BLOCK[v], "Version " + v);
        }
    }

    @Test
    void ausrichtungsmuster() {
        QrCode q = QrCode.erzeuge("x".repeat(110));
        assertEquals(7, q.version());
        assertArrayEquals(new int[]{6, 22, 38}, q.ausrichtungsPositionen());
    }

    /**
     * Erzeugt den Code für eine Scheibenadresse und liest ihn wie ein Lesegerät zurück:
     * Suchmuster, Zeitmuster, Formatinformation (beide Kopien), Maske entfernen, Daten im Zickzack lesen,
     * Blöcke entschränken, Fehlerkorrektur prüfen und den Text dekodieren.
     */
    @Test
    void rueckleseTest() {
        for (String text : new String[]{"http://192.168.178.73:8080/eingabe/7/1/12",
                "http://10.0.0.5:8080/eingabe/123/3/40?quelle=qr&scheibe=40&name=Startgruppe%203%20Scheibe%2040"}) {
            QrCode q = QrCode.erzeuge(text);
            int n = q.groesse();
            for (int[] ecke : new int[][]{{0, 0}, {n - 7, 0}, {0, n - 7}}) {
                for (int i = 0; i < 7; i++) {
                    assertTrue(q.dunkel(ecke[0] + i, ecke[1]) && q.dunkel(ecke[0], ecke[1] + i), "Suchmuster " + Arrays.toString(ecke));
                }
                assertTrue(q.dunkel(ecke[0] + 3, ecke[1] + 3), "Suchmuster Mitte");
            }
            for (int i = 8; i < n - 8; i++) assertEquals(i % 2 == 0, q.dunkel(i, 6), "Zeitmuster " + i);

            int f1 = 0;
            int f2 = 0;
            for (int i = 0; i <= 5; i++) f1 |= (q.dunkel(8, i) ? 1 : 0) << i;
            f1 |= (q.dunkel(8, 7) ? 1 : 0) << 6;
            f1 |= (q.dunkel(8, 8) ? 1 : 0) << 7;
            f1 |= (q.dunkel(7, 8) ? 1 : 0) << 8;
            for (int i = 9; i < 15; i++) f1 |= (q.dunkel(14 - i, 8) ? 1 : 0) << i;
            for (int i = 0; i < 8; i++) f2 |= (q.dunkel(n - 1 - i, 8) ? 1 : 0) << i;
            for (int i = 8; i < 15; i++) f2 |= (q.dunkel(8, n - 15 + i) ? 1 : 0) << i;
            assertEquals(f1, f2, "beide Kopien der Formatinformation");
            int maske = -1;
            for (int m = 0; m < 8; m++) if (QrCode.formatBits(m) == f1) maske = m;
            assertEquals(q.maske(), maske, "Maske aus der Formatinformation");

            // Daten im Zickzack lesen und Maske entfernen
            ByteArrayOutputStream gelesen = new ByteArrayOutputStream();
            int puffer = 0;
            int bits = 0;
            for (int rechts = n - 1; rechts >= 1; rechts -= 2) {
                if (rechts == 6) rechts = 5;
                for (int v = 0; v < n; v++) {
                    for (int j = 0; j < 2; j++) {
                        int x = rechts - j;
                        int y = ((rechts + 1) & 2) == 0 ? n - 1 - v : v;
                        if (q.istFunktion(x, y)) continue;
                        boolean b = q.dunkel(x, y) ^ QrCode.maskiert(maske, x, y);
                        puffer = (puffer << 1) | (b ? 1 : 0);
                        if (++bits % 8 == 0) { gelesen.write(puffer); puffer = 0; }
                    }
                }
            }
            byte[] cw = Arrays.copyOf(gelesen.toByteArray(), QrCode.rohCodewoerter(q.version()));

            // Blöcke entschränken und die Fehlerkorrektur jedes Blocks nachrechnen
            int v = q.version();
            int bloecke = QrCode.BLOECKE[v];
            int ec = QrCode.EC_JE_BLOCK[v];
            int roh = QrCode.rohCodewoerter(v);
            int kurze = bloecke - roh % bloecke;
            int kurzDaten = roh / bloecke - ec;
            byte[][] daten = new byte[bloecke][];
            byte[][] korrektur = new byte[bloecke][ec];
            for (int b = 0; b < bloecke; b++) daten[b] = new byte[kurzDaten + (b < kurze ? 0 : 1)];
            int k = 0;
            for (int i = 0; i <= kurzDaten; i++) {
                for (int b = 0; b < bloecke; b++) if (i < daten[b].length) daten[b][i] = cw[k++];
            }
            for (int i = 0; i < ec; i++) for (int b = 0; b < bloecke; b++) korrektur[b][i] = cw[k++];
            ByteArrayOutputStream alleDaten = new ByteArrayOutputStream();
            for (int b = 0; b < bloecke; b++) {
                assertArrayEquals(QrCode.rsRest(daten[b], QrCode.rsTeiler(ec)), korrektur[b], "Fehlerkorrektur Block " + b);
                alleDaten.writeBytes(daten[b]);
            }

            // Byte-Modus dekodieren
            byte[] d = alleDaten.toByteArray();
            assertEquals(0b0100, (d[0] & 0xF0) >> 4, "Byte-Modus");
            int laenge = ((d[0] & 0x0F) << 4) | ((d[1] & 0xF0) >> 4);
            byte[] text2 = new byte[laenge];
            for (int i = 0; i < laenge; i++) text2[i] = (byte) (((d[1 + i] & 0x0F) << 4) | ((d[2 + i] & 0xF0) >> 4));
            assertEquals(text, new String(text2, StandardCharsets.UTF_8));
        }
    }

    @Test
    void zuLangerText() {
        assertThrows(IllegalArgumentException.class, () -> QrCode.erzeuge("x".repeat(300)));
    }

    @Test
    void svg() {
        String s = QrCode.erzeuge("http://localhost:8080/eingabe").svg(4);
        assertTrue(s.startsWith("<svg") && s.contains("viewBox=\"0 0 37 37\""), s.substring(0, 80));
    }

    private static int[] toInts(byte[] b) {
        int[] r = new int[b.length];
        for (int i = 0; i < b.length; i++) r[i] = b[i] & 0xFF;
        return r;
    }

    private static String binaer(int wert, int stellen) {
        String s = Integer.toBinaryString(wert);
        return "0".repeat(stellen - s.length()) + s;
    }
}
