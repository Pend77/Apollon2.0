package de.apollon.server.liga;

import de.apollon.server.liga.LigaDaten.Kopf;
import de.apollon.server.liga.LigaDaten.Mannschaft;
import de.apollon.server.liga.LigaDaten.Meldung;
import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfSchrift;
import de.apollon.server.pdf.PdfZeichner;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Startnummern für den Köcher (RSB-A 3.4, 19 M24 Teil 4): vier Karten in A6 quer auf einem Blatt A4 quer. */
final class LigaStartnummern {

    private static final int JE_BLATT = 4;
    private static final float RAND = 26;

    private record Karte(Mannschaft mannschaft, Meldung schuetze) {
    }

    private LigaStartnummern() {
    }

    /**
     * @param mannschaft null = alle
     * @param meldung    nur dieser Schütze, z. B. nach einer Nachmeldung
     */
    static byte[] erzeuge(LigaLeser.Stand s, Long mannschaft, Long meldung) {
        List<Karte> karten = new ArrayList<>();
        for (Mannschaft m : s.mannschaften()) {
            if (mannschaft != null && mannschaft != m.id()) continue;
            for (Meldung x : m.meldungen()) {
                boolean dabei = meldung != null ? meldung == x.id() : !x.gesperrt() && (mannschaft != null || m.gestrichen() == null);
                if (dabei) karten.add(new Karte(m, x));
            }
        }
        if (karten.isEmpty()) throw new IllegalArgumentException("Es ist noch niemand gemeldet. Startnummern gibt es erst mit einer Meldeliste.");
        Kopf k = s.kopf();
        String liga = k.name().contains(k.saisonText()) ? k.name() : k.name() + ", Saison " + k.saisonText();
        return PdfDokument.erzeugeKarten(new PdfDokument.Kopf(k.name(), "Startnummern", null, LocalDateTime.now()), pdf -> {
            for (int i = 0; i < karten.size(); i++) {
                int platz = i % JE_BLATT;
                if (i > 0 && platz == 0) pdf.neueSeite();
                Karte karte = karten.get(i);
                pdf.fest((cb, blatt) -> {
                    PdfZeichner z = new PdfZeichner(cb);
                    float b = blatt.getWidth() / 2;
                    float h = blatt.getHeight() / 2;
                    if (platz == 0) {
                        z.schnitt(b, 0, b, 2 * h);
                        z.schnitt(0, h, 2 * b, h);
                    }
                    karte(z, karte, liga, platz % 2 * b, platz < 2 ? h : 0, b, h);
                });
            }
        });
    }

    private static void karte(PdfZeichner z, Karte k, String liga, float x, float y, float b, float h) {
        float mitte = x + b / 2;
        float breite = b - 2 * RAND;
        // Ziffern sind etwa 0,73 der Schriftgröße hoch, 240 füllt den Platz über den drei Textzeilen
        z.mitte(String.valueOf(k.schuetze().startnummer()), PdfSchrift.fett(240), 20, mitte, y + 98, breite);
        z.mitte(k.schuetze().name(), PdfSchrift.fett(24), 12, mitte, y + 64, breite);
        z.mitte(k.mannschaft().name(), PdfSchrift.normal(16), 9, mitte, y + 43, breite);
        z.mitte(liga, PdfSchrift.grau(11), 8, mitte, y + 25, breite);
    }
}
