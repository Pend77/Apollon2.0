package de.apollon.domain.finale;

import java.util.ArrayList;
import java.util.List;

/**
 * Finaltabelle nach SpO Teil 6, Anhang "Finale Bogen Halle" (Seite 58) und "Finale FITA im Freien" (Seite 57).
 * Die Tabelle legt für das 1/16-Finale fest, welche Setzpositionen auf welcher Scheibe gegeneinander schießen.
 * Der oben eingetragene Schütze schießt links (6.4.3.2.1).
 * Kleinere Felder (16, 8, 4) entstehen aus derselben Tabelle: In jeder Paarung rückt die bessere Setzposition vor.
 * Fehlende Setzpositionen ergeben ein Freilos.
 */
public final class Finaltabelle {

    /** 1/16-Finale, Reihenfolge von oben nach unten, je zwei Einträge pro Scheibe (abgelesen aus dem Anhang). */
    static final int[] SECHZEHNTEL = {
            1, 32, 17, 16, 9, 24, 25, 8, 5, 28, 21, 12, 13, 20, 29, 4,
            3, 30, 19, 14, 11, 22, 27, 6, 7, 26, 23, 10, 15, 18, 31, 2};

    /**
     * @param scheibe  Scheibennummer der Paarung in dieser Runde (1 = oben)
     * @param setzOben Setzposition des oben eingetragenen Schützen (schießt links)
     * @param setzUnten Setzposition unten, 0 bedeutet Freilos für den oberen
     */
    public record Paarung(int scheibe, int setzOben, int setzUnten) {
        public boolean freilos() {
            return setzUnten == 0 || setzOben == 0;
        }
    }

    /** Erlaubte Größen eines Finalfelds (SpO 6.1 Klassen). */
    public static final List<Integer> GROESSEN = List.of(4, 8, 16, 32);

    /**
     * Vorschlag in Wizard 1 Schritt 5 als Obergrenze. Beim Anlegen ist die Teilnehmerzahl unbekannt, deshalb
     * "so viele wie passen". Die tatsächliche Größe folgt aus {@link #vorschlag}. Keine SpO-Vorgabe.
     */
    public static final int GROESSE_VORSCHLAG = 32;

    private Finaltabelle() {
    }

    /**
     * Vorschlag nach Teilnehmerzahl (04_Offene_Fragen Nr. 12): die größte erlaubte Größe, die weder über der
     * Zahl der Schützen mit Ergebnis noch über der Obergrenze aus Wizard 1 liegt. Keine SpO-Vorgabe.
     *
     * @return 0, wenn keine Größe passt (weniger als 4 Schützen)
     */
    public static int vorschlag(int hoechstens, int schuetzen) {
        int out = 0;
        for (int g : GROESSEN) if (g <= hoechstens && g <= schuetzen) out = g;
        return out;
    }

    /**
     * Tatsächliche Größe des Finalfelds. Das Büro kann den Vorschlag ändern (Nr. 12). Passt keine Größe, aber es
     * sind mindestens zwei Schützen da, entscheidet das Büro, ob mit Freilosen geschossen wird (Nr. 11).
     *
     * @param hoechstens Obergrenze aus Wizard 1, 0 = kein Finale in dieser Klasse
     * @param festgelegt vom Büro gewählte Größe oder null
     * @return Größe, 0 für kein Finale, null wenn das Büro noch entscheiden muss
     */
    public static Integer effektiv(int hoechstens, Integer festgelegt, int schuetzen) {
        if (hoechstens <= 0 || schuetzen < 2) return 0;
        if (festgelegt != null) return festgelegt;
        int v = vorschlag(hoechstens, schuetzen);
        return v > 0 ? v : null;
    }

    /** Wizard 1 Schritt 5: 0 heißt kein Finale in dieser Klasse. */
    public static void pruefeGroesse(int groesse) {
        if (groesse != 0 && !GROESSEN.contains(groesse)) {
            throw new IllegalArgumentException("Finalgröße muss 4, 8, 16 oder 32 sein (SpO 6.1 Klassen).");
        }
    }

    public static List<Paarung> ersteRunde(int groesse, int teilnehmer) {
        if (!GROESSEN.contains(groesse)) {
            throw new IllegalArgumentException("Finalgröße muss 4, 8, 16 oder 32 sein (SpO 6.1 Klassen).");
        }
        List<Integer> folge = new ArrayList<>();
        for (int s : SECHZEHNTEL) folge.add(s);
        while (folge.size() > groesse) {
            List<Integer> naechste = new ArrayList<>();
            for (int i = 0; i < folge.size(); i += 2) naechste.add(Math.min(folge.get(i), folge.get(i + 1)));
            folge = naechste;
        }
        List<Paarung> out = new ArrayList<>();
        for (int i = 0; i < folge.size(); i += 2) {
            int oben = folge.get(i) > teilnehmer ? 0 : folge.get(i);
            int unten = folge.get(i + 1) > teilnehmer ? 0 : folge.get(i + 1);
            // Freilos: der vorhandene Schütze steht oben
            if (oben == 0) { oben = unten; unten = 0; }
            out.add(new Paarung(i / 2 + 1, oben, unten));
        }
        return out;
    }
}
