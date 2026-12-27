package de.apollon.server.upload;

import de.apollon.server.upload.FtpVersand.Ziel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.KeyStore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Hochladen gegen einen eigenen Server auf diesem Rechner (14 M16). */
class FtpVersandTest {

    @TempDir
    static Path ordner;
    private static KeyStore gut;
    private static KeyStore fremd;

    @BeforeAll
    static void zertifikate() throws Exception {
        gut = FtpTestserver.zertifikat(ordner, "localhost");
        fremd = FtpTestserver.zertifikat(ordner, "anderer.example");
    }

    private static final byte[] INHALT = "<p>Ärmel 281</p>".getBytes(StandardCharsets.UTF_8);

    private static Ziel ziel(FtpTestserver s, boolean sicher, String passwort, String ordner) {
        return new Ziel("localhost", s.port(), sicher, "verein", passwort, ordner);
    }

    @Test
    void verschluesseltMitGeprueftemZertifikat() throws Exception {
        try (FtpTestserver s = new FtpTestserver(FtpTestserver.server(gut))) {
            var vertraut = FtpTestserver.vertraut(gut);
            new FtpVersand(() -> vertraut).senden(ziel(s, true, "geheim-ü", "/htdocs/bogen"), "liste.html", INHALT);
            assertThat(s.dateien).containsEntry("/htdocs/bogen/liste.html", "<p>Ärmel 281</p>");
            assertThat(s.befehle).contains("*USER verein", "*PASS geheim-ü", "*PROT P").doesNotContain("USER verein");
        }
    }

    /** Fremdes Zertifikat, falscher Name und Server ohne Verschlüsselung: Das Passwort geht nie hinaus. */
    @Test
    void ohneSichereVerbindungKeinPasswort() throws Exception {
        var vertrautGut = FtpTestserver.vertraut(gut);
        var vertrautFremd = FtpTestserver.vertraut(fremd);
        try (FtpTestserver unbekannt = new FtpTestserver(FtpTestserver.server(fremd)); FtpTestserver ohne = new FtpTestserver(null)) {
            assertThatThrownBy(() -> new FtpVersand(() -> vertrautGut).senden(ziel(unbekannt, true, "geheim-ü", null), "a.html", INHALT))
                    .isInstanceOf(UploadFehler.class).hasMessageContaining("Das Passwort wurde nicht gesendet");
            assertThatThrownBy(() -> new FtpVersand(() -> vertrautFremd).senden(ziel(unbekannt, true, "geheim-ü", null), "a.html", INHALT))
                    .as("Zertifikat gilt, aber für einen anderen Namen").hasMessageContaining("Das Passwort wurde nicht gesendet");
            assertThatThrownBy(() -> new FtpVersand(() -> vertrautGut).senden(ziel(ohne, true, "geheim-ü", null), "a.html", INHALT))
                    .hasMessageContaining("Das Passwort wurde nicht gesendet");
            assertThat(unbekannt.befehle).noneMatch(b -> b.contains("PASS") || b.contains("USER"));
            assertThat(ohne.befehle).noneMatch(b -> b.contains("PASS") || b.contains("USER"));
        }
    }

    @Test
    void verstaendlicheFehler() throws Exception {
        int zu;
        try (FtpTestserver s = new FtpTestserver(null)) {
            zu = s.port();
            FtpVersand v = new FtpVersand();
            assertThatThrownBy(() -> v.senden(ziel(s, false, "falsch", null), null, null)).hasMessageContaining("Benutzername und Passwort").hasMessageNotContaining("falsch");
            assertThatThrownBy(() -> v.senden(ziel(s, false, "geheim-ü", "/gibtsnicht"), null, null)).hasMessageContaining("Den Ordner /gibtsnicht gibt es");
        }
        assertThatThrownBy(() -> new FtpVersand().senden(new Ziel("127.0.0.1", zu, false, "a", "b", null), null, null)).hasMessageContaining("nicht erreichbar");
        assertThat(new Ziel("h", 21, true, "a", "geheim", null).toString()).doesNotContain("geheim");
    }
}
