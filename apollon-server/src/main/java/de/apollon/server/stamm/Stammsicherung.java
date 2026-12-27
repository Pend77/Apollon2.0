package de.apollon.server.stamm;

import de.apollon.server.sicherung.ZurueckspielService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Sichert vor dem Zusammenführen und vor dem Löschen einer Liga, denn danach gibt es kein Zurück (14 M4 Punkt 4, M21). */
@Component
public class Stammsicherung {

    private final ZurueckspielService sicherung;
    private final boolean aktiv;

    Stammsicherung(ZurueckspielService sicherung, @Value("${spring.datasource.url}") String url) {
        this.sicherung = sicherung;
        this.aktiv = !url.contains(":mem:");
    }

    String vorher() {
        return vorher("vor-zusammenfuehren", "Vor dem Zusammenführen");
    }

    /** Ohne Sicherung geht es nicht weiter. @return Dateiname, null bei Datenbank im Speicher (Tests) */
    public String vorher(String anlass, String wann) {
        if (!aktiv) return null;
        try {
            return sicherung.sichern(anlass).getFileName().toString();
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException(wann + " konnte nicht gesichert werden. Es wurde nichts geändert. "
                    + "Ist auf dem Laptop noch genug Platz?", e);
        }
    }
}
