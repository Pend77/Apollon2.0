package de.apollon.domain.rekord;

import de.apollon.domain.rekord.Rekordpruefung.Markierung;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Neue Rekorde eines Turniers in den Stamm übernehmen (07 Aufgabe F3).
 * <p>
 * Der neue Rekord bekommt den Schlüssel des bisherigen (Regelwerk, Runde, Zahl der Durchgänge, Klasse, Ebene und
 * Gebiet), damit {@link Rekordbestand} ihn als Nachfolger erkennt. Ein Junior, der den Herrenrekord bricht, steht
 * also in der Herrenklasse (SpO 0.14).
 * <p>
 * Haben mehrere im selben Turnier denselben Rekord gebrochen, schlägt die Übernahme nur das beste Ergebnis vor, bei
 * gleichen Ringen alle (gemeinsame Halter, WA Book 2 Art. 5). Die anderen waren am Ende des Tages kein Rekord mehr.
 */
public final class Rekorduebernahme {

    /**
     * Ein gebrochener Rekord aus der Ergebnisliste.
     *
     * @param inhaber Name des Schützen oder der Mannschaft
     */
    public record Kandidat(String inhaber, String verein, int ringe, Markierung markierung) {
    }

    /**
     * Ein Kandidat mit Vorschlag.
     *
     * @param vorgeschlagen das beste Ergebnis für diesen Rekord im Turnier
     * @param hinweis       warum nicht vorgeschlagen, sonst null
     */
    public record Vorschlag(Kandidat kandidat, Rekord neu, boolean vorgeschlagen, String hinweis) {
    }

    private Rekorduebernahme() {
    }

    /** Der Rekord, wie er in den Stamm geht. Wettkampftag ist der Tag des Turniers. */
    public static Rekord neuerRekord(Kandidat k, LocalDate datum, String ort) {
        Rekord b = k.markierung().bisher();
        return new Rekord(null, b.regelwerk(), b.runde(), b.distanzen(), b.klasse(), b.mannschaft(), b.ebene(),
                b.gebiet(), k.ringe(), k.inhaber(), k.verein(), ort, datum, null);
    }

    /** Alle Kandidaten in gegebener Reihenfolge, je Rekord nur das beste Ergebnis vorgeschlagen. */
    public static List<Vorschlag> vorschlaege(List<Kandidat> kandidaten, LocalDate datum, String ort) {
        Map<Rekord.Schluessel, Integer> bestes = new HashMap<>();
        Map<Rekord.Schluessel, String> bester = new HashMap<>();
        for (Kandidat k : kandidaten) {
            Rekord.Schluessel s = k.markierung().bisher().schluessel();
            if (k.ringe() > bestes.getOrDefault(s, Integer.MIN_VALUE)) {
                bestes.put(s, k.ringe());
                bester.put(s, k.inhaber());
            }
        }
        List<Vorschlag> out = new ArrayList<>();
        for (Kandidat k : kandidaten) {
            Rekord.Schluessel s = k.markierung().bisher().schluessel();
            boolean vorne = k.ringe() == bestes.get(s);
            out.add(new Vorschlag(k, neuerRekord(k, datum, ort), vorne,
                    vorne ? null : "Im selben Turnier übertroffen von " + bester.get(s) + " (" + bestes.get(s) + ")."));
        }
        return out;
    }
}
