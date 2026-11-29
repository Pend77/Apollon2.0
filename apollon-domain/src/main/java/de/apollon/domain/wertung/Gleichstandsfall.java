package de.apollon.domain.wertung;

import java.util.List;

/** Ein Gleichstand, den der Wizard "Gleichstände klären" dem Benutzer vorlegt. */
public record Gleichstandsfall(Art art, List<Wertungseintrag> beteiligte, boolean erledigt) {

    public enum Art {
        /** Gleiche Ringzahl an der Grenze zum Finaleinzug. Wird geschossen. */
        STECHEN,
        /** Vollständig gleiche Werte. Wird gelost. */
        LOS
    }
}
