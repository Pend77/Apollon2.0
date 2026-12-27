package de.apollon.server.druck;

import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.regelwerk.Eingabeart;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfSchrift;
import de.apollon.server.planung.ScheibenplanService;
import de.apollon.server.teilnehmer.Auflagen;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Durchgang;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.openpdf.text.Element;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Schießzettel als PDF (14 M10): ein Blatt A4 quer je Scheibe und Durchgang mit allen Positionen. Auf Papier zwei
 * Exemplare, eins für den Schreiber der Gruppe AB, eins für CD. Jede Reihe hat ein eigenes Feld für Summe und Gesamt
 * (04 Nr. 19), höchstens 3 Pfeile je Reihe. Bei „Treffer nach Pfeil“ steht je Ziel, welcher Pfeil traf und was er zählt.
 */
@Service
@Transactional(readOnly = true)
public class SchiesszettelPdf {

    private static final Color GRAU = new Color(242, 242, 242);
    /** Platz für die Zeilen der Tabelle in Punkt, wenn Kopf, Namen, Ergebnis und Unterschriften stehen. */
    private static final float HOEHE_ZEILEN = 265;

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;

    public SchiesszettelPdf(TurnierRepository turniere, TeilnehmerRepository teilnehmer) {
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
    }

    record Blatt(Durchgang startgruppe, int scheibe, int distanz, List<Teilnehmer> schuetzen, int positionen,
                 int exemplar, int exemplare) {
    }

    /**
     * @param papier Ergebnisse nur auf Papier, dann zwei Exemplare
     * @param basis  Adresse des Laptops im WLAN für den QR-Code (07 D5)
     */
    public byte[] erzeuge(long turnierId, boolean papier, String basis) {
        Turnier t = turnier(turnierId);
        List<Blatt> blaetter = blaetter(t, papier);
        if (blaetter.isEmpty()) {
            throw new IllegalArgumentException("Es hat noch niemand eine " + ScheibenplanService.wort(t) + ". Bitte zuerst den Scheibenplan erstellen.");
        }
        PdfDokument.Kopf kopf = new PdfDokument.Kopf("Schießzettel " + t.getName(), null, null, LocalDateTime.now());
        return PdfDokument.erzeugeQuerblaetter(kopf, pdf -> {
            for (int i = 0; i < blaetter.size(); i++) {
                if (i > 0) pdf.neueSeite();
                blatt(pdf, t, blaetter.get(i), basis);
            }
        });
    }

    public String dateiname(long turnierId) {
        return Dateiname.sauber("Schießzettel " + turnier(turnierId).getName()) + ".pdf";
    }

    List<Blatt> blaetter(Turnier t, boolean papier) {
        int exemplare = papier ? 2 : 1;
        List<Blatt> out = new ArrayList<>();
        List<Teilnehmer> alle = teilnehmer.alleImTurnier(t.getId()).stream()
                .filter(x -> !x.isAbmeldungEinzel() && x.getScheibe() != null).toList();
        for (Durchgang sg : t.getDurchgangsplan().stream().sorted(Comparator.comparingInt(Durchgang::getNummer)).toList()) {
            TreeMap<Integer, List<Teilnehmer>> scheiben = new TreeMap<>();
            alle.stream().filter(x -> x.getDurchgang() == sg.getNummer())
                    .forEach(x -> scheiben.computeIfAbsent(x.getScheibe(), k -> new ArrayList<>()).add(x));
            scheiben.forEach((scheibe, xs) -> {
                int distanzen = xs.stream().mapToInt(Auswertung::distanzen).max().orElse(1);
                for (int d = 1; d <= distanzen; d++) {
                    int distanz = d;
                    // Wer weniger Durchgänge schießt (z. B. Schüler C), steht nur auf den Blättern seiner Durchgänge
                    List<Teilnehmer> auf = xs.stream().filter(x -> Auswertung.distanzen(x) >= distanz).toList();
                    int positionen = Math.max("DREI_D".equals(t.getTyp().name()) ? 6 : 4,
                            auf.stream().filter(x -> x.getPosition() != null).mapToInt(x -> x.getPosition() - 'A' + 1).max().orElse(1));
                    for (int e = 1; e <= exemplare; e++) out.add(new Blatt(sg, scheibe, d, auf, positionen, e, exemplare));
                }
            });
        }
        return out;
    }

    /** Ziel des QR-Codes: Live-Ergebnisse der Klasse, bei mehreren Klassen auf dem Blatt alle (07 D5). */
    static String live(String basis, long turnierId, List<Teilnehmer> auf) {
        List<Integer> klassen = auf.stream().map(x -> x.getKlasse().getNummer()).distinct().toList();
        return basis + "/monitor/" + turnierId + (klassen.size() == 1 ? "?klasse=" + klassen.get(0) : "");
    }

    private static void blatt(PdfDokument pdf, Turnier t, Blatt b, String basis) {
        pdf.element(kopf(pdf, t, b, basis));
        PdfPTable spalten = new PdfPTable(b.positionen());
        spalten.setWidthPercentage(100);
        for (int i = 0; i < b.positionen(); i++) {
            char pos = (char) ('A' + i);
            Teilnehmer x = b.schuetzen().stream().filter(y -> Objects.equals(y.getPosition(), pos)).findFirst().orElse(null);
            // Freie Spalten bleiben für Nachmeldungen, sie bekommen das Raster des ersten Schützen
            Rundenvorgabe v = Auflagen.rundenvorgabe(x != null ? x : b.schuetzen().get(0)).distanz(b.distanz());
            PdfPCell c = new PdfPCell(schuetze(t, pos, x, v, b.positionen()));
            c.setBorder(Rectangle.NO_BORDER);
            c.setPaddingLeft(i == 0 ? 0 : 3.5f);
            c.setPaddingRight(i == b.positionen() - 1 ? 0 : 3.5f);
            spalten.addCell(c);
        }
        pdf.element(spalten);
        PdfPTable fuss = new PdfPTable(2);
        fuss.setWidthPercentage(100);
        fuss.setSpacingBefore(10);
        for (String s : List.of("Schreiber: ________________________________", "Unterschrift Schreiber: ________________________________")) {
            PdfPCell c = zelle(new Phrase(s, PdfSchrift.normal(10)), Element.ALIGN_LEFT);
            c.setBorder(Rectangle.NO_BORDER);
            fuss.addCell(c);
        }
        pdf.element(fuss);
    }

    private static PdfPTable kopf(PdfDokument pdf, Turnier t, Blatt b, String basis) {
        PdfPTable k = new PdfPTable(new float[]{5, 2, 2, 1.4f});
        k.setWidthPercentage(100);
        k.setSpacingAfter(6);
        PdfPCell titel = ohneRahmen();
        String name = b.startgruppe().getTitelZettel();
        titel.addElement(new Paragraph(name == null || name.isBlank() ? t.getName() : name, PdfSchrift.fett(14)));
        titel.addElement(new Paragraph(Druckzeiten.wann(b.startgruppe(), t), PdfSchrift.normal(10)));
        if (b.exemplare() > 1) {
            titel.addElement(new Paragraph("Blatt " + b.exemplar() + " von " + b.exemplare() + ", Schreiber "
                    + (b.exemplar() == 1 ? "AB" : "CD"), PdfSchrift.normal(10)));
        }
        k.addCell(titel);
        k.addCell(kasten(ScheibenplanService.wort(t), String.valueOf(b.scheibe())));
        k.addCell(kasten("Durchgang", String.valueOf(b.distanz())));
        PdfPTable qr = new PdfPTable(1);
        qr.addCell(pdf.qrZelle(live(basis, t.getId(), b.schuetzen()), 18));
        PdfPCell text = zelle(new Phrase("Live-Ergebnisse", PdfSchrift.normal(7)), Element.ALIGN_CENTER);
        text.setBorder(Rectangle.NO_BORDER);
        text.setPadding(0);
        qr.addCell(text);
        PdfPCell rechts = new PdfPCell(qr);
        rechts.setBorder(Rectangle.NO_BORDER);
        k.addCell(rechts);
        return k;
    }

    /** Beschriftete Zahl, groß genug, um sie im Vorbeigehen zu lesen. */
    private static PdfPCell kasten(String wort, String zahl) {
        PdfPTable innen = new PdfPTable(1);
        PdfPCell w = zelle(new Phrase(wort, PdfSchrift.normal(9)), Element.ALIGN_CENTER);
        w.setBorder(Rectangle.LEFT | Rectangle.RIGHT | Rectangle.TOP);
        w.setPaddingTop(3);
        innen.addCell(w);
        PdfPCell z = zelle(new Phrase(zahl, PdfSchrift.fett(24)), Element.ALIGN_CENTER);
        z.setBorder(Rectangle.LEFT | Rectangle.RIGHT | Rectangle.BOTTOM);
        z.setPaddingBottom(8);
        innen.addCell(z);
        PdfPCell c = new PdfPCell(innen);
        c.setBorder(Rectangle.NO_BORDER);
        c.setPaddingRight(8);
        return c;
    }

    private static PdfPTable schuetze(Turnier t, char pos, Teilnehmer x, Rundenvorgabe v, int positionen) {
        boolean treffer = v.eingabeart() == Eingabeart.TREFFER_NACH_PFEIL;
        // Bei Treffer nach Pfeil zählt je Ziel nur ein Pfeil, die Pfeilzahl der Vorgabe ist die Zahl der Ziele
        int zeilen = treffer ? v.pfeileProDistanz() : (int) Math.ceil(v.pfeileProDistanz() / (double) v.pfeileProPasse());
        int felder = treffer ? 2 : Math.min(3, v.pfeileProPasse());
        int reihen = treffer ? 1 : (int) Math.ceil(v.pfeileProPasse() / 3.0);
        float[] breiten = new float[felder + 3];
        breiten[0] = 0.8f;
        for (int i = 1; i <= felder; i++) breiten[i] = 1;
        breiten[felder + 1] = 1.1f;
        breiten[felder + 2] = 1.4f;
        PdfPTable tab = new PdfPTable(breiten);
        tab.setWidthPercentage(100);

        PdfPTable name = new PdfPTable(new float[]{1, 5.5f});
        PdfPCell p = zelle(new Phrase(String.valueOf(pos), PdfSchrift.fett(18)), Element.ALIGN_LEFT);
        p.setBorder(Rectangle.NO_BORDER);
        name.addCell(p);
        PdfPCell wer = ohneRahmen();
        float klein = positionen > 4 ? 7 : 8;
        if (x == null) {
            wer.addElement(new Paragraph(klein + 8, "Name: ____________________", PdfSchrift.grau(klein)));
        } else {
            wer.addElement(new Paragraph(klein + 3, x.nachname() + ", " + x.vorname(), PdfSchrift.fett(klein + 1)));
            wer.addElement(new Paragraph(klein + 2, x.vereinsname() == null ? "" : x.vereinsname(), PdfSchrift.normal(klein)));
            String klasse = x.getKlasse().getName() + (x.getStartnummer() == null ? "" : ", Nr. " + x.getStartnummer());
            if (x.getKlasse().pflock() != null) klasse += ", Pflock " + x.getKlasse().pflock().bezeichnung();
            wer.addElement(new Paragraph(klein + 2, klasse, PdfSchrift.normal(klein)));
        }
        name.addCell(wer);
        PdfPCell kopf = new PdfPCell(name);
        kopf.setColspan(breiten.length);
        kopf.setBorder(Rectangle.NO_BORDER);
        kopf.setFixedHeight(48);
        tab.addCell(kopf);

        tab.addCell(kopfzelle(treffer || t.runde().parcours() ? "Ziel" : ""));
        for (int i = 1; i <= felder; i++) tab.addCell(kopfzelle(treffer ? (i == 1 ? "Pfeil" : "Wert") : String.valueOf(i)));
        tab.addCell(kopfzelle("Σ"));
        tab.addCell(kopfzelle("Ges."));
        float hoehe = Math.min(23, HOEHE_ZEILEN / (zeilen * reihen));
        for (int z = 1; z <= zeilen; z++) {
            for (int r = 0; r < reihen; r++) {
                boolean ende = r == reihen - 1;
                if (r == 0) {
                    PdfPCell nr = feld(String.valueOf(z), hoehe, null, true);
                    nr.setRowspan(reihen);
                    tab.addCell(nr);
                }
                // In der letzten Reihe einer Passe nur die übrigen Pfeile, der Rest ist grau
                int offen = treffer ? 2 : Math.min(3, v.pfeileProPasse() - r * 3);
                for (int i = 0; i < felder; i++) tab.addCell(feld("", hoehe, i < offen ? null : Color.LIGHT_GRAY, ende));
                tab.addCell(feld("", hoehe, GRAU, ende));
                tab.addCell(feld("", hoehe, GRAU, ende));
            }
        }
        PdfPCell luft = ohneRahmen();
        luft.setColspan(breiten.length);
        luft.setFixedHeight(5);
        tab.addCell(luft);
        List<String> ergebnis = new ArrayList<>(List.of("Ringe"));
        for (int i = 1; i <= t.gleichstand().zaehler().size(); i++) ergebnis.add(t.gleichstand().bezeichnung(i));
        for (String e : ergebnis) {
            PdfPCell w = zelle(new Phrase(e, PdfSchrift.fett(8)), Element.ALIGN_LEFT);
            w.setColspan(felder + 1);
            w.setFixedHeight(17);
            w.setVerticalAlignment(Element.ALIGN_MIDDLE);
            tab.addCell(w);
            PdfPCell leer = zelle(new Phrase(""), Element.ALIGN_LEFT);
            leer.setColspan(2);
            tab.addCell(leer);
        }
        PdfPCell unterschrift = zelle(new Phrase("Unterschrift Schütze", PdfSchrift.normal(7)), Element.ALIGN_LEFT);
        unterschrift.setColspan(breiten.length);
        unterschrift.setBorder(Rectangle.NO_BORDER);
        PdfPCell linie = ohneRahmen();
        linie.setColspan(breiten.length);
        linie.setFixedHeight(20);
        linie.setBorder(Rectangle.BOTTOM);
        tab.addCell(linie);
        tab.addCell(unterschrift);
        return tab;
    }

    private static PdfPCell kopfzelle(String text) {
        PdfPCell c = zelle(new Phrase(text, PdfSchrift.fett(8)), Element.ALIGN_CENTER);
        c.setPaddingBottom(3);
        return c;
    }

    private static PdfPCell feld(String text, float hoehe, Color grund, boolean passenende) {
        PdfPCell c = zelle(new Phrase(text, PdfSchrift.fett(Math.min(9, hoehe - 3))), Element.ALIGN_CENTER);
        c.setPaddingTop(0);
        c.setPaddingBottom(Math.min(3, hoehe / 6));
        c.setFixedHeight(hoehe);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        if (grund != null) c.setBackgroundColor(grund);
        c.setBorderWidthBottom(passenende ? 1 : 0.4f);
        return c;
    }

    private static PdfPCell zelle(Phrase p, int ausrichtung) {
        PdfPCell c = new PdfPCell(p);
        c.setHorizontalAlignment(ausrichtung);
        c.setBorderWidth(0.5f);
        c.setPadding(2);
        return c;
    }

    private static PdfPCell ohneRahmen() {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(0);
        return c;
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
