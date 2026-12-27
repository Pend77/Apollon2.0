package de.apollon.server.stamm;

import de.apollon.server.sicherung.ZurueckspielService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Sichert vor dem Zusammenführen, denn danach gibt es kein Zurück (14 M4 Punkt 4). */
@Component
class Stammsicherung {

    private final ZurueckspielService sicherung;
    private final boolean aktiv;

    Stammsicherung(ZurueckspielService sicherung, @Value("${spring.datasource.url}") String url) {
        this.sicherung = sicherung;
        this.aktiv = !url.contains(":mem:");
    }

    /** Ohne Sicherung wird nicht zusammengeführt. @return Dateiname, null bei Datenbank im Speicher (Tests) */
    String vorher() {
        if (!aktiv) return null;
        try {
            return sicherung.sichern("vor-zusammenfuehren").getFileName().toString();
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("Vor dem Zusammenführen konnte nicht gesichert werden. Es wurde nichts geändert. "
                    + "Ist auf dem Laptop noch genug Platz?", e);
        }
    }
}
