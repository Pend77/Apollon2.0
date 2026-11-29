package de.apollon.domain.klassen;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;

import java.util.ArrayList;
import java.util.List;

/**
 * Vorschlag aller Klassen für Wizard 1 Schritt 5. Der Anfänger wählt nur ab.
 * Reihenfolge: Bogenart, Altersklasse, männlich vor weiblich.
 * Nur Bogenarten, die die SpO für den Turniertyp ausschreibt.
 */
public final class KlassenKatalog {

    private KlassenKatalog() {
    }

    /** @param nurNational true bei Meisterschaften: Schüler C wird weggelassen */
    public static List<Klassenschluessel> standard(Turniertyp typ, boolean nurNational) {
        List<Klassenschluessel> out = new ArrayList<>();
        for (Bogenart b : Bogenart.values()) {
            if (!b.angeboten(typ)) continue;
            for (Altersklasse ak : Altersklasse.values()) {
                if (nurNational && !ak.national()) continue;
                if (ak.standardGemischt()) {
                    out.add(new Klassenschluessel(b, ak, Geschlecht.GEMISCHT));
                } else {
                    out.add(new Klassenschluessel(b, ak, Geschlecht.MAENNLICH));
                    out.add(new Klassenschluessel(b, ak, Geschlecht.WEIBLICH));
                }
            }
        }
        return out;
    }

    public static List<Klassenschluessel> standard(Turniertyp typ) {
        return standard(typ, false);
    }
}
