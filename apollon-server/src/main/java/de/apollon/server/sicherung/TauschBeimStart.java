package de.apollon.server.sicherung;

import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Tauscht eine vorgemerkte Sicherung, sobald die Einstellungen gelesen sind und bevor die Datenbank geöffnet wird.
 * {@code ApollonApplication} meldet ihn bei jedem Start an, beim ersten und beim Neustart.
 */
public class TauschBeimStart implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

    private Path datenverzeichnis;
    private Tausch.Ergebnis ergebnis;

    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
        String d = event.getEnvironment().getProperty("apollon.datenverzeichnis");
        if (d == null) return;
        datenverzeichnis = Path.of(d).toAbsolutePath();
        ergebnis = Tausch.fuehreAus(datenverzeichnis).orElse(null);
    }

    public Path datenverzeichnis() {
        return datenverzeichnis;
    }

    /** Die alte Datei, wenn in diesem Start getauscht wurde. */
    public Optional<Path> alteDatei() {
        return Optional.ofNullable(ergebnis).map(Tausch.Ergebnis::alteDatei);
    }
}
