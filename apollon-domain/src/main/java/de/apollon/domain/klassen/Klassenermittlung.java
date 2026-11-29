package de.apollon.domain.klassen;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Geschlecht;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Ermittelt die Wettkampfklasse aus Bogen, Geschlecht und Geburtsdatum.
 * Regel aus Apollon Handbuch 18.1: Das Sportjahr beginnt im Oktober des Vorjahres.
 * Alter = Sportjahr minus Geburtsjahr.
 */
public final class Klassenermittlung {

    private final boolean jungeKlassenGemischt;

    public Klassenermittlung(boolean jungeKlassenGemischt) {
        this.jungeKlassenGemischt = jungeKlassenGemischt;
    }

    public static Klassenermittlung standard() {
        return new Klassenermittlung(true);
    }

    public static int sportjahr(LocalDate stichtag) {
        return stichtag.getMonthValue() >= 10 ? stichtag.getYear() + 1 : stichtag.getYear();
    }

    public static int alterImSportjahr(LocalDate geburtsdatum, LocalDate stichtag) {
        return sportjahr(stichtag) - geburtsdatum.getYear();
    }

    public static Altersklasse altersklasse(int alter) {
        for (Altersklasse ak : Altersklasse.values()) {
            if (ak.passt(alter)) return ak;
        }
        return Altersklasse.HERREN;
    }

    public Klassenschluessel ermittle(Bogenart bogen, Geschlecht geschlecht, LocalDate geburtsdatum, LocalDate stichtag) {
        Objects.requireNonNull(bogen, "bogen");
        Objects.requireNonNull(geschlecht, "geschlecht");
        Altersklasse ak = geburtsdatum == null
                ? Altersklasse.HERREN
                : altersklasse(alterImSportjahr(geburtsdatum, stichtag));
        Geschlecht g = (jungeKlassenGemischt && ak.standardGemischt()) ? Geschlecht.GEMISCHT : geschlecht;
        return new Klassenschluessel(bogen, ak, g);
    }

    /**
     * Prüft, ob ein Schütze laut Alter in einer gemeldeten Altersklasse starten darf.
     * Ältere dürfen in Herren/Damen starten (Handbuch 18.1: obere Grenze 99).
     */
    public static boolean alterPasstZuKlasse(int alter, Altersklasse gemeldet) {
        if (gemeldet == Altersklasse.HERREN) return alter >= Altersklasse.HERREN.vonAlter();
        return gemeldet.passt(alter);
    }
}
