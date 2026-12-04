package de.apollon.domain.wertung;

import java.util.List;

/**
 * Ein Gleichstand, den der Wizard "Gleichstände klären" dem Benutzer vorlegt.
 *
 * @param plaetze beim Stechen die Zahl der freien Finalplätze, um die gestochen wird. Beim Los 0.
 */
public record Gleichstandsfall(Art art, List<Wertungseintrag> beteiligte, boolean erledigt, int plaetze) {

    public Gleichstandsfall(Art art, List<Wertungseintrag> beteiligte, boolean erledigt) {
        this(art, beteiligte, erledigt, 0);
    }

    public enum Art {
        /** Gleiche Ringzahl an der Grenze zum Finaleinzug. Wird geschossen. */
        STECHEN,
        /** Vollständig gleiche Werte. Wird gelost. */
        LOS,
        /**
         * Vollständig gleiche Werte bei einem Regelwerk mit K.O.-Runde (DFBV 7.2). Wird geschossen und wie ein Stechen
         * eingetragen. Das Ergebnis zählt in der Rangliste nach allen Zählern.
         */
        KO_RUNDE
    }
}
