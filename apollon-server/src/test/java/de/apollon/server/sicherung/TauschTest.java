package de.apollon.server.sicherung;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tausch beim Start (14 M1 Punkt 5), auch nach einem Abbruch mittendrin. */
class TauschTest {

    @TempDir
    Path daten;

    private String bereite(String inhaltNeu, String inhaltAktiv) throws Exception {
        String kennung = UUID.randomUUID().toString();
        Path ordner = Files.createDirectories(daten.resolve(Tausch.ORDNER).resolve(kennung));
        if (inhaltNeu != null) Files.writeString(ordner.resolve(Sicherungsdatei.DATENBANK), inhaltNeu);
        if (inhaltAktiv != null) Files.writeString(daten.resolve(Sicherungsdatei.DATENBANK), inhaltAktiv);
        return kennung;
    }

    private Path aktiv() {
        return daten.resolve(Sicherungsdatei.DATENBANK);
    }

    @Test
    void ohneVormerkungPassiertNichts() throws Exception {
        bereite("neu", "alt");
        assertThat(Tausch.fuehreAus(daten)).isEmpty();
        assertThat(Files.readString(aktiv())).isEqualTo("alt");
    }

    @Test
    void tauschtUndBehaeltDenAltenStand() throws Exception {
        String kennung = bereite("neu", "alt");
        Tausch.vormerken(daten, kennung);
        assertThat(Tausch.vorgemerkt(daten)).isTrue();

        var e = Tausch.fuehreAus(daten).orElseThrow();

        assertThat(e.fehler()).isNull();
        assertThat(Files.readString(aktiv())).isEqualTo("neu");
        assertThat(Files.readString(e.alteDatei())).isEqualTo("alt");
        assertThat(e.alteDatei().getFileName().toString()).startsWith("apollon.mv.db.alt-");
        assertThat(Tausch.vorgemerkt(daten)).isFalse();
        assertThat(daten.resolve(Tausch.ORDNER).resolve(kennung)).doesNotExist();
    }

    @Test
    void stromausfallNachDerErstenUmbenennung() throws Exception {
        // Die alte Datei ist schon weg, die neue noch nicht an ihrem Platz
        String kennung = bereite("neu", null);
        Files.writeString(daten.resolve("apollon.mv.db.alt-2026-12-26_10-00-00"), "alt");
        Tausch.vormerken(daten, kennung);

        Tausch.fuehreAus(daten);

        assertThat(Files.readString(aktiv())).isEqualTo("neu");
        assertThat(Files.readString(daten.resolve("apollon.mv.db.alt-2026-12-26_10-00-00"))).isEqualTo("alt");
        assertThat(Tausch.vorgemerkt(daten)).isFalse();
    }

    @Test
    void stromausfallVorDemLoeschenDerVormerkung() throws Exception {
        // Beide Umbenennungen sind fertig, nur die Vormerkung steht noch
        String kennung = bereite("neu", "alt");
        Tausch.vormerken(daten, kennung);
        Files.move(aktiv(), daten.resolve("apollon.mv.db.alt-x"));
        Files.move(daten.resolve(Tausch.ORDNER).resolve(kennung).resolve(Sicherungsdatei.DATENBANK), aktiv());

        Tausch.fuehreAus(daten);

        assertThat(Files.readString(aktiv())).isEqualTo("neu");
        assertThat(Tausch.vorgemerkt(daten)).isFalse();
    }

    @Test
    void ohneDatenbankUndOhneSicherungKommtDerLetzteAlteStand() throws Exception {
        String kennung = bereite("neu", null);
        Tausch.vormerken(daten, kennung);
        Files.delete(daten.resolve(Tausch.ORDNER).resolve(kennung).resolve(Sicherungsdatei.DATENBANK));
        Files.writeString(daten.resolve("apollon.mv.db.alt-2026-12-26_09-00-00"), "älter");
        Files.writeString(daten.resolve("apollon.mv.db.alt-2026-12-26_10-00-00"), "alt");

        Tausch.fuehreAus(daten);

        assertThat(Files.readString(aktiv())).isEqualTo("alt");
    }

    @Test
    void rueckgaengigHoltDenVorigenStand() throws Exception {
        String kennung = bereite("neu", "alt");
        Tausch.vormerken(daten, kennung);
        var e = Tausch.fuehreAus(daten).orElseThrow();

        Tausch.rueckgaengig(daten, e.alteDatei());

        assertThat(Files.readString(aktiv())).isEqualTo("alt");
        assertThat(Tausch.letztes().orElseThrow().fehler()).contains("vorige Stand ist wieder da");
    }

    @Test
    void vormerkenNurMitGepruefterSicherung() throws Exception {
        assertThatThrownBy(() -> Tausch.vormerken(daten, "../../etwas")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Tausch.vormerken(daten, UUID.randomUUID().toString()))
                .hasMessageContaining("nicht mehr da");
        assertThat(Tausch.vorgemerkt(daten)).isFalse();
    }
}
