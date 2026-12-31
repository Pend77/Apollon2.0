package de.apollon.server.abschluss;

import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfSchrift;
import de.apollon.server.pdf.PdfTabelle;
import de.apollon.server.turnier.Durchgang;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.openpdf.text.Chunk;
import org.openpdf.text.Phrase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static de.apollon.server.pdf.PdfTabelle.text;
import static de.apollon.server.pdf.PdfTabelle.zahl;

/**
 * Ergebnisliste als PDF (07_Neue_Anforderungen A1). Gleicher Inhalt wie die Druckansicht {@code /druck/:id/ERGEBNISLISTE},
 * die Daten kommen aus {@link ErgebnisService#ergebnisse}.
 */
@Service
@Transactional(readOnly = true)
public class ErgebnislistePdf {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");

    private final ErgebnisService ergebnisse;
    private final TurnierRepository turniere;
    private final de.apollon.server.logo.LogoService logos;

    public ErgebnislistePdf(ErgebnisService ergebnisse, TurnierRepository turniere, de.apollon.server.logo.LogoService logos) {
        this.logos = logos;
        this.ergebnisse = ergebnisse;
        this.turniere = turniere;
    }

    /** @param durchgang null = Gesamtliste, sonst nur diese Startgruppe (Aushang nach der Startgruppe) */
    public byte[] erzeuge(long turnierId, Integer durchgang) {
        return erzeuge(turnierId, durchgang, false);
    }

    /** @param nurRunde in der zweiten Runde ohne die erste (14 M20) */
    public byte[] erzeuge(long turnierId, Integer durchgang, boolean nurRunde) {
        Turnier t = turniere.findById(turnierId).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
        ErgebnisService.Ergebnisse e = ergebnisse.ergebnisse(turnierId, durchgang, nurRunde);
        PdfDokument.Kopf kopf = new PdfDokument.Kopf(e.gesamttitel(), untertitel(t, e, durchgang), logos.bytes(turnierId), LocalDateTime.now());
        return PdfDokument.erzeuge(kopf, pdf -> {
            if (e.geaendertNachAbschluss() != null) pdf.absatz(vermerk(e.geaendertNachAbschluss()));
            if (e.einspruchMinuten() != null) pdf.absatz(einspruch(e.einspruchMinuten(), e.einspruchBis()));
            if (e.ersteRunde() != null) pdf.absatz("Gesamtergebnis aus beiden Runden. Die Durchgänge beginnen mit denen der ersten Runde (" + e.ersteRunde() + ").");
            else if (nurRunde) pdf.absatz("Nur diese Runde, ohne die Ergebnisse der ersten.");
            if (e.klassen().isEmpty() && e.mannschaften().isEmpty()) pdf.absatz("Es gibt noch keine Ergebnisse.");
            for (ErgebnisService.KlassenListe k : e.klassen()) {
                // Dritter Zähler nur, wenn das Regelwerk ihn hat (07 B3). Dann wird der Name etwas schmaler.
                boolean drei = e.zaehler3() != null;
                // Spalte Rekord nur in Klassen mit neuem Rekord (07 F2), dann werden Name und Verein schmaler
                boolean rekord = k.zeilen().stream().anyMatch(z -> z.rekord() != null);
                int breit = (drei ? 19 : 22) - (rekord ? 5 : 0);
                List<PdfTabelle.Spalte> spalten = new ArrayList<>(List.of(zahl("Platz", 5), text("Name", breit),
                        text("Verein", breit), zahl("Durchgänge", 14), zahl("Ringe", 7),
                        zahl(e.zaehler1(), 6), zahl(e.zaehler2(), 6)));
                if (drei) spalten.add(zahl(e.zaehler3(), 6));
                spalten.add(text("", 3));
                if (rekord) spalten.add(text("Rekord", 10));
                // Land mit Flagge nur bei internationalen Turnieren (07 C5)
                if (t.isInternational()) spalten.add(2, text("Land", 8));
                PdfTabelle tab = new PdfTabelle(k.name(), spalten.toArray(PdfTabelle.Spalte[]::new));
                for (ErgebnisService.Zeile z : k.zeilen()) {
                    List<Object> werte = new ArrayList<>(java.util.Arrays.asList(z.platz(), z.nachname() + ", " + z.vorname() + (z.gaststarter() ? " (Gaststarter)" : ""),
                            z.verein(), z.distanzen().stream().map(String::valueOf).collect(Collectors.joining(" / ")),
                            z.vollstaendig() ? z.ringe() : null,
                            z.vollstaendig() ? z.zaehler1() : null,
                            z.vollstaendig() ? z.zaehler2() : null));
                    if (drei) werte.add(z.vollstaendig() ? z.zaehler3() : null);
                    werte.add(z.ausFinale() ? "F" : z.kennzeichen());
                    if (rekord) werte.add(z.rekord());
                    if (t.isInternational()) werte.add(2, z.nation() == null ? null : new de.apollon.server.pdf.PdfFlagge.Land(z.nation()));
                    tab.zeile(werte.toArray());
                }
                pdf.tabelle(tab);
                if (k.ohneTitel() != null) pdf.hinweis(k.ohneTitel());
            }
            for (ErgebnisService.MannschaftListe m : e.mannschaften()) {
                boolean rekord = m.zeilen().stream().anyMatch(z -> z.rekord() != null);
                PdfTabelle tab = rekord
                        ? new PdfTabelle("Mannschaft " + m.titel(), zahl("Platz", 7), text("Mannschaft", 26),
                        text("Schützen", 38), zahl("Ringe", 12), text("Rekord", 10))
                        : new PdfTabelle("Mannschaft " + m.titel(),
                        zahl("Platz", 7), text("Mannschaft", 30), text("Schützen", 42), zahl("Ringe", 12));
                for (ErgebnisService.MannschaftZeile z : m.zeilen()) {
                    Object ringe = z.geplatzt() ? "nicht gewertet" : z.punkte() != null ? z.punkte() : z.ringe();
                    String team = z.vereinszusatz() == null ? z.name() : z.name() + "\n" + z.vereinszusatz();
                    if (rekord) tab.zeile(z.platz(), team, mitglieder(z), ringe, z.rekord());
                    else tab.zeile(z.platz(), team, mitglieder(z), ringe);
                }
                pdf.tabelle(tab);
                if (m.ohneEhrung() != null) pdf.hinweis(m.ohneEhrung());
            }
            String legende = e.rekordlegende();
            if (legende != null) pdf.hinweis(legende);
            if (!e.gesamtfinale().isEmpty()) {
                PdfTabelle tab = new PdfTabelle("Finale aller Bogenklassen",
                        zahl("Platz", 5), text("Name", 35), text("Verein", 35), text("Klasse", 25));
                e.gesamtfinale().forEach(g -> tab.zeile(g.platz(), g.name(), g.verein(), g.klasse()));
                pdf.tabelle(tab);
            }
            pdf.hinweis("F = Platz aus dem Finale, S = Stechen, L = Los (nur für die Setzliste).");
        });
    }

    /** Ende der Einspruchsfrist auf Seite 1 (DBSV WKO 1.10.4). Gleicher Text wie in der Druckansicht. */
    static String einspruch(int minuten, LocalDateTime bis) {
        return bis == null
                ? "Einsprüche sind bis " + minuten + " Minuten nach dem Aushang möglich."
                : "Einsprüche sind bis " + UHRZEIT.format(bis) + " Uhr möglich (" + minuten + " Minuten nach dem ersten Aushang).";
    }

    /** Vermerk nach Änderungen am abgeschlossenen Turnier (07 A2). Gleicher Text wie in der Druckansicht. */
    static String vermerk(LocalDateTime wann) {
        return "Nach dem Abschluss geändert am " + DATUM.format(wann) + " um " + UHRZEIT.format(wann)
                + " Uhr. Die Änderungen stehen im Änderungsprotokoll.";
    }

    /** Dateiname für den Download, z. B. "Ergebnisliste Kreismeisterschaft Halle 2. Startgruppe.pdf". */
    public String dateiname(long turnierId, Integer durchgang) {
        String name = turniere.findById(turnierId).map(Turnier::getName).orElse("Turnier");
        String sauber = name.replaceAll("[\\\\/:*?\"<>|]", " ").replaceAll("\\s+", " ").trim();
        return "Ergebnisliste " + sauber + (durchgang == null ? "" : " " + durchgang + ". Startgruppe") + ".pdf";
    }

    /** Wie in der Druckansicht: "Ergebnisliste, Halle, 16.01.2027, Musterstadt" oder mit Startgruppe und Startzeit. */
    private static String untertitel(Turnier t, ErgebnisService.Ergebnisse e, Integer durchgang) {
        boolean zwischenstand = e.klassen().stream().anyMatch(k -> k.zeilen().stream().anyMatch(z -> !z.vollstaendig()));
        // Solange nicht alle Ergebnisse amtlich sind, ist die Liste vorläufig (07 D1 Punkt 6)
        StringBuilder s = new StringBuilder(zwischenstand ? "Zwischenstand" : e.amtlich() ? "Ergebnisliste" : "Vorläufige Ergebnisliste");
        if (durchgang != null) {
            s.append(", ").append(durchgang).append(". Startgruppe");
            t.getDurchgangsplan().stream().filter(d -> d.getNummer() == durchgang).findFirst()
                    .map(ErgebnislistePdf::startzeit).filter(z -> !z.isEmpty()).ifPresent(z -> s.append(", ").append(z));
        } else {
            s.append(", ").append(e.typBezeichnung());
            if (e.datum() != null) s.append(", ").append(DATUM.format(e.datum()));
        }
        if (e.ort() != null && !e.ort().isBlank()) s.append(", ").append(e.ort());
        return s.toString();
    }

    /** "Freitag, 15.01.2027, 18:00 Uhr" */
    private static String startzeit(Durchgang d) {
        LocalDate tag = d.getDatum() != null ? d.getDatum() : d.getStartzeit() == null ? null : d.getStartzeit().toLocalDate();
        if (tag == null) return "";
        String s = tag.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.GERMAN) + ", " + DATUM.format(tag);
        return d.getStartzeit() == null ? s : s + ", " + UHRZEIT.format(d.getStartzeit()) + " Uhr";
    }

    /** Mitglieder mit Ringen, Streichergebnisse durchgestrichen. */
    private static Phrase mitglieder(ErgebnisService.MannschaftZeile z) {
        float g = PdfTabelle.schriftgroesse();
        Phrase p = new Phrase();
        for (int i = 0; i < z.mitglieder().size(); i++) {
            ErgebnisService.Mitglied m = z.mitglieder().get(i);
            String text = m.name() + (m.ringe() == null ? "" : " " + m.ringe()) + (m.rechnung() == null ? "" : " " + m.rechnung());
            p.add(new Chunk(text, m.gestrichen() ? PdfSchrift.durchgestrichen(g) : PdfSchrift.normal(g)));
            if (i < z.mitglieder().size() - 1) p.add(new Chunk(", ", PdfSchrift.normal(g)));
        }
        return p;
    }
}
