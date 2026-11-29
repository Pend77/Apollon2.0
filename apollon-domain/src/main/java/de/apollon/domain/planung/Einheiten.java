package de.apollon.domain.planung;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Turniertyp;

import java.util.Optional;

/**
 * Wer sich eine Scheibe bzw. Gruppe teilen darf (Wizard 3 Schritt 2).
 * Halle und im Freien: gleiche Entfernung und Auflage (SpO 6.4.1.2.1, 6.5.1.2.1).
 * Feld und 3D: Annahme gleiche Bogenart und Altersklasse, weil dort die Pflöcke davon abhängen.
 */
public final class Einheiten {

    private Einheiten() {
    }

    public static String einheit(Turniertyp typ, Bogenart bogen, Altersklasse ak, boolean meisterschaft) {
        return einheit(typ, bogen, ak, meisterschaft, null);
    }

    /** Mit der vom Schützen gewählten Auflage (null = Vorschlag). 40er und Spot teilen sich keine Scheibe. */
    public static String einheit(Turniertyp typ, Bogenart bogen, Altersklasse ak, boolean meisterschaft,
                                 Wettkampfvorgabe.Auflage gewaehlt) {
        return vorgabe(typ, bogen, ak, meisterschaft).map(v -> v.mitAuflage(gewaehlt))
                .map(Wettkampfvorgabe::einheit)
                .orElse(bogen.name() + "|" + ak.name());
    }

    /** Entfernung und Auflage, leer bei Feld und 3D. */
    public static Optional<Wettkampfvorgabe> vorgabe(Turniertyp typ, Bogenart bogen, Altersklasse ak, boolean meisterschaft) {
        if (typ != Turniertyp.HALLE && typ != Turniertyp.FREILUFT) return Optional.empty();
        return Optional.of(Wettkampfvorgabe.fuer(typ, bogen, ak, meisterschaft));
    }

    /**
     * Wie viele Distanzen ein Schütze schießt. Klassen mit weniger Pfeilen (z. B. Schüler C in der Halle
     * 30 statt 60 Pfeile, SpO 6.4.1.2.1) schießen entsprechend weniger Distanzen.
     */
    public static int distanzen(Turniertyp typ, int turnierDistanzen, Bogenart bogen, Altersklasse ak, boolean meisterschaft) {
        return vorgabe(typ, bogen, ak, meisterschaft)
                .map(v -> Math.max(1, Math.min(turnierDistanzen, v.pfeileGesamt() / typ.pfeileProDistanz())))
                .orElse(turnierDistanzen);
    }

    /** Positionen auf einer Scheibe, A bis D (3D bis F). */
    public static char position(int index) {
        return (char) ('A' + index);
    }

    public static void pruefePosition(Turniertyp typ, char position) {
        int i = position - 'A';
        if (i < 0 || i >= typ.maxSchuetzenProScheibe()) {
            throw new IllegalArgumentException("Position " + position + " gibt es nicht. Erlaubt ist A bis "
                    + position(typ.maxSchuetzenProScheibe() - 1) + ".");
        }
    }
}
