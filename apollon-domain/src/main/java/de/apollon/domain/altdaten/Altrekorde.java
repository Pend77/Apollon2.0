package de.apollon.domain.altdaten;

import de.apollon.domain.model.Turniertyp;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Tabelle {@code Rekorde} des alten Apollon (14 M15). Eine Zeile trägt bis zu zwei Rekorde, Einzel und Mannschaft.
 * <p>
 * Der Turniertyp der Tabelle ist nicht verlässlich: In der vorhandenen Datei steht überall „H“, auch bei 696 Ringen oder
 * 1975 Ringen einer Mannschaft. In der Halle gehen höchstens 600 und 1800. Solche Zeilen bekommen eine Frage und kommen
 * nur mit, wenn das Büro sie bestätigt.
 */
public final class Altrekorde {

    /**
     * @param nr        laufende Nummer über alle Rekorde der Datei, damit die Auswahl des Büros sie wiederfindet
     * @param klasse    null, wenn es die Klasse in Apollon Neu nicht gibt
     * @param runde     Vorschlag, bei einer Frage nicht unbedingt der Typ aus der Datei
     * @param frage     warum das Büro bestätigen muss, null = eindeutig
     * @param bemerkung was beim Lesen geändert wurde, null = nichts
     */
    public record Rekord(int nr, int klassennummer, String klassenname, Altklasse klasse, Turniertyp runde, int ringe,
                         String inhaber, String verein, String ort, LocalDate datum, String frage, String bemerkung) {
    }

    /** @param platzhalter Zeilen ohne Namen oder mit „neu“, je Einzel und Mannschaft */
    public record Ergebnis(List<Rekord> rekorde, int platzhalterEinzel, int platzhalterMannschaft) {
    }

    private Altrekorde() {
    }

    public static Ergebnis lies(Altbestand b) {
        Map<Integer, String> namen = klassennamen(b);
        List<Rekord> out = new ArrayList<>();
        Map<String, Integer> gesehen = new HashMap<>();
        int ohneE = 0;
        int ohneM = 0;
        for (Altzeile z : b.tabelle("Rekorde")) {
            for (String art : new String[]{"E", "M"}) {
                String inhaber = z.text(art + "_Name");
                int ringe = z.zahl(art + "_Ges");
                if (inhaber == null || inhaber.equalsIgnoreCase("neu") || ringe <= 1) {
                    if (art.equals("E")) ohneE++;
                    else ohneM++;
                    continue;
                }
                out.add(rekord(out.size() + 1, z, art, inhaber, ringe, namen, gesehen));
            }
        }
        return new Ergebnis(out, ohneE, ohneM);
    }

    private static Rekord rekord(int nr, Altzeile z, String art, String inhaber, int ringe, Map<Integer, String> namen,
                                 Map<String, Integer> gesehen) {
        int kl = z.zahl("Kl_nr");
        Altklasse k = Altklasse.zu(kl, namen.get(kl)).orElse(null);
        // Mannschaftsrekord in einer Einzelklasse, z. B. Schüler A
        if (k != null && art.equals("M") && k.art() == Altklasse.Art.EINZEL) k = new Altklasse(k.kennung(), Altklasse.Art.MANNSCHAFT);

        String tag = z.text(art + "_Datum");
        String ort = z.text(art + "_Ort");
        String bemerkung = null;
        if (Altdatum.tag(tag).isEmpty() && Altdatum.tag(ort).isPresent()) {
            String t = tag;
            tag = ort;
            ort = t;
            bemerkung = "Datum und Ort waren vertauscht.";
        }
        LocalDate datum = Altdatum.tag(tag).orElse(null);
        if (tag != null && datum == null) bemerkung = "Das Datum „" + tag + "“ ist nicht lesbar und bleibt leer.";
        else if (tag != null && !Altdatum.genau(tag) && bemerkung == null) bemerkung = "Datum in der Datei: „" + tag + "“.";

        Optional<Turniertyp> typ = Altklasse.typ(z.text("Turniertyp"));
        Turniertyp runde = typ.orElse(Turniertyp.HALLE);
        String frage = typ.isEmpty() ? "Die Datei nennt keine Runde. Wo wurde der Rekord geschossen?" : null;
        if (k != null) {
            int hoechstens = Altklasse.hoechstens(runde, k.art());
            if (ringe > hoechstens) {
                frage = wo(runde) + " sind höchstens " + hoechstens + " Ringe möglich.";
                if (ringe <= Altklasse.hoechstens(Turniertyp.FREILUFT, k.art())) {
                    runde = Turniertyp.FREILUFT;
                    frage += " Wurde er im Freien geschossen?";
                }
            } else if (runde == Turniertyp.HALLE && datum != null && datum.getMonthValue() >= 4 && datum.getMonthValue() <= 9) {
                runde = Turniertyp.FREILUFT;
                frage = "Laut Datei aus der Halle, aber im Sommer. Wurde er im Freien geschossen?";
            }
            String schluessel = runde + "|" + k + "|" + ringe;
            Integer vorher = gesehen.putIfAbsent(schluessel, nr);
            if (vorher != null) frage = "Gleiche Klasse und gleiche Ringe wie Rekord " + vorher + ". Ist es ein anderer Rekord?";
        }
        return new Rekord(nr, kl, namen.getOrDefault(kl, "Klasse " + kl), k, runde, ringe, inhaber, z.text(art + "_Verein"),
                ort, datum, frage, bemerkung);
    }

    static String wo(Turniertyp t) {
        return switch (t) {
            case HALLE -> "In der Halle";
            case FREILUFT -> "Im Freien";
            case FELD -> "Im Feld";
            case DREI_D -> "Beim 3D";
        };
    }

    /** Nummer zu Name aus der Tabelle {@code Klassen}. */
    static Map<Integer, String> klassennamen(Altbestand b) {
        Map<Integer, String> out = new HashMap<>();
        for (Altzeile z : b.tabelle("Klassen")) {
            if (z.text("K_Name") != null) out.put(z.zahl("K_Zahl"), z.text("K_Name"));
        }
        return out;
    }
}
