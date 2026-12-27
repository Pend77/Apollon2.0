package de.apollon.server.druck;

import de.apollon.server.druck.DruckService.Druckdaten;
import de.apollon.server.druck.DruckService.MannschaftDaten;
import de.apollon.server.druck.DruckService.Person;
import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfFlagge;
import de.apollon.server.pdf.PdfTabelle;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Listen für W4 als PDF (14 M10): Startliste, alphabetische Liste, Vereinsliste, Mannschaftsliste, Verbandsliste. */
@Service
@Transactional(readOnly = true)
public class ListenPdf {

    private final DruckService druck;
    private final de.apollon.server.logo.LogoService logos;

    public ListenPdf(DruckService druck, de.apollon.server.logo.LogoService logos) {
        this.druck = druck;
        this.logos = logos;
    }

    /** Je Startgruppe eine neue Seite, sortiert nach Scheibe (Handbuch 19.9). */
    public byte[] startliste(long turnierId) {
        Druckdaten d = druck.daten(turnierId);
        byte[] logo = logos.bytes(turnierId);
        boolean pflock = d.teilnehmer().stream().anyMatch(p -> p.pflock() != null);
        boolean land = d.turnier().international();
        boolean mannschaft = d.teilnehmer().stream().anyMatch(p -> p.mannschaft() != null);
        return PdfDokument.erzeugeBlaetter(kopf("Startliste", d), pdf -> {
            boolean erste = true;
            for (DruckService.Durchgang g : d.durchgaenge()) {
                if (!erste) pdf.neueSeite();
                erste = false;
                pdf.blattkopf(g.titel(), "Startliste, " + Druckzeiten.wann(g.datum(), g.startzeit()) + ort(d), logo);
                List<Person> dabei = d.teilnehmer().stream().filter(p -> p.durchgang() == g.nummer()).toList();
                if (dabei.isEmpty()) {
                    pdf.absatz("In dieser Startgruppe schießt niemand.");
                    continue;
                }
                List<PdfTabelle.Spalte> s = new ArrayList<>(List.of(PdfTabelle.text(d.turnier().scheibenwort(), 12),
                        PdfTabelle.text("Nr.", 6), PdfTabelle.text("Name", 27)));
                if (land) s.add(PdfTabelle.text("Land", 9));
                s.add(PdfTabelle.text("Verein", 28));
                s.add(PdfTabelle.text("Klasse", 24));
                if (pflock) s.add(PdfTabelle.text("Pflock", 9));
                if (mannschaft) s.add(PdfTabelle.text("Mannschaft", 18));
                PdfTabelle tab = new PdfTabelle(null, s.toArray(PdfTabelle.Spalte[]::new));
                for (Person p : dabei) {
                    List<Object> w = new ArrayList<>();
                    w.add(platz(p));
                    w.add(p.startnummer());
                    w.add(name(p));
                    if (land) w.add(p.nation() == null ? null : new PdfFlagge.Land(p.nation()));
                    w.add(p.verein());
                    w.add(p.klasse());
                    if (pflock) w.add(p.pflock() == null ? null : p.pflock().bezeichnung());
                    if (mannschaft) w.add(p.mannschaft());
                    tab.zeile(w.toArray());
                }
                pdf.tabelle(tab);
            }
        });
    }

    /** Alle Teilnehmer alphabetisch mit Startgruppe, Tag und Uhrzeit (Handbuch 19.7). */
    public byte[] alphabetisch(long turnierId) {
        Druckdaten d = druck.daten(turnierId);
        boolean gruppen = d.durchgaenge().size() > 1;
        boolean m = d.turnier().meisterschaft();
        return PdfDokument.erzeuge(kopf("Teilnehmer alphabetisch", d, logos.bytes(turnierId)), m && gruppen, pdf -> {
            List<PdfTabelle.Spalte> s = new ArrayList<>(List.of(PdfTabelle.text("Name", 25), PdfTabelle.text("Verein", 25), PdfTabelle.text("Klasse", 21)));
            if (gruppen) s.add(PdfTabelle.text("Startgruppe", 30));
            s.add(PdfTabelle.text(d.turnier().scheibenwort(), 11));
            if (m) {
                s.add(PdfTabelle.text("Geboren", 13));
                s.add(PdfTabelle.text("Pass", 11));
            }
            PdfTabelle tab = new PdfTabelle(null, s.toArray(PdfTabelle.Spalte[]::new));
            for (Person p : sortiert(d.teilnehmer())) {
                List<Object> w = new ArrayList<>(List.of(name(p), leer(p.verein()), p.klasse()));
                if (gruppen) w.add(gruppe(d, p));
                w.add(platz(p));
                if (m) {
                    w.add(p.geburtsdatum() == null ? null : Druckzeiten.DATUM.format(p.geburtsdatum()));
                    w.add(p.passnummer());
                }
                tab.zeile(w.toArray());
            }
            pdf.tabelle(tab);
        });
    }

    /** Je Verein ein Blatt zum Mitgeben. */
    public byte[] vereinsliste(long turnierId) {
        Druckdaten d = druck.daten(turnierId);
        byte[] logo = logos.bytes(turnierId);
        return PdfDokument.erzeugeBlaetter(kopf("Vereinsliste", d), pdf -> {
            boolean erste = true;
            for (VereinGruppe v : vereine(d)) {
                if (!erste) pdf.neueSeite();
                erste = false;
                pdf.blattkopf(v.name(), d.turnier().gesamttitel() + ", " + Druckzeiten.DATUM.format(d.turnier().datum()) + ort(d), logo);
                pdf.tabelle(teilnehmer(d, v.personen()));
            }
        });
    }

    /** Name, Klasse, Startgruppe mit Tag und Uhrzeit, Platz. Auch für die Vereinseinladung. */
    static PdfTabelle teilnehmer(Druckdaten d, List<Person> personen) {
        PdfTabelle tab = new PdfTabelle(null, PdfTabelle.text("Name", 26), PdfTabelle.text("Klasse", 24),
                PdfTabelle.text("Startgruppe", 33), PdfTabelle.text(d.turnier().scheibenwort(), 10), PdfTabelle.text("Nr.", 6));
        for (Person p : personen) tab.zeile(name(p), p.klasse(), gruppe(d, p), platz(p), p.startnummer());
        return tab;
    }

    public byte[] mannschaftsliste(long turnierId) {
        Druckdaten d = druck.daten(turnierId);
        return PdfDokument.erzeuge(kopf("Mannschaften", d, logos.bytes(turnierId)), pdf -> {
            if (d.mannschaften().isEmpty()) {
                pdf.absatz("Keine Mannschaften gemeldet.");
                return;
            }
            PdfTabelle tab = new PdfTabelle(null, PdfTabelle.text("Mannschaft", 25), PdfTabelle.text("Klasse", 22), PdfTabelle.text("Schützen", 50));
            for (MannschaftDaten m : d.mannschaften()) tab.zeile(m.name(), m.klasse(), String.join(", ", m.mitglieder()));
            pdf.tabelle(tab);
        });
    }

    /**
     * Je Landesverband eine neue Seite, sortiert nach Vereinsnummer, Verein und Name (Handbuch 19.10).
     *
     * @param verband nur dieser Verband, null = alle
     */
    public byte[] verbandsliste(long turnierId, String verband) {
        Druckdaten d = druck.daten(turnierId);
        byte[] logo = logos.bytes(turnierId);
        List<VerbandGruppe> gruppen = verbaende(d).stream().filter(v -> verband == null || Objects.equals(verband, v.schluessel())).toList();
        return PdfDokument.erzeugeBlaetter(kopf("Verbandsliste", d), pdf -> {
            boolean erste = true;
            for (VerbandGruppe v : gruppen) {
                if (!erste) pdf.neueSeite();
                erste = false;
                pdf.blattkopf(v.name(), "Verbandsliste, " + d.turnier().gesamttitel() + ", " + Druckzeiten.DATUM.format(d.turnier().datum()), logo);
                PdfTabelle tab = new PdfTabelle(null, PdfTabelle.text("Vereinsnr.", 14), PdfTabelle.text("Verein", 26), PdfTabelle.text("Name", 25),
                        PdfTabelle.text("Klasse", 22), PdfTabelle.text("Startgruppe", 25), PdfTabelle.text(d.turnier().scheibenwort(), 12));
                for (Person p : v.personen()) tab.zeile(p.vereinsnummer(), p.verein(), name(p), p.klasse(), gruppe(d, p), platz(p));
                pdf.tabelle(tab);
                pdf.hinweis(v.personen().size() == 1 ? "1 Teilnehmer" : v.personen().size() + " Teilnehmer");
            }
        });
    }

    // ------------------------------------------------------------------ gemeinsame Bausteine

    /** @param nummer Vereinsnummer, verband Kürzel des Landesverbands, beide null, wenn sie fehlen */
    record VereinGruppe(String name, String nummer, String verband, List<Person> personen, List<MannschaftDaten> mannschaften) {
        /** „RH_3124“, fehlt etwas, steht der Name des Vereins da (04 Nr. 74). */
        String dateianfang() {
            return Dateiname.sauber((verband == null ? "" : verband + "_") + (nummer == null ? name : nummer));
        }
    }

    record VerbandGruppe(String schluessel, String name, List<Person> personen, List<MannschaftDaten> mannschaften) {
        String dateianfang() {
            return Dateiname.sauber(schluessel.isEmpty() ? "ohne Landesverband" : schluessel);
        }
    }

    /** Vereine nach Landesverband, Vereinsnummer und Name. */
    static List<VereinGruppe> vereine(Druckdaten d) {
        return d.teilnehmer().stream().map(p -> leer(p.verein())).distinct().map(v -> {
            List<Person> xs = sortiert(d.teilnehmer().stream().filter(p -> leer(p.verein()).equals(v)).toList());
            return new VereinGruppe(v.isEmpty() ? "ohne Verein" : v, xs.get(0).vereinsnummer(), xs.get(0).verband(), xs,
                    d.mannschaften().stream().filter(m -> leer(m.verein()).equals(v)).toList());
        }).sorted(Comparator.comparing(VereinGruppe::verband, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(VereinGruppe::nummer, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(VereinGruppe::name, deutsch())).toList();
    }

    static List<VerbandGruppe> verbaende(Druckdaten d) {
        List<VereinGruppe> vereine = vereine(d);
        return vereine.stream().map(v -> leer(v.verband())).distinct().map(lv -> {
            List<VereinGruppe> dazu = vereine.stream().filter(v -> leer(v.verband()).equals(lv)).toList();
            List<Person> xs = dazu.stream().flatMap(v -> v.personen().stream()).toList();
            String name = lv.isEmpty() ? "Ohne Landesverband" : xs.get(0).verbandName() == null ? lv : xs.get(0).verbandName() + " (" + lv + ")";
            return new VerbandGruppe(lv, name, xs, dazu.stream().flatMap(v -> v.mannschaften().stream()).toList());
        }).toList();
    }

    static List<Person> sortiert(List<Person> xs) {
        return xs.stream().sorted(Comparator.comparing(ListenPdf::name, deutsch())).toList();
    }

    /** Collator ist nicht für mehrere Threads gleichzeitig gedacht, darum je Aufruf ein eigener. */
    private static Comparator<String> deutsch() {
        Collator c = Collator.getInstance(Locale.GERMANY);
        return c::compare;
    }

    static String name(Person p) {
        return p.nachname() + ", " + p.vorname();
    }

    static String platz(Person p) {
        return p.scheibe() == null ? "" : p.scheibe() + (p.position() == null ? "" : String.valueOf(p.position()));
    }

    static String gruppe(Druckdaten d, Person p) {
        return (d.durchgaenge().size() > 1 ? p.durchgang() + " am " : "") + termin(d, p);
    }

    static String termin(Druckdaten d, Person p) {
        return d.durchgaenge().stream().filter(g -> g.nummer() == p.durchgang()).findFirst()
                .map(g -> Druckzeiten.wann(g.datum(), g.startzeit())).orElse("");
    }

    static String ort(Druckdaten d) {
        return d.turnier().ort() == null || d.turnier().ort().isBlank() ? "" : ", " + d.turnier().ort();
    }

    static String leer(String s) {
        return s == null ? "" : s;
    }

    public String dateiname(String titel, long turnierId) {
        return Dateiname.sauber(titel + " " + druck.daten(turnierId).turnier().name()) + ".pdf";
    }

    static PdfDokument.Kopf kopf(String titel, Druckdaten d) {
        return kopf(titel, d, null);
    }

    static PdfDokument.Kopf kopf(String titel, Druckdaten d, byte[] logo) {
        return new PdfDokument.Kopf(titel, d.turnier().gesamttitel() + ", " + Druckzeiten.DATUM.format(d.turnier().datum()) + ort(d),
                logo, LocalDateTime.now());
    }
}
