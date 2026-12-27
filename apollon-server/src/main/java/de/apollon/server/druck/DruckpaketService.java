package de.apollon.server.druck;

import de.apollon.server.druck.DruckService.Dokument;
import de.apollon.server.druck.DruckService.Druckdaten;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Alle Unterlagen als ZIP (14 M10). Bei Meisterschaften dazu je Verein und je Landesverband eigene Dateien, benannt wie
 * im alten Apollon ({@code RH_3124_startkarte.pdf}). Fehlt die Vereinsnummer, steht der Vereinsname im Dateinamen.
 */
@Service
@Transactional(readOnly = true)
public class DruckpaketService {

    private final DruckService druck;
    private final ListenPdf listen;
    private final SchiesszettelPdf zettel;
    private final VereinsunterlagenPdf vereine;
    private final QrCodesPdf qrcodes;
    private final AuflagenplanPdf auflagenplan;

    public DruckpaketService(DruckService druck, ListenPdf listen, SchiesszettelPdf zettel, VereinsunterlagenPdf vereine,
                             QrCodesPdf qrcodes, AuflagenplanPdf auflagenplan) {
        this.druck = druck;
        this.listen = listen;
        this.zettel = zettel;
        this.vereine = vereine;
        this.qrcodes = qrcodes;
        this.auflagenplan = auflagenplan;
    }

    public String dateiname(long turnierId) {
        return Dateiname.sauber("Unterlagen " + druck.daten(turnierId).turnier().name()) + ".zip";
    }

    public byte[] erzeuge(long turnierId, boolean papier, String basis) {
        Druckdaten d = druck.daten(turnierId);
        if (d.teilnehmer().isEmpty()) throw new IllegalArgumentException("Es ist noch niemand gemeldet, darum gibt es noch nichts zu drucken.");
        boolean geplant = d.teilnehmer().stream().anyMatch(p -> p.scheibe() != null);
        ByteArrayOutputStream puffer = new ByteArrayOutputStream();
        try (Paket zip = new Paket(puffer)) {
            for (DruckService.DokumentDaten x : d.dokumente()) {
                switch (Dokument.valueOf(x.schluessel())) {
                    case STARTLISTE -> zip.datei("Startliste_gesamt", () -> listen.startliste(turnierId));
                    case ALPHABETISCH -> zip.datei("Teilnehmerliste", () -> listen.alphabetisch(turnierId));
                    case VEREINSLISTE -> zip.datei("Vereinsliste", () -> listen.vereinsliste(turnierId));
                    case MANNSCHAFTEN -> zip.datei("Mannschaftsliste", () -> listen.mannschaftsliste(turnierId));
                    case SCHIESSZETTEL -> {
                        if (geplant) zip.datei("Schiesszettel", () -> zettel.erzeuge(turnierId, papier, basis));
                    }
                    case AUFLAGENPLAN -> {
                        if (geplant) zip.datei("Auflagenplan", () -> auflagenplan.erzeuge(turnierId));
                    }
                    case QRCODES -> {
                        if (geplant) zip.datei("QR-Codes", () -> qrcodes.erzeuge(turnierId, basis));
                    }
                    case STARTKARTEN -> ListenPdf.vereine(d).forEach(v ->
                            zip.datei("Startkarten/" + v.dateianfang() + "_startkarte", () -> vereine.startkarten(turnierId, v.name())));
                    case EINLADUNG -> ListenPdf.vereine(d).forEach(v ->
                            zip.datei("Vereinseinladung/" + v.dateianfang() + "_vereinseinladung", () -> vereine.einladung(turnierId, v.name())));
                    case STARTGELD -> ListenPdf.vereine(d).forEach(v ->
                            zip.datei("Startgeld/" + v.dateianfang() + "_startgeld", () -> vereine.startgeld(turnierId, v.name())));
                    case VERBANDSLISTE -> ListenPdf.verbaende(d).forEach(v ->
                            zip.datei("Verbandsliste/" + v.dateianfang() + "_verbandsliste", () -> listen.verbandsliste(turnierId, v.schluessel())));
                    case ABRECHNUNG -> ListenPdf.verbaende(d).forEach(v ->
                            zip.datei("Landstartgeld/" + v.dateianfang() + "_Landstartgeld", () -> vereine.abrechnung(turnierId, v.schluessel())));
                    case FINALZETTEL -> { }
                }
            }
        }
        return puffer.toByteArray();
    }

    /** ZIP, das gleiche Namen zählt, statt mit einem Fehler abzubrechen. */
    private static final class Paket implements AutoCloseable {
        private final ZipOutputStream zip;
        private final Set<String> namen = new HashSet<>();

        Paket(ByteArrayOutputStream ziel) {
            zip = new ZipOutputStream(ziel, StandardCharsets.UTF_8);
        }

        void datei(String name, Supplier<byte[]> pdf) {
            String frei = name;
            // Windows unterscheidet nicht zwischen großen und kleinen Buchstaben
            for (int n = 2; !namen.add(frei.toLowerCase(java.util.Locale.ROOT)); n++) frei = name + "_" + n;
            try {
                zip.putNextEntry(new ZipEntry(frei + ".pdf"));
                zip.write(pdf.get());
                zip.closeEntry();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public void close() {
            try {
                zip.close();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
