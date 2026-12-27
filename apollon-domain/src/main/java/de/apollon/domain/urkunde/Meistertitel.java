package de.apollon.domain.urkunde;

import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;

import java.util.Optional;

/**
 * Meistertitel für die Urkunde. SpO 0.14.1: „Bei den Meisterschaften des DSB erhalten die besten Schützen einer Klasse den
 * Titel ‚Meister‘ mit Nennung der Wettkampfklasse, z. B. Vereinsmeister Jugendklasse, Bezirksmeister Herren I. Bei der
 * Herren- und Damenklasse entfällt die Nennung der Wettkampfklasse.“
 */
public final class Meistertitel {

    private Meistertitel() {
    }

    /**
     * Titel des Ersten im Einzel. Leer bei anderen Regelwerken, ohne Meisterschaft und für alle weiteren Plätze. Für
     * Mannschaften nennt die SpO keinen Titel.
     *
     * @param ebene null = keine Meisterschaft
     */
    public static Optional<String> einzel(Regelwerk regelwerk, Ebene ebene, Klassenkennung klasse, String klassenname, int platz) {
        if (regelwerk != Regelwerk.DSB || ebene == null || platz != 1) return Optional.empty();
        boolean frau = klasse.geschlecht() == Geschlecht.WEIBLICH;
        String titel = switch (ebene) {
            case VEREIN -> "Vereinsmeister";
            case KREIS -> "Kreismeister";
            case BEZIRK -> "Bezirksmeister";
            case LAND -> "Landesmeister";
            case DEUTSCH -> frau ? "Deutsche Meister" : "Deutscher Meister";
        } + (frau ? "in" : "");
        // Damen und Herren haben beim DSB dieselbe Altersgruppe, das Geschlecht unterscheidet sie
        return Optional.of("HERREN".equals(klasse.altersgruppe()) ? titel : titel + " " + klassenname);
    }
}
