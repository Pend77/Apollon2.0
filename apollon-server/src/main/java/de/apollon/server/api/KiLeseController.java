package de.apollon.server.api;

import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.rekord.Rekordebene;
import de.apollon.domain.rekord.Rekordliste;
import de.apollon.server.abschluss.LimitzahlService;
import de.apollon.server.ki.Anbieter;
import de.apollon.server.ki.Dokument;
import de.apollon.server.ki.KiLesen;
import de.apollon.server.ki.KiLesen.Gelesen;
import de.apollon.server.rekord.RekordService;
import de.apollon.server.teilnehmer.TeilnehmerService;
import de.apollon.server.vorlage.VorlageService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * Dokumente mit der KI lesen (07 Aufgabe I2). Jeder Aufruf liefert nur eine Vorschau, gespeichert wird über die
 * gewohnten Wege nach Bestätigung. Nur am Laptop. {@code zustimmung=true} bestätigt, dass ein Dokument mit Namen an
 * den Anbieter {@code anbieter} gehen darf. Ist inzwischen ein anderer eingestellt, geht nichts hinaus (11 L5 Punkt 5).
 */
@RestController
class KiLeseController {

    private final KiLesen lesen;

    KiLeseController(KiLesen lesen) {
        this.lesen = lesen;
    }

    /** W8: PDF oder Foto einer Limitliste. Die CSV in der Antwort nimmt die Vorschau der Limitzahlen wieder an. */
    @PostMapping("/api/turnier/{turnierId}/ki/limitzahlen")
    Gelesen<LimitzahlService.Vorschau> limitzahlen(@PathVariable long turnierId, @RequestParam("datei") MultipartFile datei)
            throws IOException {
        return lesen.limitzahlen(turnierId, Dokument.aus(datei.getBytes(), datei.getOriginalFilename()));
    }

    /** Stammdaten Rekorde: PDF einer Rekordliste. Vorgaben wie beim Einlesen einer Datei. */
    @PostMapping("/api/ki/rekorde")
    Gelesen<RekordService.Vorschau> rekorde(@RequestParam("datei") MultipartFile datei, @RequestParam String regelwerk,
                                            @RequestParam(required = false) String ebene,
                                            @RequestParam(required = false) String gebiet,
                                            @RequestParam(required = false) String runde,
                                            @RequestParam(required = false) Integer distanzen,
                                            @RequestParam(defaultValue = "false") boolean zustimmung,
                                            @RequestParam(required = false) Anbieter anbieter) throws IOException {
        var vorgabe = new Rekordliste.Vorgabe(enumWert(Regelwerk.class, regelwerk, "Das Regelwerk"),
                leer(ebene) ? null : enumWert(Rekordebene.class, ebene, "Die Ebene"),
                leer(gebiet) ? null : gebiet.trim(), leer(runde) ? null : runde, distanzen);
        return lesen.rekorde(Dokument.aus(datei.getBytes(), datei.getOriginalFilename()), vorgabe, zustimmung, anbieter);
    }

    /** W2: Meldung eines Vereins als Datei oder eingefügter Text (E-Mail). Die CSV in der Antwort nimmt der Import an. */
    @PostMapping("/api/turnier/{turnierId}/ki/meldung")
    Gelesen<List<TeilnehmerService.ImportZeile>> meldung(@PathVariable long turnierId,
                                                         @RequestParam(required = false) MultipartFile datei,
                                                         @RequestParam(required = false) String text,
                                                         @RequestParam(defaultValue = "false") boolean zustimmung,
                                            @RequestParam(required = false) Anbieter anbieter)
            throws IOException {
        return lesen.meldung(turnierId, dokument(datei, text, "E-Mail"), zustimmung, anbieter);
    }

    /** W1 Schritt 1: Ausschreibung als Datei oder Text, Antwort wie die Vorbelegung aus einer Vorlage. */
    @PostMapping("/api/ki/ausschreibung")
    VorlageService.Vorbelegung ausschreibung(@RequestParam(required = false) MultipartFile datei,
                                            @RequestParam(required = false) String text,
                                            @RequestParam(defaultValue = "false") boolean zustimmung,
                                            @RequestParam(required = false) Anbieter anbieter) throws IOException {
        return lesen.ausschreibung(dokument(datei, text, "Ausschreibung"), zustimmung, anbieter);
    }

    private static Dokument dokument(MultipartFile datei, String text, String name) throws IOException {
        if (datei != null && !datei.isEmpty()) return Dokument.aus(datei.getBytes(), datei.getOriginalFilename());
        if (text != null && !text.isBlank()) return Dokument.text(text, name);
        throw new IllegalArgumentException("Welches Dokument soll die KI lesen? Bitte eine Datei wählen oder den Text einfügen.");
    }

    private static boolean leer(String s) {
        return s == null || s.isBlank();
    }

    private static <E extends Enum<E>> E enumWert(Class<E> art, String schluessel, String was) {
        try {
            return Enum.valueOf(art, schluessel.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(was + " „" + schluessel + "“ ist unbekannt.");
        }
    }
}
