package de.apollon.domain.klassen;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Ermittelt die Wettkampfklasse aus Bogen, Geschlecht und Geburtsdatum.
 * SpO 0.1.5 (Teil 0 S. 3): Das Sportjahr entspricht dem Kalenderjahr.
 * SpO 0.7.1 (S. 20): Alter = Sportjahr minus Geburtsjahr.
 * Das alte Apollon begann das Sportjahr im Oktober (Handbuch 18.1). Das gilt nach SpO nicht mehr und ist
 * nur noch als Einstellung "Klassen des folgenden Sportjahres" am Turnier möglich.
 */
public final class Klassenermittlung {

    private final boolean jungeKlassenGemischt;

    public Klassenermittlung(boolean jungeKlassenGemischt) {
        this.jungeKlassenGemischt = jungeKlassenGemischt;
    }

    public static Klassenermittlung standard() {
        return new Klassenermittlung(true);
    }

    /** SpO 0.1.5: Das Sportjahr ist das Kalenderjahr des Turniertags. */
    public static int sportjahr(LocalDate stichtag) {
        return stichtag.getYear();
    }

    /**
     * SpO 0.1.5: Landesverbände dürfen Meisterschaften unterhalb der Landesmeisterschaft bis zu drei Monate vor
     * Beginn des Sportjahres schießen lassen. Dann gelten schon die Klassen des folgenden Sportjahres.
     */
    public static int sportjahr(LocalDate stichtag, boolean folgendesSportjahr) {
        return sportjahr(stichtag) + (folgendesSportjahr ? 1 : 0);
    }

    /**
     * SpO 0.1.5 (Teil 0 S. 3): Nur Meisterschaften unterhalb der Landesmeisterschaft und höchstens drei Monate vor
     * Beginn des Sportjahres (Oktober bis Dezember) dürfen schon mit den Klassen des folgenden Sportjahres
     * geschossen werden. Das gilt für alle Turnierarten.
     *
     * @param ebene null, wenn das Turnier keine Meisterschaft ist
     */
    public static boolean folgendesSportjahrErlaubt(Ebene ebene, LocalDate datum) {
        return ebene != null && ebene.unterhalbLand() && datum != null && datum.getMonthValue() >= 10;
    }

    /** Vorschlag für Wizard 1: wenn es erlaubt ist ({@link #folgendesSportjahrErlaubt}), sonst nicht. */
    public static boolean folgendesSportjahrVorschlagen(Ebene ebene, LocalDate datum) {
        return folgendesSportjahrErlaubt(ebene, datum);
    }

    public static int alterImSportjahr(LocalDate geburtsdatum, int sportjahr) {
        return sportjahr - geburtsdatum.getYear();
    }

    public static Altersklasse altersklasse(int alter) {
        for (Altersklasse ak : Altersklasse.values()) {
            if (ak.passt(alter)) return ak;
        }
        return Altersklasse.HERREN;
    }

    public Klassenschluessel ermittle(Bogenart bogen, Geschlecht geschlecht, LocalDate geburtsdatum, LocalDate stichtag) {
        return ermittle(bogen, geschlecht, geburtsdatum, sportjahr(stichtag), null);
    }

    /**
     * @param hoehergemeldet Höhermeldung für dieses Sportjahr oder null. SpO 0.7.1.1: Sie geht der Altersregel vor,
     *                       wenn sie wirklich in eine leistungsstärkere Klasse führt.
     */
    public Klassenschluessel ermittle(Bogenart bogen, Geschlecht geschlecht, LocalDate geburtsdatum, int sportjahr,
                                      Altersklasse hoehergemeldet) {
        Objects.requireNonNull(bogen, "bogen");
        Objects.requireNonNull(geschlecht, "geschlecht");
        Altersklasse ak = geburtsdatum == null
                ? Altersklasse.HERREN
                : altersklasse(alterImSportjahr(geburtsdatum, sportjahr));
        if (hoehergemeldet != null && Hoehermeldung.istHoeher(ak, hoehergemeldet)) ak = hoehergemeldet;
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
