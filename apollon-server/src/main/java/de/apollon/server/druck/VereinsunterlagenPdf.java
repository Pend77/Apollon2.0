package de.apollon.server.druck;

import de.apollon.server.druck.DruckService.Druckdaten;
import de.apollon.server.druck.DruckService.Person;
import de.apollon.server.druck.ListenPdf.VerbandGruppe;
import de.apollon.server.druck.ListenPdf.VereinGruppe;
import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfSchrift;
import de.apollon.server.pdf.PdfTabelle;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Unterlagen für Vereine und Landesverbände (14 M10, Handbuch 19.8 bis 19.13): Startkarten, Vereinseinladung, Startgeld
 * je Verein und Abrechnung mit dem Landesverband. Jede lässt sich ganz oder für einen Verein oder Verband allein setzen.
 */
@Service
@Transactional(readOnly = true)
public class VereinsunterlagenPdf {

    private static final int KARTEN_JE_REIHE = 2;

    private final DruckService druck;
    private final TurnierRepository turniere;
    private final de.apollon.server.logo.LogoService logos;

    public VereinsunterlagenPdf(DruckService druck, TurnierRepository turniere, de.apollon.server.logo.LogoService logos) {
        this.druck = druck;
        this.turniere = turniere;
        this.logos = logos;
    }

    private static List<VereinGruppe> auswahl(Druckdaten d, String verein) {
        return ListenPdf.vereine(d).stream().filter(v -> verein == null || v.name().equals(verein)).toList();
    }

    /** Zwei Karten je Reihe zum Ausschneiden, nach Vereinen sortiert. */
    public byte[] startkarten(long turnierId, String verein) {
        Druckdaten d = druck.daten(turnierId);
        return PdfDokument.erzeugeBlaetter(ListenPdf.kopf("Startkarten", d), pdf -> {
            boolean erste = true;
            for (VereinGruppe v : auswahl(d, verein)) {
                if (!erste) pdf.neueSeite();
                erste = false;
                PdfPTable tab = new PdfPTable(KARTEN_JE_REIHE);
                tab.setWidthPercentage(100);
                tab.getDefaultCell().setBorder(Rectangle.NO_BORDER);
                for (Person p : v.personen()) tab.addCell(karte(d, p));
                tab.completeRow();
                pdf.element(tab);
            }
        });
    }

    private static PdfPCell karte(Druckdaten d, Person p) {
        PdfPCell c = new PdfPCell();
        c.setPadding(9);
        c.setMinimumHeight(128);
        c.setBorder(Rectangle.BOX);
        c.setBorderWidth(0.5f);
        c.setBorderColor(java.awt.Color.GRAY);
        c.addElement(new Paragraph(d.turnier().gesamttitel(), PdfSchrift.fett(9)));
        c.addElement(new Paragraph(18, p.vorname() + " " + p.nachname(), PdfSchrift.fett(14)));
        if (p.verein() != null) c.addElement(new Paragraph(p.verein(), PdfSchrift.normal(10)));
        c.addElement(new Paragraph(p.klasse() + (p.pflock() == null ? "" : ", Pflock " + p.pflock().bezeichnung()), PdfSchrift.normal(10)));
        c.addElement(new Paragraph((d.durchgaenge().size() > 1 ? p.durchgang() + ". Startgruppe, " : "") + ListenPdf.termin(d, p), PdfSchrift.normal(10)));
        String platz = ListenPdf.platz(p);
        String wo = (platz.isEmpty() ? "" : d.turnier().scheibenwort() + " " + platz)
                + (p.startnummer() == null ? "" : (platz.isEmpty() ? "" : ", ") + "Startnummer " + p.startnummer());
        if (!wo.isEmpty()) c.addElement(new Paragraph(wo, PdfSchrift.fett(12)));
        if (text(d.turnier().startkarte())) c.addElement(new Paragraph(d.turnier().startkarte(), PdfSchrift.normal(8)));
        return c;
    }

    /** Ein Blatt je Verein: Text, eigene Teilnehmer mit Startzeit, unten Bankverbindung und die Klassen. */
    public byte[] einladung(long turnierId, String verein) {
        Druckdaten d = druck.daten(turnierId);
        Turnier t = turnier(turnierId);
        byte[] logo = logos.bytes(turnierId);
        return PdfDokument.erzeugeBlaetter(ListenPdf.kopf("Vereinseinladung", d), pdf -> {
            boolean erste = true;
            for (VereinGruppe v : auswahl(d, verein)) {
                if (!erste) pdf.neueSeite();
                erste = false;
                pdf.blattkopf("Einladung: " + d.turnier().gesamttitel(), Druckzeiten.DATUM.format(d.turnier().datum()) + ListenPdf.ort(d), logo);
                pdf.ueberschrift("An " + v.name() + (v.nummer() == null ? "" : ", Vereinsnummer " + v.nummer()));
                if (text(d.turnier().einladung())) pdf.absatz(d.turnier().einladung());
                pdf.ueberschrift("Diese Schützen sind gemeldet");
                pdf.tabelle(ListenPdf.teilnehmer(d, v.personen()));
                pdf.element(unten(d, t));
            }
        });
    }

    /** Links Bankverbindung und Startgeld, rechts alle Klassen mit Limit (Handbuch 19.11). */
    private static PdfPTable unten(Druckdaten d, Turnier t) {
        PdfPTable tab = new PdfPTable(new float[]{1, 1.3f});
        tab.setWidthPercentage(100);
        tab.setSpacingBefore(10);
        PdfPCell links = ohneRahmen();
        links.setPaddingRight(12);
        links.addElement(new Paragraph("Startgeld", PdfSchrift.fett(12)));
        if (text(d.turnier().bankverbindung())) {
            links.addElement(new Paragraph("Bitte überweisen an:", PdfSchrift.normal(10)));
            links.addElement(new Paragraph(d.turnier().bankverbindung(), PdfSchrift.normal(10)));
        }
        if (t.getStartgeldMannschaft() != null) {
            links.addElement(new Paragraph("Je Mannschaft " + Druckzeiten.euro(t.getStartgeldMannschaft()), PdfSchrift.normal(10)));
        }
        tab.addCell(links);
        boolean limit = t.getKlassen().stream().anyMatch(k -> k.getZulassungRinge() != null);
        PdfPTable klassen = new PdfPTable(limit ? new float[]{3, 1.2f, 1} : new float[]{3, 1.2f});
        for (String s : limit ? List.of("Klasse", "Startgeld", "Limit") : List.of("Klasse", "Startgeld")) klassen.addCell(klein(s, true));
        for (Klasse k : t.getKlassen().stream().sorted(Comparator.comparingInt(Klasse::getNummer)).toList()) {
            klassen.addCell(klein(k.getName(), false));
            klassen.addCell(klein(k.getStartgeld() == null ? "" : Druckzeiten.euro(k.getStartgeld()), false));
            if (limit) klassen.addCell(klein(k.getZulassungRinge() == null ? "" : String.valueOf(k.getZulassungRinge()), false));
        }
        klassen.setWidthPercentage(100);
        PdfPCell rechts = ohneRahmen();
        rechts.addElement(klassen);
        tab.addCell(rechts);
        return tab;
    }

    /** Ein Blatt je Verein mit der Summe für Schützen und Mannschaften. */
    public byte[] startgeld(long turnierId, String verein) {
        Druckdaten d = druck.daten(turnierId);
        byte[] logo = logos.bytes(turnierId);
        return PdfDokument.erzeugeBlaetter(ListenPdf.kopf("Startgeld", d), pdf -> {
            boolean erste = true;
            for (VereinGruppe v : auswahl(d, verein)) {
                if (!erste) pdf.neueSeite();
                erste = false;
                pdf.blattkopf("Startgeld " + v.name(), d.turnier().gesamttitel() + ", " + Druckzeiten.DATUM.format(d.turnier().datum()) + ListenPdf.ort(d), logo);
                PdfTabelle tab = new PdfTabelle(null, PdfTabelle.text("Name", 34), PdfTabelle.text("Klasse", 30), PdfTabelle.zahl("Startgeld", 14));
                for (Person p : v.personen()) tab.zeile(ListenPdf.name(p), p.klasse(), Druckzeiten.euro(p.startgeld()));
                BigDecimal jeTeam = d.turnier().startgeldMannschaft();
                if (jeTeam != null) for (var m : v.mannschaften()) tab.zeile("Mannschaft " + m.name(), m.klasse(), Druckzeiten.euro(jeTeam));
                BigDecimal summe = summe(v.personen()).add(teams(d, v.mannschaften().size()));
                tab.zeile(fett("Summe"), "", fett(Druckzeiten.euro(summe)));
                pdf.tabelle(tab);
                if (text(d.turnier().bankverbindung())) pdf.absatz("Bitte überweisen an: " + d.turnier().bankverbindung());
            }
        });
    }

    /** Je Landesverband Starter und Mannschaften mit Startgeld und Summe (Handbuch 19.12). */
    public byte[] abrechnung(long turnierId, String verband) {
        Druckdaten d = druck.daten(turnierId);
        byte[] logo = logos.bytes(turnierId);
        List<VerbandGruppe> gruppen = ListenPdf.verbaende(d).stream().filter(v -> verband == null || Objects.equals(verband, v.schluessel())).toList();
        return PdfDokument.erzeugeBlaetter(ListenPdf.kopf("Abrechnung Landesverband", d), pdf -> {
            boolean erste = true;
            for (VerbandGruppe v : gruppen) {
                if (!erste) pdf.neueSeite();
                erste = false;
                pdf.blattkopf(v.name(), "Abrechnung Startgeld, " + d.turnier().gesamttitel() + ", " + Druckzeiten.DATUM.format(d.turnier().datum()), logo);
                PdfTabelle tab = new PdfTabelle(null, PdfTabelle.text("Vereinsnr.", 13), PdfTabelle.text("Verein", 28), PdfTabelle.text("Name", 26),
                        PdfTabelle.text("Klasse", 24), PdfTabelle.zahl("Startgeld", 13));
                for (Person p : v.personen()) tab.zeile(p.vereinsnummer(), p.verein(), ListenPdf.name(p), p.klasse(), Druckzeiten.euro(p.startgeld()));
                pdf.tabelle(tab);
                BigDecimal schuetzen = summe(v.personen());
                BigDecimal teams = teams(d, v.mannschaften().size());
                PdfTabelle s = new PdfTabelle(null, PdfTabelle.text("Zusammenfassung", 50), PdfTabelle.zahl("Anzahl", 14), PdfTabelle.zahl("Startgeld", 16));
                s.zeile("Starter", v.personen().size(), Druckzeiten.euro(schuetzen));
                s.zeile("Mannschaften", v.mannschaften().size(), Druckzeiten.euro(teams));
                s.zeile(fett("Summe"), "", fett(Druckzeiten.euro(schuetzen.add(teams))));
                pdf.tabelle(s);
                if (text(d.turnier().bankverbindung())) pdf.absatz("Bitte überweisen an: " + d.turnier().bankverbindung());
            }
        });
    }

    private static BigDecimal summe(List<Person> xs) {
        return xs.stream().map(Person::startgeld).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal teams(Druckdaten d, int zahl) {
        BigDecimal je = d.turnier().startgeldMannschaft();
        return je == null ? BigDecimal.ZERO : je.multiply(BigDecimal.valueOf(zahl));
    }

    private static Phrase fett(String s) {
        return new Phrase(s, PdfSchrift.fett(PdfTabelle.schriftgroesse()));
    }

    private static PdfPCell klein(String s, boolean kopf) {
        PdfPCell c = new PdfPCell(new Phrase(s, kopf ? PdfSchrift.fett(8) : PdfSchrift.normal(8)));
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderWidth(kopf ? 0.8f : 0.3f);
        c.setPaddingBottom(3);
        return c;
    }

    private static PdfPCell ohneRahmen() {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(0);
        return c;
    }

    private static boolean text(String s) {
        return s != null && !s.isBlank();
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
