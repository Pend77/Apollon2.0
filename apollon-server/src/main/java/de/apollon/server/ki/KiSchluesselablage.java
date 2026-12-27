package de.apollon.server.ki;

import de.apollon.server.datei.Geheimdatei;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * Schlüssel der KI je Anbieter, außerhalb der Datenbank in {@code <datenverzeichnis>/ki-schluessel.properties}
 * (11 L5 Punkt 11, Entscheidung in 04 vom 26.12.2026). So enthält keine Sicherung einen Schlüssel, und beim
 * Zurückspielen bleibt der des Laptops. Die Datei wird erst als {@code .teil} geschrieben und dann umbenannt.
 * <p>
 * Läuft die Datenbank im Speicher (Tests), bleiben auch die Schlüssel nur im Speicher. So schreibt kein Test in einen
 * echten Ordner.
 */
@Component
public class KiSchluesselablage {

    /** Name der Datei im Datenverzeichnis. */
    public static final String DATEI = "ki-schluessel.properties";

    private static final String WAS = "den Schlüsseln der KI";

    private final Geheimdatei datei;

    public KiSchluesselablage(@Value("${apollon.datenverzeichnis}") String datenverzeichnis,
                              @Value("${spring.datasource.url:}") String datenbank) {
        this.datei = Geheimdatei.fuer(datenverzeichnis, datenbank, DATEI, WAS);
    }

    public String lesen(Anbieter a) {
        return datei.lesen(a.name());
    }

    /** @param schluessel null oder leer = löschen */
    public void setzen(Anbieter a, String schluessel) {
        datei.setzen(a.name(), schluessel);
    }

    /** Für die Migration V42, die den alten Schlüssel aus der Datenbank hierher legt. */
    public static void setzen(Path ordner, Anbieter a, String schluessel) {
        Geheimdatei.in(ordner.resolve(DATEI), WAS).setzen(a.name(), schluessel);
    }
}
