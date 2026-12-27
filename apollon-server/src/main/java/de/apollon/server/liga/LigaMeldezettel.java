package de.apollon.server.liga;

import de.apollon.domain.liga.Ligaregel;
import de.apollon.server.liga.LigaDaten.Begegnung;
import de.apollon.server.liga.LigaDaten.Mannschaft;
import de.apollon.server.liga.LigaDaten.Meldung;
import de.apollon.server.liga.LigaDaten.Seite;
import de.apollon.server.liga.LigaDaten.Status;
import de.apollon.server.liga.LigaDaten.Tag;
import de.apollon.server.liga.LigaDaten.Wettkampftag;
import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfSchrift;
import de.apollon.server.pdf.PdfZeichner;

import org.openpdf.text.Font;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static de.apollon.server.pdf.PdfZeichner.MM;

/**
 * Meldezettel (RSB-A 3.6, 19 M24 Teil 3): eine A4 Seite je Verein und Wettkampftag. Oben die Meldeliste, darunter je Match
 * zweimal derselbe kleine Zettel, einer für den Kampfrichter und einer für die Mannschaft. Die Mannschaft schneidet sie
 * auseinander und gibt vor jedem Match einen ab.
 */
final class LigaMeldezettel {

    /** Breite einer Scheckkarte. */
    private static final float BREITE = 85.6f * MM;
    private static final float HOEHE_MIN = 32 * MM;
    private static final float HOEHE_MAX = 36 * MM;
    /** So viele Schützen passen über die Zettel, sonst steht die Liste auf einer zweiten Seite. */
    private static final int LISTE_MAX = 14;
    /** Leere Zeilen für Schützen mit zusätzlicher Starterlaubnis (RSB-A 3.5). */
    private static final int LEERE = 2;
    private static final float ZEILE = 12.5f;
    private static final float RAND = 28;
    private static final float UNTEN = 34;
    private static final String HINWEIS = "Je Match drei Startnummern eintragen, höchstens eine mit A.";

    private LigaMeldezettel() {
    }

    /** @param mannschaft null = alle, nach Setzplatz */
    static byte[] erzeuge(PdfDokument.Kopf kopf, LigaLeser.Stand s, Wettkampftag w, Long mannschaft, LigaLeser leser) {
        if (w.begegnungen().isEmpty()) throw new IllegalArgumentException("Für diesen Wettkampftag gibt es noch keinen Spielplan.");
        List<Mannschaft> teams = w.setzliste().stream().map(Seite::id).filter(x -> mannschaft == null || mannschaft.equals(x)).map(s::mannschaft)
                .filter(m -> m.gestrichen() == null).toList();
        if (teams.isEmpty()) throw new IllegalArgumentException("Es gibt keinen Meldezettel zu drucken.");
        Map<Long, List<Long>> aufstellung = new HashMap<>();
        w.begegnungen().forEach(b -> aufstellung.put(b.id(), leser.aufstellung(b.id())));
        return PdfDokument.erzeugeDichteBlaetter(kopf, pdf -> {
            for (int i = 0; i < teams.size(); i++) {
                if (i > 0) pdf.neueSeite();
                seite(pdf, kopf, w, teams.get(i), aufstellung);
            }
        });
    }

    private static void seite(PdfDokument pdf, PdfDokument.Kopf kopf, Wettkampftag w, Mannschaft m, Map<Long, List<Long>> aufstellung) {
        List<Meldung> liste = new ArrayList<>(m.meldungen().stream().filter(x -> !x.gesperrt()).toList());
        int leer = liste.isEmpty() ? Ligaregel.MELDELISTE : LEERE;
        boolean eigeneSeite = liste.size() > LISTE_MAX;
        for (int i = 0; i < leer; i++) liste.add(null);
        pdf.fest((cb, blatt) -> {
            PdfZeichner z = new PdfZeichner(cb);
            float y = kopf(z, kopf, m.name(), blatt.getTop(), blatt.getWidth());
            if (eigeneSeite) {
                z.links("Die Liste der Schützen steht auf der nächsten Seite.", PdfSchrift.normal(9), 9, RAND, y, blatt.getWidth() - 2 * RAND);
                y -= ZEILE;
            } else y = liste(z, liste, y, blatt.getWidth(), liste.size() > 10 ? 3 : 2);
            z.links(HINWEIS, PdfSchrift.fett(9), 9, RAND, y, blatt.getWidth() - 2 * RAND);
            float oben = y - 7;
            float hoehe = Math.min(HOEHE_MAX, (oben - UNTEN) / Ligaregel.MATCHES);
            if (hoehe < HOEHE_MIN) throw new IllegalStateException("Die Meldezettel passen nicht auf die Seite.");
            zettel(z, w, m, aufstellung, oben, hoehe, (blatt.getWidth() - 2 * BREITE) / 2);
        });
        if (!eigeneSeite) return;
        pdf.neueSeite();
        pdf.fest((cb, blatt) -> {
            PdfZeichner z = new PdfZeichner(cb);
            float y = kopf(z, kopf, m.name(), blatt.getTop(), blatt.getWidth());
            y = liste(z, liste, y, blatt.getWidth(), 2);
            z.links(HINWEIS, PdfSchrift.fett(9), 9, RAND, y, blatt.getWidth() - 2 * RAND);
        });
    }

    /** Passt der ganze Name nicht, wird der Vorname abgekürzt. Das „(A)“ steht immer da, danach richtet sich die Aufstellung. */
    private static void name(PdfZeichner z, Meldung x, float links, float y, float breite) {
        Font f = PdfSchrift.normal(9.5f);
        String a = x.auslaender() ? " (A)" : "";
        float platz = breite - PdfZeichner.breite(a, PdfSchrift.fett(9.5f));
        String name = PdfZeichner.breite(x.name(), PdfSchrift.normal(9)) <= platz ? x.name() : x.vorname().charAt(0) + ". " + x.nachname();
        z.links(name, f, 9, links, y, platz);
        if (x.auslaender()) z.links(a, PdfSchrift.fett(9.5f), 9, links + Math.min(platz, PdfZeichner.breite(name, f)), y, breite);
    }

    /** @return Grundlinie der nächsten Zeile */
    private static float kopf(PdfZeichner z, PdfDokument.Kopf kopf, String verein, float oben, float seite) {
        float breite = seite - 2 * RAND;
        z.links(verein, PdfSchrift.fett(16), 10, RAND, oben - RAND - 12, breite);
        z.links(kopf.titel() + ", " + kopf.untertitel(), PdfSchrift.normal(10), 9, RAND, oben - RAND - 26, breite);
        return oben - RAND - 41;
    }

    /** Spaltenweise von oben nach unten, null ist eine leere Zeile zum Ausfüllen. */
    private static float liste(PdfZeichner z, List<Meldung> liste, float y, float seite, int spalten) {
        float breite = (seite - 2 * RAND) / spalten;
        int zeilen = (liste.size() + spalten - 1) / spalten;
        for (int i = 0; i < liste.size(); i++) {
            float x = RAND + i / zeilen * breite;
            float hier = y - i % zeilen * ZEILE;
            Meldung m = liste.get(i);
            if (m == null) {
                z.linie(x, hier - 1.5f, x + 24, hier - 1.5f);
                z.linie(x + 30, hier - 1.5f, x + breite - 12, hier - 1.5f);
            } else {
                z.links(String.valueOf(m.startnummer()), PdfSchrift.fett(9.5f), 9, x, hier, 26);
                name(z, m, x + 30, hier, breite - 42);
            }
        }
        return y - zeilen * ZEILE - 1;
    }

    private static void zettel(PdfZeichner z, Wettkampftag w, Mannschaft m, Map<Long, List<Long>> aufstellung, float oben, float hoehe, float links) {
        for (int match = 1; match <= Ligaregel.MATCHES; match++) {
            int nr = match;
            Begegnung b = w.begegnungen().stream().filter(x -> x.match() == nr && (ist(x.a(), m) || ist(x.b(), m))).findFirst().orElse(null);
            List<Integer> nummern = b == null ? List.of() : m.meldungen().stream().filter(x -> aufstellung.get(b.id()).contains(x.id())).map(Meldung::startnummer).toList();
            float y = oben - (match - 1) * hoehe;
            einZettel(z, w.tag(), m, b, match, nummern, "für den Kampfrichter", links, y, hoehe);
            einZettel(z, w.tag(), m, b, match, nummern, "für die Mannschaft", links + BREITE, y, hoehe);
        }
        for (int i = 0; i <= Ligaregel.MATCHES; i++) z.schnitt(links - 8, oben - i * hoehe, links + 2 * BREITE + 8, oben - i * hoehe);
        for (int i = 0; i <= 2; i++) z.schnitt(links + i * BREITE, oben, links + i * BREITE, oben - Ligaregel.MATCHES * hoehe);
    }

    private static boolean ist(Seite s, Mannschaft m) {
        return s != null && s.id() == m.id();
    }

    private static void einZettel(PdfZeichner z, Tag tag, Mannschaft m, Begegnung b, int match, List<Integer> nummern, String fuer, float x, float oben, float hoehe) {
        float innen = 8;
        float breite = BREITE - 2 * innen;
        float li = x + innen;
        float re = x + BREITE - innen;
        if (b == null || b.status() == Status.SPIELFREI || b.status() == Status.GESTRICHEN) {
            z.links("Match " + match + (b != null && b.status() == Status.GESTRICHEN ? ", entfällt" : ", spielfrei"), PdfSchrift.fett(15), 9, li, oben - 19, breite);
            return;
        }
        boolean a = ist(b.a(), m);
        z.links("Match " + match, PdfSchrift.fett(15), 9, li, oben - 19, 70);
        z.links("Scheibe " + (b.scheibe() + (a ? 0 : 1)), PdfSchrift.fett(11), 9, li + 72, oben - 19, 60);
        z.rechts(fuer, PdfSchrift.grau(8), 7, re, oben - 19, 88);
        z.links(m.name(), PdfSchrift.fett(10), 7, li, oben - 33, breite);
        z.links("gegen " + (a ? b.b() : b.a()).name(), PdfSchrift.normal(9), 7, li, oben - 44, breite);
        float unten = oben - hoehe + 6;
        float kasten = 42;
        float hoch = oben - 50 - unten;
        for (int i = 0; i < Ligaregel.SCHUETZEN; i++) {
            float kx = li + i * (kasten + 4);
            z.kasten(kx, unten, kasten, hoch);
            if (i < nummern.size()) z.mitte(String.valueOf(nummern.get(i)), PdfSchrift.fett(20), 9, kx + kasten / 2, unten + hoch / 2 - 7, kasten - 4);
            else z.links("Nr.", PdfSchrift.grau(6), 6, kx + 3, unten + hoch - 8, 20);
        }
        float ux = li + 3 * (kasten + 4) + 4;
        z.links(tag.nummer() + ". Wettkampftag", PdfSchrift.normal(8), 7, ux, oben - 57, re - ux);
        z.linie(ux, unten + 9, re, unten + 9);
        z.links("Mannschaftsführer", PdfSchrift.grau(7), 6, ux, unten + 1, re - ux);
    }
}
