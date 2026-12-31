package de.apollon.server.finale;

import de.apollon.domain.finale.Finalbaum;
import de.apollon.domain.finale.Finalzettel;
import de.apollon.domain.finale.Freilose;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.server.finale.FinaleService.KlassenFinale;
import de.apollon.server.finale.FinaleService.MatchDaten;
import de.apollon.server.finale.FinaleService.Seitendaten;
import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfQr;
import de.apollon.server.pdf.PdfSchrift;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Schießzettel für die Finalmatches als PDF (07_Neue_Anforderungen D2). Ein A4-Blatt je Match mit beiden Seiten.
 * Der unterschriebene Zettel ist das führende Dokument (D1). Aufbau der Zeilen nach {@link Finalzettel}.
 * Für Runden, deren Paarungen noch nicht feststehen, bleiben die Namen leer.
 */
@Service
@Transactional(readOnly = true)
public class FinalzettelPdf {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** Ein Blatt: ein Match oder ein leeres Match einer Runde, deren Paarungen noch nicht feststehen. */
    record Blatt(String runde, int nummer, Integer scheibe, Seitendaten a, Seitendaten b, Finalzettel zettel, Long matchId, String uhrzeit) {
    }

    private final TurnierRepository turniere;
    private final FinaleService finale;

    public FinalzettelPdf(TurnierRepository turniere, FinaleService finale) {
        this.turniere = turniere;
        this.finale = finale;
    }

    /**
     * @param runde  nur diese Runde (0 = um Platz 3), null = alle Runden
     * @param papier true: Ergebnisse nur auf Papier, dann zwei Exemplare je Match
     * @param basis  Adresse des Laptops im WLAN für die QR-Codes (07 D5), z. B. http://192.168.178.73:8080
     */
    public byte[] erzeuge(long turnierId, int klasse, Wettbewerb w, Integer runde, boolean papier, String basis) {
        Turnier t = turnier(turnierId);
        KlassenFinale kf = klassenFinale(turnierId, klasse, w);
        List<Blatt> blaetter = blaetter(t, kf, runde);
        if (blaetter.isEmpty()) throw new IllegalArgumentException("In dieser Runde ist kein Match zu schießen.");
        int exemplare = Finalzettel.exemplare(papier);
        String titel = wettbewerb(kf);
        PdfDokument.Kopf kopf = new PdfDokument.Kopf("Finalzettel " + titel, t.getName(), null, LocalDateTime.now());
        java.util.Map<Blatt, Mass> masse = new java.util.HashMap<>();
        for (Blatt b : blaetter) {
            masse.put(b, MASSE.stream().filter(m -> PdfDokument.passtAufEinBlatt(kopf,
                    pdf -> blatt(pdf, t, titel, b, 1, exemplare, links(basis, t, kf, b), m))).findFirst().orElse(MASSE.getLast()));
        }
        return PdfDokument.erzeugeBlaetter(kopf, pdf -> {
            boolean erstes = true;
            for (Blatt b : blaetter) {
                for (int ex = 1; ex <= exemplare; ex++) {
                    if (!erstes) pdf.neueSeite();
                    erstes = false;
                    blatt(pdf, t, titel, b, ex, exemplare, links(basis, t, kf, b), masse.get(b));
                }
            }
        });
    }

    /**
     * Größen eines Blatts in Punkt. Lange Namen, z. B. ein Mixed-Team aus zwei Vereinen, brauchen mehr Zeilen. Dann wird
     * die Schrift und zuletzt auch das Feld für die Pfeile kleiner, bis das Match auf ein Blatt passt.
     */
    private record Mass(float zeile, float kuerzel, float name, float klein) {
    }

    private static final List<Mass> MASSE = List.of(new Mass(22, 14, 12, 9), new Mass(22, 14, 10, 8), new Mass(20, 13, 9, 8),
            new Mass(18, 12, 9, 7), new Mass(16, 11, 8, 7), new Mass(14, 10, 7, 6));

    /** "2027-07-10 Kreismeisterschaft Finalzettel Recurve Herren Viertelfinale.pdf" */
    public String dateiname(long turnierId, int klasse, Wettbewerb w, Integer runde) {
        Turnier t = turnier(turnierId);
        KlassenFinale kf = klassenFinale(turnierId, klasse, w);
        String teil = runde == null || kf.groesse() < 2 ? "" : " " + Finalbaum.medaillenname(kf.groesse(), runde);
        String name = (t.getName() + " Finalzettel " + wettbewerb(kf) + teil)
                .replaceAll("[\\\\/:*?\"<>|,]", " ").replaceAll("\\s+", " ").trim();
        return (t.getDatum() == null ? "" : TAG.format(t.getDatum()) + " ") + name + ".pdf";
    }

    private KlassenFinale klassenFinale(long turnierId, int klasse, Wettbewerb w) {
        return finale.uebersicht(turnierId).stream()
                .filter(k -> k.nummer() == klasse && k.wettbewerb() == w).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Für diese Klasse gibt es kein Finale."));
    }

    List<Blatt> blaetter(Turnier t, KlassenFinale kf, Integer runde) {
        int groesse = kf.groesse();
        if (groesse < 2) {
            throw new IllegalArgumentException("Die Größe des Finales steht noch nicht fest. Bitte erst bei den Gleichständen klären.");
        }
        Klasse k = t.klasse(kf.nummer());
        Matchformat f = t.regeln().matchformat(t.runde(), k.kennung().bogenklasse(), kf.wettbewerb());
        List<Integer> runden = new ArrayList<>();
        if (runde != null) {
            if (runde < 0 || runde > Finalbaum.runden(groesse) || (runde == 0 && groesse < 4)) {
                throw new IllegalArgumentException("Diese Runde gibt es in diesem Finale nicht.");
            }
            runden.add(runde);
        } else {
            for (int r = 1; r <= Finalbaum.runden(groesse); r++) runden.add(r);
            if (groesse >= 4) runden.add(0);
        }
        // Noch kein Finalbaum: Stehen alle Ergebnisse fest, stehen auch die Freilose fest
        var besetzung = !kf.erstellt() && kf.schuetzen() != null && kf.schuetzen() >= 2
                ? Freilose.berechne(groesse, kf.schuetzen()) : java.util.Map.<Freilose.Matchplatz, Freilose.Besetzung>of();
        List<Blatt> out = new ArrayList<>();
        for (int r : runden) {
            Finalzettel z = Finalzettel.fuer(f, FinaleService.finalrunde(groesse, r), kf.wettbewerb(),
                    t.regeln().teamgroesse(t.runde(), kf.wettbewerb()));
            String name = Finalbaum.medaillenname(groesse, r);
            Optional<FinaleService.Runde> vorhanden = kf.runden().stream().filter(x -> x.runde() == r).findFirst();
            if (vorhanden.isPresent() && !vorhanden.get().matches().isEmpty()) {
                for (MatchDaten m : vorhanden.get().matches()) {
                    // Namen nur aus amtlichen Matches, ein vorläufiger Sieger bleibt leer (07 D3)
                    if (m.mitZettel()) out.add(new Blatt(name, m.nummer(), m.scheibe(), m.aFest() ? m.a() : null, m.bFest() ? m.b() : null, z, m.id(), kf.uhrzeit(r)));
                }
            } else if (!kf.erstellt()) {
                for (int n = 1; n <= Finalbaum.matches(groesse, r); n++) {
                    Freilose.Besetzung b = besetzung.getOrDefault(new Freilose.Matchplatz(r, n), Freilose.Besetzung.SPIEL);
                    if (b == Freilose.Besetzung.SPIEL) out.add(new Blatt(name, n, null, null, null, z, null, kf.uhrzeit(r)));
                }
            }
        }
        return out;
    }

    /** „Recurve Herren, Einzel“, „Recurve Herren, Mannschaft“ oder „Finale aller Bogenklassen“. */
    private static String wettbewerb(KlassenFinale kf) {
        return switch (kf.wettbewerb()) {
            case GESAMT -> kf.name();
            case EINZEL -> kf.name() + ", Einzel";
            default -> kf.name().contains(kf.wettbewerb().bezeichnung()) ? kf.name()
                    : kf.name() + ", " + kf.wettbewerb().bezeichnung();
        };
    }

    // ---------------------------------------------------------------- Blatt

    /**
     * QR-Codes eines Blatts (07 D5): der Live-Finalbaum dieser Klasse und die Eingabe dieses Matches auf dem Tablet.
     * Ein leeres Blatt einer Runde, die noch nicht ausgelost ist, hat noch kein Match und nur den Finalbaum.
     */
    record Link(String text, String adresse) {
    }

    static List<Link> links(String basis, Turnier t, KlassenFinale kf, Blatt b) {
        String klasse = kf.wettbewerb() == Wettbewerb.EINZEL ? String.valueOf(kf.nummer()) : kf.nummer() + "-" + kf.wettbewerb();
        List<Link> out = new ArrayList<>();
        out.add(new Link("Live-Finalbaum", basis + "/finale/" + t.getId() + "?klasse=" + klasse));
        if (b.matchId() != null) out.add(new Link("Eingabe am Tablet", basis + "/eingabe/" + t.getId() + "/finale/" + b.matchId()));
        return out;
    }

    private void blatt(PdfDokument pdf, Turnier t, String titel, Blatt b, int ex, int exemplare, List<Link> links, Mass mass) {
        pdf.element(kopf(t, titel, b, ex, exemplare));
        qrCodes(pdf, links);
        boolean team = b.zettel().kuerzel();
        pdf.element(seite("A", b.a(), b.zettel(), mass));
        pdf.element(seite("B", b.b(), b.zettel(), mass));
        pdf.element(stechen(b, mass));
        pdf.element(fuss(team));
        Paragraph p = new Paragraph("Der unterschriebene Zettel ist das führende Dokument. Weicht das Tablet ab, gilt der Zettel.",
                PdfSchrift.grau(8));
        p.setSpacingBefore(6);
        pdf.element(p);
    }

    /** Kopf des Blatts. Die rechte Spalte bleibt frei für die QR-Codes, die {@link #qrCodes} fest zeichnet. */
    private static PdfPTable kopf(Turnier t, String titel, Blatt b, int ex, int exemplare) {
        // Die rechte Spalte (ein Drittel, etwa 62 mm) hält die zwei QR-Codes zu je 30 mm frei
        PdfPTable tab = tabelle(new float[]{3, 2.4f, 2.8f});
        tab.setSpacingAfter(8);
        PdfPCell spalteLinks = ohneRahmen();
        spalteLinks.addElement(new Paragraph("Finalzettel", PdfSchrift.fett(16)));
        spalteLinks.addElement(new Paragraph(t.getGesamttitel() == null || t.getGesamttitel().isBlank() ? t.getName() : t.getGesamttitel(),
                PdfSchrift.normal(10)));
        String wann = (t.getDatum() == null ? "" : DATUM.format(t.getDatum())) + (t.getOrt() == null ? "" : ", " + t.getOrt());
        if (!wann.isBlank()) spalteLinks.addElement(new Paragraph(wann.replaceFirst("^, ", ""), PdfSchrift.grau(9)));
        tab.addCell(spalteLinks);
        PdfPCell rechts = ohneRahmen();
        rechts.addElement(new Paragraph(titel, PdfSchrift.fett(11)));
        rechts.addElement(new Paragraph(b.runde() + ", Match " + b.nummer(), PdfSchrift.fett(11)));
        rechts.addElement(new Paragraph("Scheibe: " + (b.scheibe() == null ? "________" : b.scheibe()), PdfSchrift.normal(10)));
        rechts.addElement(new Paragraph("Uhrzeit: " + (b.uhrzeit() == null ? "________" : b.uhrzeit() + " Uhr"), PdfSchrift.normal(10)));
        if (exemplare > 1) rechts.addElement(new Paragraph("Exemplar " + ex + " von " + exemplare, PdfSchrift.grau(9)));
        tab.addCell(rechts);
        tab.addCell(ohneRahmen());
        return tab;
    }

    /** Kante der QR-Codes: 17 mm, damit ein Handy sie auch bei schlechtem Licht liest. */
    private static final float QR_KANTE = 17 * 72f / 25.4f;
    /** Abstand vom oberen Blattrand. Drucker lassen dort etwa 5 mm frei. */
    private static final float QR_OBEN = 6 * 72f / 25.4f;
    /** Breite je Code mit Beschriftung. */
    private static final float QR_BREITE = 30 * 72f / 25.4f;

    /**
     * Die QR-Codes oben rechts nebeneinander, darunter Zweck und Adresse zum Abtippen (07 D5). Fest gezeichnet und
     * zum Teil im oberen Rand, damit der Kopf nicht höher wird und der Mannschaftszettel auf ein Blatt passt.
     * Reicht der Kopf nicht bis unter die Codes, kommt Abstand dazu.
     */
    private static void qrCodes(PdfDokument pdf, List<Link> links) {
        float[] unten = {Float.MAX_VALUE};
        pdf.fest((cb, seite) -> {
            float oben = seite.getTop() - QR_OBEN;
            for (int i = 0; i < links.size(); i++) {
                Link l = links.get(i);
                float links0 = pdf.rechts() - (links.size() - i) * QR_BREITE;
                float mitte = links0 + QR_BREITE / 2;
                PdfQr.zeichne(cb, l.adresse(), mitte - QR_KANTE / 2, oben - QR_KANTE, QR_KANTE);
                ColumnText text = new ColumnText(cb);
                text.setSimpleColumn(links0 + 2, oben - QR_KANTE - 40, links0 + QR_BREITE - 2, oben - QR_KANTE);
                Paragraph zweck = new Paragraph(8, l.text(), PdfSchrift.fett(7));
                zweck.setAlignment(Element.ALIGN_CENTER);
                text.addElement(zweck);
                Paragraph adresse = new Paragraph(6, l.adresse(), PdfSchrift.grau(5));
                adresse.setAlignment(Element.ALIGN_CENTER);
                text.addElement(adresse);
                text.go();
                unten[0] = Math.min(unten[0], text.getYLine());
            }
        });
        float fehlt = pdf.position() - (unten[0] - 4);
        if (!links.isEmpty() && fehlt > 0) {
            Paragraph abstand = new Paragraph(" ", PdfSchrift.normal(1));
            abstand.setSpacingBefore(fehlt);
            pdf.element(abstand);
        }
    }

    /** Eine Seite des Matches: Name, Verein, Setzplatz, Land, bei Mannschaften die Mitglieder, darunter die Zeilen. */
    private static PdfPTable seite(String seite, Seitendaten s, Finalzettel z, Mass mass) {
        int pfeile = z.pfeileJeZeile();
        List<Float> breiten = new ArrayList<>(List.of(1.6f));
        for (int i = 0; i < pfeile; i++) breiten.add(1f);
        breiten.add(1.4f);
        if (z.satzsystem()) {
            breiten.add(1.4f);
            breiten.add(1.4f);
        } else {
            breiten.add(1.6f);
        }
        float[] w = new float[breiten.size()];
        for (int i = 0; i < w.length; i++) w[i] = breiten.get(i);
        PdfPTable tab = tabelle(w);
        tab.setSpacingAfter(10);
        tab.setKeepTogether(true);

        PdfPCell name = new PdfPCell();
        name.setColspan(w.length);
        name.setBorder(Rectangle.NO_BORDER);
        name.setPaddingBottom(4);
        Paragraph kopf = new Paragraph();
        kopf.add(new Phrase(seite + ":  ", PdfSchrift.fett(mass.name())));
        kopf.add(new Phrase(s == null || s.name() == null ? "______________________________" : s.name(), PdfSchrift.fett(mass.name())));
        name.addElement(kopf);
        List<String> angaben = new ArrayList<>();
        if (s != null && s.setz() != null) angaben.add("Setzplatz " + s.setz());
        // „SV Nord / SV Süd Recurve Mixed“ nennt die Vereine schon
        if (s != null && s.verein() != null && !(z.kuerzel() && s.name().contains(s.verein()))) angaben.add(s.verein());
        if (s != null && s.nation() != null) angaben.add("Land " + s.nation());
        if (!angaben.isEmpty()) name.addElement(new Paragraph(String.join(", ", angaben), PdfSchrift.normal(mass.klein())));
        if (z.kuerzel()) {
            // Dieselben Kürzel zeigt das Tablet (13 B1)
            boolean leer = s == null || s.mitglieder().isEmpty();
            List<String> mitglieder = leer ? leereMitglieder(z.stechenPfeile()) : s.mitglieder();
            List<String> kuerzel = leer ? List.of() : de.apollon.domain.finale.Teamkuerzel.fuer(mitglieder);
            List<String> texte = new ArrayList<>();
            for (int i = 0; i < mitglieder.size(); i++) texte.add(mitglieder.get(i) + " (" + (leer ? "____" : kuerzel.get(i)) + ")");
            name.addElement(new Paragraph("Mitglieder mit Kürzel: " + String.join(",   ", texte), PdfSchrift.normal(mass.klein())));
        }
        tab.addCell(name);

        tab.addCell(kopfzelle(z.zeilenwort()));
        for (int i = 1; i <= pfeile; i++) tab.addCell(kopfzelle(pfeile == 1 ? "Pfeil" : "Pfeil " + i));
        tab.addCell(kopfzelle("Summe"));
        if (z.satzsystem()) {
            tab.addCell(kopfzelle("Satzpunkte"));
            tab.addCell(kopfzelle("Stand"));
        } else {
            tab.addCell(kopfzelle("Gesamt"));
        }
        int rest = z.satzsystem() ? 3 : 2;
        for (int zeile = 1; zeile <= z.zeilen(); zeile++) {
            PdfPCell nr = feld(zeile + ".", PdfSchrift.fett(10), z.kuerzel() ? 2 : 1, mass.zeile());
            tab.addCell(nr);
            for (int i = 0; i < pfeile; i++) tab.addCell(feld("", PdfSchrift.normal(10), 1, mass.zeile()));
            for (int i = 0; i < rest; i++) tab.addCell(feld("", PdfSchrift.normal(10), z.kuerzel() ? 2 : 1, mass.zeile()));
            if (z.kuerzel()) {
                for (int i = 0; i < pfeile; i++) tab.addCell(beschriftet("Kürzel", mass.kuerzel()));
            }
        }
        return tab;
    }

    private static List<String> leereMitglieder(int zahl) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < zahl; i++) out.add("__________________");
        return out;
    }

    /**
     * Stechen: Einzel ein Pfeil, Mannschaft ein Pfeil je Mitglied (SpO 6.5.3.3.8). Bei gleichem Wert entscheidet,
     * wer näher am Zentrum ist, mit Feld für den gemessenen Abstand.
     */
    private static PdfPTable stechen(Blatt b, Mass mass) {
        Finalzettel z = b.zettel();
        int pfeile = z.stechenPfeile();
        boolean team = z.kuerzel();
        List<Float> breiten = new ArrayList<>(List.of(3f));
        for (int i = 0; i < pfeile; i++) breiten.add(1f);
        if (team) breiten.add(1.2f);
        breiten.add(1.8f);
        breiten.add(1.8f);
        float[] w = new float[breiten.size()];
        for (int i = 0; i < w.length; i++) w[i] = breiten.get(i);
        PdfPTable tab = tabelle(w);
        tab.setSpacingAfter(10);
        tab.setKeepTogether(true);
        PdfPCell titel = new PdfPCell(new Phrase("Stechen", PdfSchrift.fett(11)));
        titel.setColspan(w.length);
        titel.setBorder(Rectangle.NO_BORDER);
        titel.setPaddingBottom(4);
        tab.addCell(titel);
        tab.addCell(kopfzelle(""));
        for (int i = 1; i <= pfeile; i++) tab.addCell(kopfzelle(pfeile == 1 ? "Pfeil" : "Pfeil " + i));
        if (team) tab.addCell(kopfzelle("Summe"));
        tab.addCell(kopfzelle("Näher am Zentrum"));
        tab.addCell(kopfzelle("Abstand in mm"));
        for (String seite : List.of("A", "B")) {
            Seitendaten s = seite.equals("A") ? b.a() : b.b();
            String name = seite + (s == null || s.name() == null ? "" : ":  " + s.name());
            int hoehe = team ? 2 : 1;
            PdfPCell links = feld(name, PdfSchrift.normal(mass.klein()), hoehe, mass.zeile());
            links.setHorizontalAlignment(Element.ALIGN_LEFT);
            tab.addCell(links);
            for (int i = 0; i < pfeile; i++) tab.addCell(feld("", PdfSchrift.normal(10), 1, mass.zeile()));
            if (team) tab.addCell(feld("", PdfSchrift.normal(10), 2, mass.zeile()));
            tab.addCell(kreuzfeld(hoehe));
            tab.addCell(feld("", PdfSchrift.normal(10), hoehe, mass.zeile()));
            if (team) {
                for (int i = 0; i < pfeile; i++) tab.addCell(beschriftet("Kürzel", mass.kuerzel()));
            }
        }
        return tab;
    }

    /** Sieger, Endstand und drei Unterschriften. */
    private static PdfPTable fuss(boolean team) {
        PdfPTable tab = tabelle(new float[]{1, 1, 1});
        tab.setKeepTogether(true);
        PdfPCell sieger = beschriftet("Sieger", 30);
        sieger.setColspan(2);
        tab.addCell(sieger);
        tab.addCell(beschriftet("Endstand", 30));
        String wer = team ? "Mannschaftsführer" : "Schütze";
        tab.addCell(beschriftet("Unterschrift " + wer + " A", 48));
        tab.addCell(beschriftet("Unterschrift " + wer + " B", 48));
        tab.addCell(beschriftet("Unterschrift Schreiber oder Kampfrichter", 48));
        return tab;
    }

    // ---------------------------------------------------------------- Zellen

    private static PdfPTable tabelle(float[] breiten) {
        PdfPTable t = new PdfPTable(breiten);
        t.setWidthPercentage(100);
        return t;
    }

    private static PdfPCell ohneRahmen() {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        return c;
    }

    private static PdfPCell kopfzelle(String text) {
        PdfPCell c = new PdfPCell(new Phrase(text, PdfSchrift.fett(8)));
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPadding(3);
        c.setGrayFill(0.92f);
        return c;
    }

    private static PdfPCell feld(String text, Font schrift, int zeilen, float hoehe) {
        PdfPCell c = new PdfPCell(new Phrase(text, schrift));
        c.setRowspan(zeilen);
        c.setMinimumHeight(hoehe);
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return c;
    }

    /** Leeres Feld mit kleiner grauer Beschriftung oben links. */
    private static PdfPCell beschriftet(String text, float hoehe) {
        PdfPCell c = new PdfPCell(new Phrase(text, PdfSchrift.grau(7)));
        c.setMinimumHeight(hoehe);
        c.setVerticalAlignment(Element.ALIGN_TOP);
        c.setPadding(2);
        return c;
    }

    /** Kästchen zum Ankreuzen, mittig in der Zelle. */
    private static PdfPCell kreuzfeld(int zeilen) {
        PdfPTable kasten = new PdfPTable(1);
        kasten.setTotalWidth(12);
        kasten.setLockedWidth(true);
        PdfPCell innen = new PdfPCell(new Phrase(" ", PdfSchrift.normal(8)));
        innen.setFixedHeight(12);
        kasten.addCell(innen);
        PdfPCell c = new PdfPCell(kasten);
        c.setRowspan(zeilen);
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPadding(5);
        return c;
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
