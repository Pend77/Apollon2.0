package de.apollon.server.urkunde;

import de.apollon.domain.urkunde.Meistertitel;
import de.apollon.domain.urkunde.Platzhalter;
import de.apollon.domain.urkunde.Urkundenvorlage;
import de.apollon.server.abschluss.ErgebnisService;
import de.apollon.server.druck.Dateiname;
import de.apollon.server.logo.LogoService;
import de.apollon.server.pdf.PdfSchrift;
import de.apollon.server.turnier.Durchgang;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import de.apollon.server.urkunde.UrkundeVorlageService.Bildart;
import de.apollon.server.urkunde.UrkundeVorlageService.Eintrag;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Urkunden als PDF (14 M14), eine je Seite, ohne Kopf- und Fußzeile, damit auch vorgedrucktes Papier geht. Der Text steht
 * auf den Millimeter dort, wo die Vorlage ihn haben will. Passt er nicht auf das Blatt, wird die Schrift kleiner.
 */
@Service
@Transactional(readOnly = true)
public class UrkundenPdf {

    private static final float MM = 72f / 25.4f;
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter LANG = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN);

    private final ErgebnisService ergebnisse;
    private final TurnierRepository turniere;
    private final UrkundeVorlageService vorlagen;
    private final LogoService logos;

    public UrkundenPdf(ErgebnisService ergebnisse, TurnierRepository turniere, UrkundeVorlageService vorlagen, LogoService logos) {
        this.ergebnisse = ergebnisse;
        this.turniere = turniere;
        this.vorlagen = vorlagen;
        this.logos = logos;
    }

    /**
     * @param vorlage    Schlüssel der Vorlage, null = Schlicht
     * @param bis        bis zu welchem Platz, null = 3
     * @param jeMitglied eine Urkunde je Mannschaftsmitglied statt einer je Mannschaft
     */
    public byte[] erzeuge(long turnierId, String vorlage, Integer bis, boolean jeMitglied) {
        Turnier t = turniere.findById(turnierId).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
        Eintrag e = vorlagen.vorlage(vorlage);
        List<Map<Platzhalter, String>> urkunden = werte(t, bis == null ? 3 : Math.max(1, bis), jeMitglied);
        if (urkunden.isEmpty()) throw new IllegalArgumentException("Es gibt noch keine vollständigen Ergebnisse, darum auch keine Urkunden.");
        return setze(e.vorlage(), vorlagen.bilder(e), logos.bytes(turnierId), urkunden, "Urkunden " + t.getName());
    }

    public String dateiname(long turnierId) {
        return Dateiname.sauber("Urkunden " + turniere.findById(turnierId).map(Turnier::getName).orElse("")) + ".pdf";
    }

    /** Vorschau mit erfundenen Angaben, auch für noch nicht gespeicherte Änderungen. */
    public byte[] vorschau(String schluessel, Urkundenvorlage entwurf) {
        Eintrag e = vorlagen.vorlage(schluessel);
        Map<Platzhalter, String> w = new EnumMap<>(Platzhalter.class);
        w.put(Platzhalter.NAME, "Erika Mustermann");
        w.put(Platzhalter.VEREIN, "BSC Musterstadt");
        w.put(Platzhalter.KLASSE, "Recurve Damen");
        w.put(Platzhalter.PLATZ, "1");
        w.put(Platzhalter.RINGE, "571");
        w.put(Platzhalter.ERGEBNIS, "mit 571 Ringen");
        w.put(Platzhalter.TITEL, "Landesmeisterin");
        w.put(Platzhalter.REKORD, "LR");
        w.put(Platzhalter.TURNIER, "Landesmeisterschaft Halle");
        w.put(Platzhalter.MEISTERSCHAFT, "Landesmeisterschaft");
        w.put(Platzhalter.WETTBEWERB, "Halle");
        w.put(Platzhalter.DATUM, "vom 6. bis 7. März 2027");
        w.put(Platzhalter.TAG, "07.03.2027");
        w.put(Platzhalter.ORT, "Musterstadt");
        w.put(Platzhalter.VERANSTALTER, "Landesverband Muster");
        return setze(entwurf == null ? e.vorlage() : entwurf.geprueft(), vorlagen.bilder(e), null, List.of(w), "Vorschau Urkunde");
    }

    private List<Map<Platzhalter, String>> werte(Turnier t, int bis, boolean jeMitglied) {
        ErgebnisService.Ergebnisse e = ergebnisse.ergebnisse(t.getId(), null);
        List<Map<Platzhalter, String>> out = new ArrayList<>();
        for (ErgebnisService.KlassenListe k : e.klassen()) {
            // Einzelstarter ohne Limit bekommt keine Urkunde (DFBV 8.1.2)
            if (k.ohneTitel() != null) continue;
            Klasse klasse = t.getKlassen().stream().filter(x -> x.getNummer() == k.nummer()).findFirst().orElse(null);
            for (ErgebnisService.Zeile z : k.zeilen()) {
                if (z.platz() == null || z.platz() > bis) continue;
                Map<Platzhalter, String> w = turnier(t);
                w.put(Platzhalter.NAME, z.vorname() + " " + z.nachname());
                w.put(Platzhalter.VEREIN, z.verein());
                w.put(Platzhalter.KLASSE, k.name());
                w.put(Platzhalter.PLATZ, String.valueOf(z.platz()));
                w.put(Platzhalter.RINGE, String.valueOf(z.ringe()));
                w.put(Platzhalter.ERGEBNIS, z.ausFinale() ? "im Finale" : (k.finaleOffen() ? "in der Qualifikation " : "") + "mit " + z.ringe() + " Ringen");
                w.put(Platzhalter.REKORD, z.rekord());
                // Solange das Finale läuft, steht noch kein Meister fest
                if (klasse != null && !k.finaleOffen()) {
                    Meistertitel.einzel(t.getRegelwerk(), t.isMeisterschaft() ? t.getEbene() : null, klasse.kennung(), k.name(), z.platz())
                            .ifPresent(x -> w.put(Platzhalter.TITEL, x));
                }
                out.add(w);
            }
        }
        for (ErgebnisService.MannschaftListe m : e.mannschaften()) {
            if (m.ohneEhrung() != null) continue;
            String quali = m.finaleOffen() ? "in der Qualifikation " : "";
            for (ErgebnisService.MannschaftZeile z : m.zeilen()) {
                if (z.platz() == null || z.platz() > bis) continue;
                Map<Platzhalter, String> w = turnier(t);
                w.put(Platzhalter.KLASSE, m.titel());
                w.put(Platzhalter.PLATZ, String.valueOf(z.platz()));
                w.put(Platzhalter.RINGE, z.punkte() != null ? z.punkte() : String.valueOf(z.ringe()));
                w.put(Platzhalter.REKORD, z.rekord());
                if (jeMitglied) {
                    for (ErgebnisService.Mitglied g : z.mitglieder()) {
                        Map<Platzhalter, String> x = new EnumMap<>(w);
                        x.put(Platzhalter.NAME, g.name());
                        x.put(Platzhalter.VEREIN, z.vereinszusatz() == null ? z.name() : z.name() + ", " + z.vereinszusatz());
                        x.put(Platzhalter.ERGEBNIS, quali + "mit der Mannschaft");
                        out.add(x);
                    }
                    continue;
                }
                w.put(Platzhalter.NAME, z.name());
                w.put(Platzhalter.VEREIN, Objects.equals(z.name(), z.verein()) ? null : z.verein());
                w.put(Platzhalter.SCHUETZEN, z.mitglieder().stream().map(ErgebnisService.Mitglied::name).collect(Collectors.joining(", ")));
                w.put(Platzhalter.ERGEBNIS, quali + (z.punkte() != null ? "mit " + z.punkte() + " Punkten" : z.ausFinale() ? "im Finale" : "mit " + z.ringe() + " Ringen"));
                out.add(w);
            }
        }
        return out;
    }

    private static Map<Platzhalter, String> turnier(Turnier t) {
        Map<Platzhalter, String> w = new EnumMap<>(Platzhalter.class);
        List<LocalDate> tage = t.getDurchgangsplan().stream().map(Durchgang::getDatum).filter(Objects::nonNull).sorted().toList();
        LocalDate von = tage.isEmpty() ? t.getDatum() : tage.get(0);
        LocalDate bis = tage.isEmpty() ? t.getDatum() : tage.get(tage.size() - 1);
        w.put(Platzhalter.TURNIER, t.getGesamttitel());
        w.put(Platzhalter.MEISTERSCHAFT, meisterschaft(t));
        w.put(Platzhalter.WETTBEWERB, t.runde().name());
        w.put(Platzhalter.DATUM, zeitraum(von, bis));
        w.put(Platzhalter.TAG, TAG.format(bis));
        w.put(Platzhalter.ORT, t.getOrt());
        w.put(Platzhalter.VERANSTALTER, t.getVeranstalter());
        return w;
    }

    /** Im Dativ, weil davor „Bei der“ steht. */
    private static String meisterschaft(Turnier t) {
        if (!t.isMeisterschaft() || t.getEbene() == null) return "Veranstaltung „" + t.getName() + "“";
        return t.getEbene() == de.apollon.domain.model.Ebene.DEUTSCH ? "Deutschen Meisterschaft" : t.getEbene().bezeichnung();
    }

    static String zeitraum(LocalDate von, LocalDate bis) {
        if (von.equals(bis)) return "am " + LANG.format(von);
        String anfang = von.getYear() != bis.getYear() ? LANG.format(von)
                : von.getMonth() != bis.getMonth() ? DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN).format(von) : von.getDayOfMonth() + ".";
        return "vom " + anfang + " bis " + LANG.format(bis);
    }

    // ------------------------------------------------------------------ Satz

    private static byte[] setze(Urkundenvorlage v, Map<Bildart, byte[]> bilder, byte[] logo, List<Map<Platzhalter, String>> urkunden, String titel) {
        ByteArrayOutputStream puffer = new ByteArrayOutputStream();
        Document d = new Document(PageSize.A4, 0, 0, 0, 0);
        PdfWriter w = PdfWriter.getInstance(d, puffer);
        d.addTitle(titel);
        d.addCreator("Apollon Neu");
        d.open();
        // Ein Bildobjekt für alle Seiten, sonst wächst die Datei mit jeder Urkunde
        Image hintergrund = bild(bilder.get(Bildart.HINTERGRUND));
        Image wappen = v.logo() ? bild(logo) : null;
        List<Image> unterschriften = new ArrayList<>();
        Collections.addAll(unterschriften, bild(bilder.get(Bildart.UNTERSCHRIFT_1)), bild(bilder.get(Bildart.UNTERSCHRIFT_2)));
        for (Map<Platzhalter, String> werte : urkunden) {
            d.newPage();
            // Sonst übergeht OpenPDF eine Seite ohne Text im Fluss
            w.setPageEmpty(false);
            blatt(w, v, hintergrund, wappen, unterschriften, werte);
        }
        d.close();
        return puffer.toByteArray();
    }

    private static void blatt(PdfWriter w, Urkundenvorlage v, Image hintergrund, Image wappen, List<Image> unterschriften, Map<Platzhalter, String> werte) {
        float breite = PageSize.A4.getWidth();
        float hoehe = PageSize.A4.getHeight();
        if (hintergrund != null) {
            hintergrund.scaleAbsolute(breite, hoehe);
            hintergrund.setAbsolutePosition(0, 0);
            w.getDirectContentUnder().addImage(hintergrund);
        }
        PdfContentByte cb = w.getDirectContent();
        float links = (breite - v.breiteMm() * MM) / 2;
        float rechts = breite - links;
        float oben = hoehe - v.obenMm() * MM;
        if (wappen != null) {
            // Über dem Text, höchstens 35 mm hoch und nie über den Rand
            float platz = Math.min(35, v.obenMm() - 12) * MM;
            if (platz > 10 * MM) {
                wappen.scaleToFit(80 * MM, platz);
                wappen.setAbsolutePosition(v.mittig() ? (breite - wappen.getScaledWidth()) / 2 : links, oben + 2 * MM);
                cb.addImage(wappen);
            }
        }
        List<Urkundenvorlage.Unterzeichner> wer = v.unterzeichner().stream().filter(u -> da(u.name()) || da(u.funktion())).toList();
        float unten = (wer.isEmpty() ? 12 : 50) * MM;
        if (oben - unten < 20 * MM) unten = 8 * MM;
        float faktor = 1;
        while (faktor > 0.35f && ColumnText.hasMoreText(text(cb, v, werte, links, unten, rechts, oben, faktor, true))) faktor -= 0.05f;
        text(cb, v, werte, links, unten, rechts, oben, faktor, false);
        for (int i = 0; i < wer.size(); i++) {
            float mitte = wer.size() == 1 ? breite / 2 : i == 0 ? links + (rechts - links) / 4 : rechts - (rechts - links) / 4;
            Image u = unterschriften.get(v.unterzeichner().indexOf(wer.get(i)));
            if (u != null) {
                u.scaleToFit(55 * MM, 18 * MM);
                u.setAbsolutePosition(mitte - u.getScaledWidth() / 2, 30 * MM);
                cb.addImage(u);
            }
            cb.setLineWidth(0.5f);
            cb.moveTo(mitte - 30 * MM, 29 * MM);
            cb.lineTo(mitte + 30 * MM, 29 * MM);
            cb.stroke();
            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER, new Phrase(leer(wer.get(i).name()), PdfSchrift.normal(10)), mitte, 24 * MM, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER, new Phrase(leer(wer.get(i).funktion()), PdfSchrift.normal(9)), mitte, 19.5f * MM, 0);
        }
    }

    private static int text(PdfContentByte cb, Urkundenvorlage v, Map<Platzhalter, String> werte, float links, float unten, float rechts, float oben,
                            float faktor, boolean probe) {
        ColumnText ct = new ColumnText(cb);
        ct.setSimpleColumn(links, unten, rechts, oben);
        for (Urkundenvorlage.Zeile z : v.zeilen()) {
            String s = Platzhalter.setzeEin(z.text(), werte);
            if (s == null) continue;
            float g = z.groesse() * faktor;
            Paragraph p = new Paragraph(g * 1.2f, s.isEmpty() ? " " : s, z.fett() ? PdfSchrift.fett(g) : PdfSchrift.normal(g));
            p.setAlignment(v.mittig() ? Element.ALIGN_CENTER : Element.ALIGN_LEFT);
            p.setSpacingBefore(z.abstandMm() * MM * faktor);
            ct.addElement(p);
        }
        return ct.go(probe);
    }

    private static Image bild(byte[] daten) {
        if (daten == null) return null;
        try {
            return Image.getInstance(daten);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean da(String s) {
        return s != null && !s.isBlank();
    }

    private static String leer(String s) {
        return s == null ? "" : s;
    }
}
