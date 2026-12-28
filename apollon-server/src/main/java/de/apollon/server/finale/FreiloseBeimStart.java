package de.apollon.server.finale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Repariert beim Start Finalbäume aus älteren Versionen, die an einem fehlenden Gegner hängen
 * ({@link FinaleService#freiloseErgaenzen}). Läuft auch nach dem Zurückspielen einer Sicherung, weil Apollon dann neu startet.
 */
@Component
class FreiloseBeimStart implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(FreiloseBeimStart.class);

    private final FinaleService finale;

    FreiloseBeimStart(FinaleService finale) {
        this.finale = finale;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (long turnier : finale.offeneTurniereMitFinale()) {
            try {
                finale.freiloseErgaenzen(turnier);
            } catch (RuntimeException e) {
                // Ein Turnier darf den Start nicht verhindern
                LOG.warn("Die Freilose im Finale von Turnier {} ließen sich nicht ergänzen.", turnier, e);
            }
        }
    }
}
