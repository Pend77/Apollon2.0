package de.apollon.domain.finale;

/**
 * Status eines Finalmatches (07_Neue_Anforderungen D3). Wie in der Qualifikation (D1) ist der unterschriebene
 * Finalzettel führend. Amtlich ist ein Match erst, wenn sein Zettel erfasst ist und beide Seiten und der Schreiber
 * (oder Kampfrichter) unterschrieben haben (04_Offene_Fragen Nr. 37 und 38, Fuß des Finalzettels aus D2).
 * Der Status wird immer gerechnet, nie gespeichert.
 */
public enum Matchstatus {
    /** Gegner stehen noch nicht fest oder es ist noch kein Pfeil eingetragen. */
    OFFEN("offen"),
    /** Es ist geschossen, aber noch nicht entschieden. */
    LAEUFT("läuft"),
    /** Elektronisch entschieden, der Zettel ist noch nicht erfasst. */
    VORLAEUFIG("vorläufig"),
    /** Zettel erfasst und entschieden, mindestens eine Unterschrift fehlt. */
    ZETTEL_ERFASST("Unterschrift fehlt"),
    /** Zettel erfasst und von allen unterschrieben. Nur dann darf die nächste Runde beginnen. */
    AMTLICH("amtlich"),
    /** Zettel fehlt oder ist nicht unterschrieben und das Büro hat das festgehalten. */
    BEANSTANDET("beanstandet");

    private final String bezeichnung;

    Matchstatus(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() {
        return bezeichnung;
    }

    /**
     * @param bereit        beide Gegner stehen fest
     * @param freilos       es wird nicht geschossen: Freilos der ersten Runde, entfallenes Match oder nicht angetretener
     *                      Gegner. Das ist sofort amtlich. Freilose späterer Runden siehe {@link #freilos}
     * @param begonnen      mindestens ein Pfeil oder eine Passe ist eingetragen
     * @param entschieden   der Sieger steht nach der gültigen Quelle fest
     * @param zettelErfasst der Finalzettel ist im Büro erfasst (oder die Summen sind vom Papier übertragen)
     * @param unterschriftA Schütze oder Mannschaftsführer A hat unterschrieben
     * @param unterschriftB Schütze oder Mannschaftsführer B hat unterschrieben
     * @param schreiber     Schreiber oder Kampfrichter hat unterschrieben
     * @param beanstandet   vom Büro als fehlend oder nicht unterschrieben festgehalten
     */
    public static Matchstatus ermittle(boolean bereit, boolean freilos, boolean begonnen, boolean entschieden,
                                       boolean zettelErfasst, boolean unterschriftA, boolean unterschriftB,
                                       boolean schreiber, boolean beanstandet) {
        if (freilos) return AMTLICH;
        if (!bereit) return OFFEN;
        if (beanstandet) return BEANSTANDET;
        if (!entschieden) return begonnen ? LAEUFT : OFFEN;
        if (!zettelErfasst) return VORLAEUFIG;
        return unterschriftA && unterschriftB && schreiber ? AMTLICH : ZETTEL_ERFASST;
    }

    /**
     * Status eines Freiloses: so amtlich wie das Match, aus dem der Vorhandene kommt. Der Dritte ohne Gegner steht also
     * vorläufig da, bis der Zettel seines Halbfinales unterschrieben ist.
     *
     * @param herkunft Status dieses Matches, null in der ersten Runde
     * @param besetzt  der Vorhandene steht schon fest
     */
    public static Matchstatus freilos(Matchstatus herkunft, boolean besetzt) {
        if (!besetzt) return OFFEN;
        return herkunft == null || herkunft.amtlich() ? AMTLICH : VORLAEUFIG;
    }

    public boolean amtlich() {
        return this == AMTLICH;
    }
}
