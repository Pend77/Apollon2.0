package de.apollon.server.liga;

import de.apollon.domain.liga.Ligamatch.Wertung;
import de.apollon.domain.liga.Ligaregel;
import de.apollon.server.liga.LigaDaten.Begegnung;
import de.apollon.server.liga.LigaDaten.Kopf;
import de.apollon.server.liga.LigaDaten.Match;
import de.apollon.server.liga.LigaDaten.Meldung;
import de.apollon.server.liga.LigaDaten.Seite;
import de.apollon.server.liga.LigaDaten.Status;
import de.apollon.server.liga.LigaDaten.Tag;
import de.apollon.server.liga.LigaDaten.Wettkampftag;
import de.apollon.server.liga.LigaDaten.Zeile;
import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfSchrift;
import de.apollon.server.pdf.PdfTabelle;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static de.apollon.server.pdf.PdfTabelle.text;
import static de.apollon.server.pdf.PdfTabelle.zahl;

/**
 * Drucksachen der Liga: Spielplan, Matchzettel, Meldezettel, Startnummern, Ergebnis des Wettkampftages und Tabelle
 * (14 M21, 19 M24), dazu die HTML-Datei.
 */
@Service
@Transactional(readOnly = true)
public class LigaPdf {

    public enum Dokument {
        SPIELPLAN("Spielplan"), MATCHZETTEL("Matchzettel"), MELDEZETTEL("Meldezettel"), STARTNUMMERN("Startnummern"), WETTKAMPFTAG("Ergebnis"), TABELLE("Tabelle");

        private final String name;

        Dokument(String name) {
            this.name = name;
        }
    }

    /** Was gedruckt wird, null heißt jeweils alles. Eine Meldung ist ein Schütze auf der Meldeliste. */
    public record Auswahl(Integer tag, Integer match, Long mannschaft, Long meldung) {
    }

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter STAND = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final LigaService ligen;
    private final LigaMatchService matches;
    private final LigaLeser leser;

    public LigaPdf(LigaService ligen, LigaMatchService matches, LigaLeser leser) {
        this.ligen = ligen;
        this.matches = matches;
        this.leser = leser;
    }

    public byte[] erzeuge(long id, Dokument d, Auswahl w, String basis) {
        Integer tag = w.tag();
        if (d != Dokument.TABELLE && d != Dokument.STARTNUMMERN && tag == null) throw new IllegalArgumentException("Für welchen Wettkampftag?");
        return switch (d) {
            case SPIELPLAN -> spielplan(ligen.tag(id, tag));
            case MATCHZETTEL -> matchzettel(ligen.tag(id, tag), w, basis);
            case MELDEZETTEL -> LigaMeldezettel.erzeuge(kopf("Meldezettel", leser.lies(id).kopf(), leser.lies(id).tag(tag)), leser.lies(id), ligen.tag(id, tag), w.mannschaft(), leser);
            case STARTNUMMERN -> LigaStartnummern.erzeuge(leser.lies(id), w.mannschaft(), w.meldung());
            case WETTKAMPFTAG -> wettkampftag(id, tag);
            case TABELLE -> tabelle(id);
        };
    }

    public String dateiname(long id, Dokument d, Integer tag) {
        Kopf k = leser.lies(id).kopf();
        return (k.name() + (tag == null ? "" : " " + tag + ". Wettkampftag") + " " + d.name + ".pdf").replaceAll("[\\\\/:*?\"<>|,]", " ").replaceAll("\\s+", " ");
    }

    private static PdfDokument.Kopf kopf(String titel, Kopf k, Tag t) {
        List<String> u = new ArrayList<>(List.of(titel));
        if (t != null) {
            u.add(t.nummer() + ". Wettkampftag");
            if (t.datum() != null) u.add(TAG.format(t.datum()));
            if (t.ort() != null) u.add(t.ort());
        } else u.add("Saison " + k.saisonText());
        return new PdfDokument.Kopf(k.name(), String.join(", ", u), null, LocalDateTime.now());
    }

    private static String name(Seite s) {
        return s == null ? "spielfrei" : s.name();
    }

    // ---------------------------------------------------------------- Spielplan

    private static byte[] spielplan(Wettkampftag w) {
        if (w.begegnungen().isEmpty()) throw new IllegalArgumentException("Für diesen Wettkampftag gibt es noch keinen Spielplan.");
        return PdfDokument.erzeuge(kopf("Spielplan", w.liga(), w.tag()), true, pdf -> {
            if (w.tag().ausrichter() != null) pdf.absatz("Ausrichter: " + w.tag().ausrichter());
            PdfTabelle t = new PdfTabelle(null, zahl("Match", 7), text("Scheiben 1 und 2", 23), text("Scheiben 3 und 4", 23), text("Scheiben 5 und 6", 23), text("Scheiben 7 und 8", 23));
            for (int m = 1; m <= Ligaregel.MATCHES; m++) {
                int nr = m;
                Map<Integer, String> je = w.begegnungen().stream().filter(b -> b.match() == nr)
                        .collect(Collectors.toMap(Begegnung::scheibe, b -> name(b.a()) + " gegen " + name(b.b())));
                t.zeile(m, je.getOrDefault(1, "frei"), je.getOrDefault(3, "frei"), je.getOrDefault(5, "frei"), je.getOrDefault(7, "frei"));
            }
            pdf.tabelle(t);
            PdfTabelle s = new PdfTabelle("Setzliste", zahl("Setzplatz", 12), text("Mannschaft", 88));
            w.setzliste().forEach(x -> s.zeile(x.setzplatz(), x.name()));
            pdf.zusammen(s);
            pdf.hinweis("Bis zu fünf Sätze mit sechs Pfeilen in zwei Minuten. Mit sechs Satzpunkten ist das Match zu Ende.");
        });
    }

    // ---------------------------------------------------------------- Matchzettel

    /** Ein Blatt für eine Mannschaft. */
    private record Blatt(Seite fuer, Begegnung begegnung) {
    }

    /**
     * Je Verein ein eigenes Exemplar („Es wird doppelt geschrieben“, RSB-A 7.8), nach Setzplatz sortiert und darin nach Match,
     * so lässt sich der Stapel gleich an die Vereine verteilen.
     */
    private byte[] matchzettel(Wettkampftag w, Auswahl wahl, String basis) {
        List<Blatt> liste = new ArrayList<>();
        for (Seite s : w.setzliste()) {
            if (wahl.mannschaft() != null && wahl.mannschaft() != s.id()) continue;
            w.begegnungen().stream().filter(b -> b.status() != Status.SPIELFREI && b.status() != Status.GESTRICHEN)
                    .filter(b -> wahl.match() == null || b.match() == wahl.match())
                    .filter(b -> b.a().id() == s.id() || b.b().id() == s.id()).forEach(b -> liste.add(new Blatt(s, b)));
        }
        if (liste.isEmpty()) throw new IllegalArgumentException("Es gibt kein Match zu drucken.");
        Map<Long, Match> gelesen = liste.stream().map(x -> x.begegnung().id()).distinct().collect(Collectors.toMap(x -> x, x -> matches.lesen(w.liga().id(), x)));
        return PdfDokument.erzeugeBlaetter(kopf("Matchzettel", w.liga(), w.tag()), pdf -> {
            boolean erstes = true;
            for (Blatt blatt : liste) {
                Begegnung b = blatt.begegnung();
                if (!erstes) pdf.neueSeite();
                erstes = false;
                Match m = gelesen.get(b.id());
                PdfPTable kopf = tabelle(4, 1);
                PdfPCell links = ohneRahmen();
                links.addElement(new Phrase("Exemplar für " + blatt.fuer().name(), PdfSchrift.fett(14)));
                links.addElement(new Phrase(w.liga().name(), PdfSchrift.fett(11)));
                links.addElement(new Phrase(kopf("Matchzettel", w.liga(), w.tag()).untertitel(), PdfSchrift.normal(10)));
                links.addElement(new Phrase("Match " + b.match() + ", Scheiben " + b.scheibe() + " und " + (b.scheibe() + 1), PdfSchrift.fett(16)));
                kopf.addCell(links);
                kopf.addCell(basis == null ? ohneRahmen() : pdf.qrZelle(basis + "/eingabe/liga/" + w.liga().id() + "/" + b.id(), 22));
                pdf.element(kopf);
                pdf.element(mannschaft("A", b.a(), b.scheibe(), aufgestellt(m.meldelisteA(), m.aufstellungA())));
                pdf.element(mannschaft("B", b.b(), b.scheibe() + 1, aufgestellt(m.meldelisteB(), m.aufstellungB())));
                PdfPTable u = tabelle(1, 1, 1);
                for (String s : List.of("Unterschrift " + b.a().name(), "Unterschrift " + b.b().name(), "Kampfrichter")) {
                    PdfPCell c = zelle(s, PdfSchrift.grau(8), 46);
                    c.setVerticalAlignment(Element.ALIGN_BOTTOM);
                    c.setHorizontalAlignment(Element.ALIGN_LEFT);
                    u.addCell(c);
                }
                pdf.element(u);
                pdf.hinweis("Gewonnener Satz 2 Punkte, gleiche Ringe je 1 Punkt. Ende bei 6 Satzpunkten. Abzug: 10 Ringe je Verstoß. "
                        + "Der Code öffnet die Eingabe am Tablet. Der unterschriebene Zettel gilt. "
                        + "Jede Mannschaft schreibt ihr eigenes Exemplar. Weichen beide voneinander ab, entscheidet der Kampfrichter.");
            }
        });
    }

    private static List<Meldung> aufgestellt(List<Meldung> liste, List<Long> ids) {
        return liste.stream().filter(m -> ids.contains(m.id())).toList();
    }

    private static PdfPTable mannschaft(String seite, Seite s, int scheibe, List<Meldung> schuetzen) {
        PdfPTable t = tabelle(1, 1, 1, 1, 1, 1, 1, 1.2f, 1.2f, 1.3f, 1.3f);
        PdfPCell n = zelle(seite + "  " + s.name() + "  (Scheibe " + scheibe + ")", PdfSchrift.fett(13), 24);
        n.setColspan(11);
        n.setHorizontalAlignment(Element.ALIGN_LEFT);
        t.addCell(n);
        StringBuilder namen = new StringBuilder("Schützen: ");
        for (int i = 0; i < Ligaregel.SCHUETZEN; i++) {
            namen.append(i < schuetzen.size() ? schuetzen.get(i).startnummer() + " " + schuetzen.get(i).name() + (schuetzen.get(i).auslaender() ? " (A)" : "")
                    : "Nr. ___  _________________").append(i < Ligaregel.SCHUETZEN - 1 ? "    " : "");
        }
        PdfPCell sch = zelle(namen.toString(), PdfSchrift.normal(9), 24);
        sch.setColspan(11);
        sch.setHorizontalAlignment(Element.ALIGN_LEFT);
        t.addCell(sch);
        for (String k : List.of("Satz", "1", "2", "3", "4", "5", "6", "Summe", "Abzug", "Punkte", "Stand")) t.addCell(zelle(k, PdfSchrift.fett(9), 16));
        for (int i = 1; i <= Ligaregel.SAETZE; i++) {
            t.addCell(zelle(String.valueOf(i), PdfSchrift.fett(11), 27));
            for (int k = 0; k < 10; k++) t.addCell(zelle("", PdfSchrift.normal(9), 27));
        }
        return t;
    }

    private static PdfPTable tabelle(float... breiten) {
        PdfPTable t = new PdfPTable(breiten);
        t.setWidthPercentage(100);
        t.setSpacingBefore(10);
        return t;
    }

    private static PdfPCell ohneRahmen() {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        return c;
    }

    private static PdfPCell zelle(String text, Font f, float hoehe) {
        PdfPCell c = new PdfPCell(new Phrase(text, f));
        c.setMinimumHeight(hoehe);
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return c;
    }

    // ---------------------------------------------------------------- Ergebnis und Tabelle

    private byte[] wettkampftag(long id, int nummer) {
        LigaLeser.Stand s = leser.lies(id);
        Tag t = s.tag(nummer);
        if (!t.gesetzt()) throw new IllegalArgumentException("Für diesen Wettkampftag gibt es noch keinen Spielplan.");
        return PdfDokument.erzeuge(kopf(t.fertig() ? "Ergebnis" : "Vorläufiges Ergebnis", s.kopf(), t), pdf -> {
            pdf.tabelle(tabelle("Tabelle nach dem " + nummer + ". Wettkampftag", s.tabelle(nummer)));
            PdfTabelle m = new PdfTabelle("Matches", zahl("Match", 7), text("Mannschaften", 34), text("Sätze", 30), zahl("Satzpunkte", 14), zahl("Matchpunkte", 15));
            for (Begegnung b : s.amTag(nummer)) {
                if (b.status() == Status.SPIELFREI) continue;
                m.zeile(b.match(), name(b.a()) + " gegen " + name(b.b()), saetze(b), punkte(b, b.stand().satzpunkteA(), b.stand().satzpunkteB(), true),
                        punkte(b, b.stand().matchpunkteA(), b.stand().matchpunkteB(), b.stand().fertig()));
            }
            pdf.tabelle(m);
            fuss(pdf, s, nummer);
        });
    }

    private static String saetze(Begegnung b) {
        if (b.status() == Status.GESTRICHEN) return "gestrichen";
        if (b.wertung() != Wertung.GESCHOSSEN) {
            String warum = b.grund() == null ? "kampflos" : b.grund().bezeichnung();
            if (b.saetze().isEmpty()) return warum;
            boolean a = b.wertung() == Wertung.B_VERLIERT;
            return warum + ", " + (a ? b.a() : b.b()).name() + " allein: "
                    + b.saetze().stream().map(x -> String.valueOf(a ? x.gewertet().gewertetA() : x.gewertet().gewertetB())).collect(Collectors.joining("  "));
        }
        return b.saetze().stream().map(x -> x.gewertet().gewertetA() + ":" + x.gewertet().gewertetB()).collect(Collectors.joining("  "));
    }

    private static String punkte(Begegnung b, int x, int y, boolean da) {
        return b.status() == Status.GESTRICHEN || b.status() == Status.OFFEN || !da ? "" : x + " : " + y;
    }

    private static PdfTabelle tabelle(String titel, List<Zeile> zeilen) {
        PdfTabelle t = new PdfTabelle(titel, zahl("Platz", 7), text("Mannschaft", 43), zahl("Matches", 10), zahl("Satzpunkte", 14), zahl("Differenz", 11), zahl("Matchpunkte", 15));
        for (Zeile z : zeilen) {
            if (z.gestrichen() != null) t.zeile("", z.name() + " (gestrichen)", "", "", "", "");
            else t.zeile(z.platz(), z.name(), z.matches(), z.satzpunkte() + " : " + z.gegenSatzpunkte(), (z.differenz() > 0 ? "+" : "") + z.differenz(), z.matchpunkte() + " : " + z.gegenMatchpunkte());
        }
        return t;
    }

    private byte[] tabelle(long id) {
        LigaLeser.Stand s = leser.lies(id);
        int bis = s.tage().stream().filter(Tag::gesetzt).mapToInt(Tag::nummer).max().orElse(0);
        String titel = s.kopf().abschluss() == LigaDaten.Abschluss.GESTRICHEN ? "Saison gestrichen" : s.kopf().abschluss() != null ? "Abschlusstabelle" : "Tabelle";
        return PdfDokument.erzeuge(kopf(titel, s.kopf(), null), pdf -> {
            pdf.tabelle(tabelle(bis == 0 ? "Noch kein Wettkampftag" : "Stand nach dem " + bis + ". Wettkampftag", s.tabelle(bis)));
            if (LigaService.aufAbstieg(s.kopf()) != null) pdf.hinweis(LigaService.aufAbstieg(s.kopf()));
            fuss(pdf, s, bis);
        });
    }

    private static void fuss(PdfDokument pdf, LigaLeser.Stand s, int bis) {
        for (LigaDaten.Mannschaft m : s.mannschaften()) if (m.gestrichen() != null) pdf.hinweis(m.name() + " ist gestrichen: " + m.gestrichen() + ". Alle Ergebnisse mit dieser Mannschaft zählen nicht.");
        s.abzuege().forEach((id, n) -> { if (n > 0) pdf.hinweis(s.mannschaft(id).name() + ": " + n + (n == 1 ? " Satzpunkt" : " Satzpunkte") + " abgezogen."); });
        pdf.hinweis("Reihenfolge: Matchpunkte, dann Satzpunktdifferenz, dann direkter Vergleich"
                + (s.kopf().ausschreibung().vergleichNurAktuellerTag(bis, s.tage().size()) ? " am aktuellen Wettkampftag." : ".") + (s.vorlaeufig(bis) ? " Vorläufig, es fehlen noch unterschriebene Zettel." : ""));
    }

    // ---------------------------------------------------------------- HTML

    /** Eine Seite für die Internetseite des Vereins, ohne Namen von Schützen. */
    public String html(long id) {
        LigaLeser.Stand s = leser.lies(id);
        int bis = s.tage().stream().filter(Tag::gesetzt).mapToInt(Tag::nummer).max().orElse(0);
        StringBuilder h = new StringBuilder("<!DOCTYPE html>\n<html lang=\"de\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><title>")
                .append(esc(s.kopf().name())).append("</title><style>body{font-family:sans-serif;max-width:60rem;margin:2rem auto;padding:0 1rem}table{border-collapse:collapse;width:100%}"
                        + "th,td{text-align:left;padding:.35rem .6rem;border-bottom:1px solid #ccc}.z{text-align:right}</style></head><body><h1>").append(esc(s.kopf().name()))
                .append("</h1><p>Saison ").append(s.kopf().saisonText()).append(", Stand ").append(STAND.format(LocalDateTime.now())).append(s.vorlaeufig(bis) ? ", vorläufig" : "")
                .append("</p><h2>Tabelle</h2><table><tr><th class=\"z\">Platz</th><th>Mannschaft</th><th class=\"z\">Matches</th><th class=\"z\">Satzpunkte</th><th class=\"z\">Differenz</th><th class=\"z\">Matchpunkte</th></tr>");
        for (Zeile z : s.tabelle(bis)) {
            h.append("<tr><td class=\"z\">").append(z.platz() == null ? "" : z.platz()).append("</td><td>").append(esc(z.name())).append(z.gestrichen() == null ? "" : " (gestrichen)");
            for (String w : z.gestrichen() != null ? List.of("", "", "", "") : List.of("" + z.matches(), z.satzpunkte() + " : " + z.gegenSatzpunkte(), "" + z.differenz(), z.matchpunkte() + " : " + z.gegenMatchpunkte())) {
                h.append("</td><td class=\"z\">").append(w);
            }
            h.append("</td></tr>\n");
        }
        h.append("</table>");
        if (LigaService.aufAbstieg(s.kopf()) != null) h.append("<p>").append(esc(LigaService.aufAbstieg(s.kopf()))).append("</p>");
        for (Tag t : s.tage()) {
            if (!t.gesetzt()) continue;
            h.append("<h2>").append(t.nummer()).append(". Wettkampftag").append(t.datum() == null ? "" : ", " + TAG.format(t.datum())).append(t.ort() == null ? "" : ", " + esc(t.ort())).append("</h2><table>");
            for (Begegnung b : s.amTag(t.nummer())) {
                if (b.status() == Status.SPIELFREI) continue;
                h.append("<tr><td>Match ").append(b.match()).append("</td><td>").append(esc(name(b.a()))).append(" gegen ").append(esc(name(b.b()))).append("</td><td>")
                        .append(esc(saetze(b))).append("</td><td class=\"z\">").append(punkte(b, b.stand().satzpunkteA(), b.stand().satzpunkteB(), true)).append("</td></tr>\n");
            }
            h.append("</table>");
        }
        return h.append("</body></html>\n").toString();
    }

    private static String esc(String s) {
        return org.springframework.web.util.HtmlUtils.htmlEscape(s, "UTF-8");
    }
}
