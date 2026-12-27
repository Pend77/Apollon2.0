package de.apollon.domain.klassen;

import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerksdefinition;

import java.util.Collection;
import java.util.Optional;

/**
 * Wohin wechseln die Schützen einer Klasse, die wegen zu weniger Meldungen nicht angeboten wird (04 Nr. 63)?
 * Die Reihenfolge der Altersgruppen nennt das Regelwerk ({@link Regelwerksdefinition#aufstieg}): DSB SpO 0.7.1.1,
 * DBSV WKO 1.11.3, World Archery Book 2 4.2, DFBV 4.2 bis 4.6. Der Bogen bleibt immer derselbe.
 */
public final class Klassenaufstieg {

    private Klassenaufstieg() {
    }

    /** Ob das Regelwerk für diese Klasse überhaupt eine höhere nennt. */
    public static boolean geregelt(Regelwerksdefinition r, Klassenkennung klasse) {
        return !r.aufstieg(klasse.altersgruppe()).isEmpty();
    }

    /**
     * @param person    Geschlecht des Schützen, entscheidet beim Wechsel aus einer gemischten in eine getrennte Klasse
     * @param angeboten Klassen des Turniers
     * @return die nächsthöhere angebotene Klasse, leer ohne Regel oder wenn keine davon angeboten wird
     */
    public static Optional<Klassenkennung> ziel(Regelwerksdefinition r, Klassenkennung klasse, Geschlecht person,
                                                Collection<Klassenkennung> angeboten) {
        for (String altersgruppe : r.aufstieg(klasse.altersgruppe())) {
            for (Geschlecht g : new Geschlecht[]{person, Geschlecht.GEMISCHT}) {
                Klassenkennung k = new Klassenkennung(klasse.bogenklasse(), altersgruppe, g);
                if (angeboten.contains(k)) return Optional.of(k);
            }
        }
        return Optional.empty();
    }
}
