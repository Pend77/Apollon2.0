package de.apollon.domain.zettel;

/**
 * Status eines Ergebnisses (07_Neue_Anforderungen D1). Der unterschriebene Papierzettel ist das führende Dokument,
 * das elektronische Ergebnis ist nur vorläufig (WA Book 3, 12.1.1, DBSV WKO 1.6.7, DSB SpO 6.3.6.1.6).
 * Ohne beide Unterschriften wird ein Ergebnis nie amtlich (04_Offene_Fragen Nr. 37).
 */
public enum Ergebnisstatus {
    /** Nur elektronisch erfasst (Tablet oder Pfeileingabe). */
    VORLAEUFIG("vorläufig"),
    /** Zettel im Büro erfasst, aber mindestens eine Unterschrift fehlt. */
    ZETTEL_ERFASST("Unterschrift fehlt"),
    /** Zettel erfasst, von Schütze und Schreiber unterschrieben. Nur dieses Ergebnis zählt für Stechen und Finale. */
    AMTLICH("amtlich"),
    /** Zettel fehlt oder ist nicht unterschrieben und das Büro hat das festgehalten. Das Ergebnis zählt nicht. */
    BEANSTANDET("beanstandet");

    private final String bezeichnung;

    Ergebnisstatus(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() {
        return bezeichnung;
    }

    /**
     * @param zettelErfasst Zettel im Büro abgetippt (oder Summen am Laptop vom Papier übertragen)
     * @param schuetze      „Schütze hat unterschrieben“
     * @param schreiber     „Schreiber hat unterschrieben“
     * @param beanstandet   vom Büro als fehlend oder nicht unterschrieben festgehalten
     */
    public static Ergebnisstatus ermittle(boolean zettelErfasst, boolean schuetze, boolean schreiber, boolean beanstandet) {
        if (beanstandet) return BEANSTANDET;
        if (!zettelErfasst) return VORLAEUFIG;
        return schuetze && schreiber ? AMTLICH : ZETTEL_ERFASST;
    }

    /** Das Büro hat über das Ergebnis entschieden: es zählt (amtlich) oder es zählt nicht (beanstandet). */
    public boolean entschieden() {
        return this == AMTLICH || this == BEANSTANDET;
    }
}
