package de.apollon.server.teilnehmer;

import de.apollon.domain.klassen.Dubletten;


import de.apollon.domain.planung.Startgruppenverteilung;
import de.apollon.domain.regelwerk.Klassenkennung;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.server.datei.Tabellendatei;
import de.apollon.server.ergebnis.ErgebnisRepository;
import de.apollon.server.finale.FinalmatchRepository;
import de.apollon.server.stamm.HoehermeldungRepository;
import de.apollon.server.stamm.Schuetze;
import de.apollon.server.stamm.SchuetzeRepository;
import de.apollon.server.stamm.Verein;
import de.apollon.server.stamm.VereinRepository;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Wizard 2 "Teilnehmer erfassen". */
@Service
@Transactional
public class TeilnehmerService {

    /** Angaben zu einem Teilnehmer, aus der Eingabe, dem Stamm oder einer Importzeile. */
    public record Angaben(String vorname, String nachname, String verein, String bogen, Geschlecht geschlecht,
                          LocalDate geburtsdatum, String passnummer, Integer klasseNummer, Integer durchgang,
                          Long schuetzeId, de.apollon.domain.planung.Wettkampfvorgabe.Auflage auflage, String nation,
                          de.apollon.domain.meldung.Weitermeldung.Wunsch weitermeldung, Integer vorleistung) {
        public Angaben(String vorname, String nachname, String verein, String bogen, Geschlecht geschlecht,
                       LocalDate geburtsdatum, String passnummer, Integer klasseNummer, Integer durchgang, Long schuetzeId,
                       de.apollon.domain.planung.Wettkampfvorgabe.Auflage auflage, String nation) {
            this(vorname, nachname, verein, bogen, geschlecht, geburtsdatum, passnummer, klasseNummer, durchgang, schuetzeId, auflage, nation, null, null);
        }

        public Angaben(String vorname, String nachname, String verein, String bogen, Geschlecht geschlecht,
                       LocalDate geburtsdatum, String passnummer, Integer klasseNummer, Integer durchgang, Long schuetzeId,
                       de.apollon.domain.planung.Wettkampfvorgabe.Auflage auflage) {
            this(vorname, nachname, verein, bogen, geschlecht, geburtsdatum, passnummer, klasseNummer, durchgang, schuetzeId, auflage, null);
        }

        public Angaben(String vorname, String nachname, String verein, String bogen, Geschlecht geschlecht,
                       LocalDate geburtsdatum, String passnummer, Integer klasseNummer, Integer durchgang, Long schuetzeId) {
            this(vorname, nachname, verein, bogen, geschlecht, geburtsdatum, passnummer, klasseNummer, durchgang, schuetzeId, null);
        }

        Angaben mitKlasse(Integer nummer) {
            return new Angaben(vorname, nachname, verein, bogen, geschlecht, geburtsdatum, passnummer, nummer, durchgang, schuetzeId,
                    auflage, nation, weitermeldung, vorleistung);
        }
    }

    /** auflagen: wählbare Auflagen der vorgeschlagenen Klasse, erste ist der Vorschlag. */
    public record Klassenvorschlag(Integer klasseNummer, String klasseName, String ermittelt, String hinweis,
                                   List<de.apollon.domain.planung.Wettkampfvorgabe.Auflage> auflagen) {
        Klassenvorschlag(Integer klasseNummer, String klasseName, String ermittelt, String hinweis) {
            this(klasseNummer, klasseName, ermittelt, hinweis, List.of());
        }
    }

    /** Wird geworfen, wenn der Schütze schon gemeldet zu sein scheint. Die Oberfläche fragt "Trotzdem anlegen?". */
    public static class MoeglicheDublette extends RuntimeException {
        public MoeglicheDublette(String meldung) {
            super(meldung);
        }
    }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final MannschaftRepository mannschaften;
    private final SchuetzeRepository schuetzen;
    private final VereinRepository vereine;
    private final HoehermeldungRepository hoehermeldungen;
    private final ErgebnisRepository ergebnisse;
    private final FinalmatchRepository finalmatches;
    private final de.apollon.server.protokoll.AenderungService protokoll;

    public TeilnehmerService(TurnierRepository turniere, TeilnehmerRepository teilnehmer,
                             MannschaftRepository mannschaften, SchuetzeRepository schuetzen, VereinRepository vereine,
                             HoehermeldungRepository hoehermeldungen, ErgebnisRepository ergebnisse,
                             FinalmatchRepository finalmatches, de.apollon.server.protokoll.AenderungService protokoll) {
        this.protokoll = protokoll;
        this.ergebnisse = ergebnisse;
        this.finalmatches = finalmatches;
        this.hoehermeldungen = hoehermeldungen;
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.mannschaften = mannschaften;
        this.schuetzen = schuetzen;
        this.vereine = vereine;
    }

    public Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }

    @Transactional(readOnly = true)
    public Klassenvorschlag klassenvorschlag(long turnierId, String bogen, Geschlecht geschlecht, LocalDate geburtsdatum) {
        return klassenvorschlag(turnier(turnierId), bogen, geschlecht, geburtsdatum);
    }

    Klassenvorschlag klassenvorschlag(Turnier t, String bogen, Geschlecht geschlecht, LocalDate geburtsdatum) {
        return klassenvorschlag(t, bogen, geschlecht, geburtsdatum, null);
    }

    /** @param hoehergemeldet Höhermeldung des Schützen für das Sportjahr des Turniers oder null (SpO 0.7.1.1) */
    Klassenvorschlag klassenvorschlag(Turnier t, String bogen, Geschlecht geschlecht, LocalDate geburtsdatum,
                                      Altersklasse hoehergemeldet) {
        if (bogen == null || geschlecht == null) return new Klassenvorschlag(null, null, null, null);
        var regeln = t.regeln();
        Set<Klassenkennung> angeboten = t.getKlassen().stream().map(Klasse::kennung).collect(Collectors.toSet());
        var v = regeln.klassenvorschlag(t.runde(), bogen, geschlecht, geburtsdatum, t.getDatum(),
                t.isFolgendesSportjahr(), hoehergemeldet == null ? null : hoehergemeldet.name(), angeboten);
        String ermittelt = regeln.klasse(t.runde(), v.ermittelt()).name();
        String hinweis = null;
        if (geburtsdatum == null) {
            hinweis = "Ohne Geburtsdatum wird die Herren- bzw. Damenklasse angenommen.";
        }
        if (v.klasse().isEmpty()) {
            return new Klassenvorschlag(null, null, ermittelt,
                    "Die Klasse " + ermittelt + " wird nicht angeboten und es gibt keine passende höhere.");
        }
        Klasse k = t.klasse(v.klasse().get()).orElseThrow();
        if (v.ausgewichen()) {
            hinweis = "Die Klasse " + ermittelt + " wird nicht angeboten. Vorschlag: " + k.getName() + ".";
        }
        return new Klassenvorschlag(k.getNummer(), k.getName(), ermittelt, hinweis, Auflagen.wahl(t, k));
    }

    /** Nachmeldung nach dem ersten Ergebnis wird protokolliert (07 A2). */
    public Teilnehmer anlegen(long turnierId, Angaben a, boolean trotzDublette) {
        var vorher = protokoll.bild(turnierId);
        Teilnehmer neu = anlegenOhneProtokoll(turnierId, a, trotzDublette);
        teilnehmer.flush();
        protokoll.vergleiche(neu.getTurnier(), vorher);
        return neu;
    }

    /** Angaben einer Importzeile mit der Klasse, in der die untere Meisterschaft meldet (14 M9). */
    record Meldeangaben(Angaben angaben, String hinweis) {
    }

    /**
     * Die meldende Stufe legt die Klasse fest (04 Nr. 74). Gibt es sie hier nicht, gilt wie ohne Angabe die Klasse nach
     * Alter und Bogen, mit Hinweis.
     */
    Meldeangaben mitMeldeklasse(Turnier t, TeilnehmerImport.Zeile z) {
        Angaben a = z.angaben();
        if (z.meldeklasse() == null) return new Meldeangaben(a, null);
        String gesucht = z.meldeklasse().trim();
        Optional<Klasse> k = t.getKlassen().stream().filter(x -> x.getName().equalsIgnoreCase(gesucht)).findFirst();
        if (k.isPresent()) return new Meldeangaben(a.mitKlasse(k.get().getNummer()), null);
        return new Meldeangaben(a, "Gemeldet für " + gesucht + ", die Klasse wird hier nicht angeboten.");
    }

    /** Klasse, in die diese Angaben führen, ohne etwas anzulegen. Prüft auch die Pflichtangaben. */
    Klasse klasseFuer(Turnier t, Angaben a) {
        Schuetze s = schuetzeFinden(a);
        pruefePflicht(t, a, s);
        return klasseWaehlen(t, a, s);
    }

    void vereinSetzen(Teilnehmer tn, String name) {
        tn.getSchuetze().setVerein(verein(name));
        neuFesthalten(tn);
    }

    /** Ein festgehaltener Teilnehmer übernimmt die Korrektur, sein Mixed-Team den Verein. */
    private void neuFesthalten(Teilnehmer tn) {
        if (!tn.isFestgehalten()) return;
        tn.festhalten();
        mannschaften.mitMitglied(tn.getId()).forEach(Mannschaft::vereineNeuFesthalten);
    }

    Teilnehmer anlegenOhneProtokoll(long turnierId, Angaben a, boolean trotzDublette) {
        Turnier t = turnier(turnierId);
        Schuetze s = schuetzeFinden(a);
        pruefePflicht(t, a, s);
        schuetzeAktualisieren(s, a);
        Klasse k = klasseWaehlen(t, a, s);
        if (!trotzDublette) pruefeDublette(t, s, k, null);
        Teilnehmer neu = new Teilnehmer(t, s, k, durchgang(a.durchgang(), k));
        if (a.auflage() != null) neu.setAuflage(pruefeAuflage(t, k, a.auflage()));
        if (a.weitermeldung() != null) neu.setWeitermeldung(a.weitermeldung());
        if (a.vorleistung() != null) neu.setVorleistung(a.vorleistung());
        s.gestartet(k.getBogenklasse(), t.getDatum());
        if (s.getId() == null) schuetzen.save(s);
        return teilnehmer.save(neu);
    }

    /** Jede Änderung nach dem ersten Ergebnis wird protokolliert, nach dem Aushang mit Begründung (07 A2). */
    public Teilnehmer aendern(long turnierId, long id, Angaben a, Boolean abmeldungEinzel, Boolean abmeldungMannschaft) {
        return aendern(turnierId, id, a, abmeldungEinzel, abmeldungMannschaft, null);
    }

    /** Wie oben, dazu das Kennzeichen Gaststarter (null lässt es, wie es ist). */
    public Teilnehmer aendern(long turnierId, long id, Angaben a, Boolean abmeldungEinzel, Boolean abmeldungMannschaft,
                              Boolean gaststarter) {
        return aendern(turnierId, id, a, abmeldungEinzel, abmeldungMannschaft, gaststarter, null, null, false);
    }

    /**
     * Wie oben, dazu der Wunsch nach Weitermeldung (07 E1) und die Vorleistung für den Limitrechner (04 Nr. 42), null
     * lässt beide, wie sie sind. {@code vorleistungLeeren} nimmt die Vorleistung wieder weg (14 M23). Auch nach dem Abschluss änderbar, dann wie jede Änderung mit Begründung und Bestätigung.
     */
    public Teilnehmer aendern(long turnierId, long id, Angaben a, Boolean abmeldungEinzel, Boolean abmeldungMannschaft,
                              Boolean gaststarter, de.apollon.domain.meldung.Weitermeldung.Wunsch weitermeldung,
                              Integer vorleistung, boolean vorleistungLeeren) {
        var vorher = protokoll.bild(turnierId);
        Teilnehmer tn = aendernOhneProtokoll(turnierId, id, a, abmeldungEinzel, abmeldungMannschaft);
        if (gaststarter != null) tn.setGaststarter(gaststarter);
        if (weitermeldung != null) tn.setWeitermeldung(weitermeldung);
        if (vorleistungLeeren) tn.setVorleistung(null);
        else if (vorleistung != null) tn.setVorleistung(vorleistung);
        teilnehmer.flush();
        protokoll.vergleiche(tn.getTurnier(), vorher);
        return tn;
    }

    private Teilnehmer aendernOhneProtokoll(long turnierId, long id, Angaben a, Boolean abmeldungEinzel, Boolean abmeldungMannschaft) {
        Turnier t = turnier(turnierId);
        Teilnehmer tn = laden(turnierId, id);
        Schuetze s = tn.getSchuetze();
        // Von einem gelöschten Schützen (04 Nr. 67) kommen keine persönlichen Daten zurück
        if (!s.isGeloescht()) {
            pruefePflicht(t, a, s);
            schuetzeAktualisieren(s, a);
            // Korrektur in einem abgeschlossenen oder wieder geöffneten Turnier gilt auch dort (14 M4)
            neuFesthalten(tn);
        }
        Klasse alt = tn.getKlasse();
        Klasse neu = a.klasseNummer() == null && a.bogen() == null ? alt : klasseWaehlen(t, a, s);
        pruefeDublette(t, s, neu, tn.getId());
        tn.setKlasse(neu);
        if (!alt.getId().equals(neu.getId())) {
            tn.startplatzLoeschen();
            // Klasse mit festem Durchgang: der Schütze wechselt mit
            if (a.durchgang() == null && neu.getDurchgang() != null) tn.setDurchgang(neu.getDurchgang());
        }
        if (a.durchgang() != null) tn.setDurchgang(a.durchgang());
        if (a.auflage() != null) tn.setAuflage(pruefeAuflage(t, tn.getKlasse(), a.auflage()));
        // Neue Klasse ohne diese Auflage: zurück auf den Vorschlag
        if (tn.getAuflage() != null && !Auflagen.wahl(tn).contains(tn.getAuflage())) tn.setAuflage(null);
        tn.setAbmeldung(abmeldungEinzel != null ? abmeldungEinzel : tn.isAbmeldungEinzel(),
                abmeldungMannschaft != null ? abmeldungMannschaft : tn.isAbmeldungMannschaft());
        return tn;
    }

    /** Löscht den Teilnehmer mit seinen Ergebnissen. Der Schütze bleibt im Stamm. */
    public void loeschen(long turnierId, long id) {
        var vorher = protokoll.bild(turnierId);
        Turnier t = laden(turnierId, id).getTurnier();
        loeschenOhneProtokoll(turnierId, id);
        protokoll.vergleiche(t, vorher);
    }

    void loeschenOhneProtokoll(long turnierId, long id) {
        Teilnehmer tn = laden(turnierId, id);
        for (Mannschaft m : mannschaften.mitMitglied(id)) m.mitgliedEntfernen(tn);
        teilnehmer.delete(tn);
        teilnehmer.flush();
    }

    /** @param stamm die Person steht schon im Schützenstamm und wird übernommen (07 I2 Meldungen) */
    public record ImportZeile(int zeile, String name, String klasse, String status, String meldung, boolean stamm) {
    }

    /**
     * Ergebnis eines Imports aus einer Datei (14 M5).
     *
     * @param kopfzeile   Nummer der erkannten Kopfzeile
     * @param spalten     Schlüssel der Spalte zu Index im Kopf
     * @param fehlt       Frage, wenn Vorname oder Nachname noch keiner Spalte zugeordnet sind
     * @param zweistellig Beispiel eines zweistelligen Geburtsjahrs, das bestätigt werden muss
     * @param herkunft    steht in Meldedateien unterer Meisterschaften (14 M9), sonst null
     */
    public record DateiImport(int kopfzeile, List<String> kopf, List<Spaltenname> spaltenNamen, Map<String, Integer> spalten,
                              String fehlt, String zweistellig, List<ImportZeile> zeilen, String herkunft) {
    }

    public record Spaltenname(String schluessel, String name) {
    }

    /** Leere Meldeliste als Excel für Vereine, mit den Bögen dieses Turniers (14 M5 Punkt 6). */
    @Transactional(readOnly = true)
    public byte[] meldeliste(long turnierId) {
        Turnier t = turnier(turnierId);
        List<String> boegen = t.getKlassen().stream().map(k -> k.kennung().bogenklasse()).distinct()
                .map(b -> t.regeln().bogenklasse(b).name()).toList();
        return Meldeliste.datei(boegen, t.getDurchgaenge(), t.isInternational());
    }

    /** CSV als Text importieren, z. B. aus der KI. */
    public List<ImportZeile> importieren(long turnierId, String text, boolean nurPruefen) {
        DateiImport e = importieren(turnierId, Tabellendatei.csv(text), Map.of(), false, nurPruefen);
        if (e.fehlt() != null) {
            throw new IllegalArgumentException("Es werden die Spalten Vorname und Nachname gebraucht. Erkannt wurde: " + String.join(", ", e.kopf()));
        }
        return e.zeilen();
    }

    /** Schlüssel der Spalten, die sich von Hand zuordnen lassen. */
    public static Set<String> importSpalten() {
        return TeilnehmerImport.NAMEN.keySet();
    }

    /** CSV oder Excel importieren (14 M5). */
    public DateiImport importieren(long turnierId, byte[] daten, String dateiname, Map<String, Integer> spalten,
                                   boolean zweistelligBestaetigt, boolean nurPruefen) {
        return importieren(turnierId, Tabellendatei.lies(daten, dateiname), spalten, zweistelligBestaetigt, nurPruefen);
    }

    /**
     * Mit nurPruefen wird alles durchgespielt und am Ende verworfen, so sieht der Benutzer vorher, was passiert.
     * Dubletten werden übersprungen.
     */
    private DateiImport importieren(long turnierId, List<List<String>> tabelle, Map<String, Integer> spalten,
                                    boolean zweistelligBestaetigt, boolean nurPruefen) {
        Turnier t = turnier(turnierId);
        TeilnehmerImport.Ergebnis gelesen = TeilnehmerImport.lies(tabelle, spalten, t.regeln(), t.getDatum().getYear(), zweistelligBestaetigt);
        List<ImportZeile> out = new ArrayList<>();
        List<Teilnehmer> ohneStartgruppe = new ArrayList<>();
        var vorher = nurPruefen ? null : protokoll.bild(turnierId);
        for (TeilnehmerImport.Zeile z : gelesen.zeilen()) {
            if (z.fehler() != null) {
                out.add(new ImportZeile(z.nummer(), null, null, "FEHLER", z.fehler(), false));
                continue;
            }
            Meldeangaben ma = mitMeldeklasse(t, z);
            Angaben a = ma.angaben();
            String name = (a.vorname() == null ? "" : a.vorname()) + " " + (a.nachname() == null ? "" : a.nachname());
            boolean bekannt = schuetzeFinden(a).getId() != null;
            try {
                Teilnehmer tn = anlegenOhneProtokoll(turnierId, a, false);
                if (a.durchgang() == null) ohneStartgruppe.add(tn);
                out.add(new ImportZeile(z.nummer(), name.trim(), tn.getKlasse().getName(), "OK", ma.hinweis(), bekannt));
            } catch (MoeglicheDublette e) {
                out.add(new ImportZeile(z.nummer(), name.trim(), null, "DUBLETTE", e.getMessage(), bekannt));
            } catch (IllegalArgumentException e) {
                out.add(new ImportZeile(z.nummer(), name.trim(), null, "FEHLER", e.getMessage(), bekannt));
            }
        }
        if (nurPruefen) {
            org.springframework.transaction.interceptor.TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        } else {
            startgruppenVerteilen(t, ohneStartgruppe);
            teilnehmer.flush();
            protokoll.vergleiche(turnier(turnierId), vorher);
        }
        return new DateiImport(gelesen.kopfzeile(), gelesen.kopf(), TeilnehmerImport.NAMEN.entrySet().stream()
                .map(e -> new Spaltenname(e.getKey(), e.getValue())).toList(), gelesen.spalten(), gelesen.fehlt(),
                gelesen.zweistellig(), out, gelesen.herkunft());
    }

    /**
     * Gerade gemeldete Schützen, für die keine Startgruppe angegeben war, auf alle Startgruppen verteilen (14 M22 Fund
     * P2). Wer in einer Klasse mit fester Startgruppe schießt, bleibt dort. Im reinen Mannschaftsturnier entscheidet
     * das Büro, sonst würden Mannschaften zerrissen, die erst danach gebildet werden.
     */
    void startgruppenVerteilen(Turnier t, List<Teilnehmer> neue) {
        List<Teilnehmer> frei = neue.stream().filter(x -> x.getKlasse().getDurchgang() == null).toList();
        if (frei.isEmpty() || t.getDurchgaenge() < 2 || t.isNurMannschaften()) return;
        Set<Long> ids = frei.stream().map(Teilnehmer::getId).collect(Collectors.toSet());
        var vorhanden = teilnehmer.alleImTurnier(t.getId()).stream().filter(x -> !x.isAbmeldungEinzel() && !ids.contains(x.getId()))
                .map(x -> new Startgruppenverteilung.Belegt(x.getDurchgang(), String.valueOf(x.getKlasse().getNummer()),
                        String.valueOf(x.getSchuetze().getId()))).toList();
        int plaetze = t.getScheiben() != null ? t.getScheiben() * t.getSchuetzenJeScheibe()
                : t.runde().maxScheiben() * Math.min(de.apollon.domain.meldung.Platzverteilung.SCHUETZEN_JE_SCHEIBE, t.runde().gruppeMax());
        Map<String, Integer> plan = Startgruppenverteilung.verteile(frei.stream().map(x -> new Startgruppenverteilung.Start(
                String.valueOf(x.getId()), String.valueOf(x.getKlasse().getNummer()), String.valueOf(x.getSchuetze().getId()),
                x.vereinsname())).toList(), vorhanden, t.getDurchgaenge(), plaetze);
        frei.forEach(x -> x.setDurchgang(plan.get(String.valueOf(x.getId()))));
    }

    /** Wie {@link #startgruppenVerteilen(Turnier, List)} für schon gespeicherte Teilnehmer, protokolliert (W2, Vorjahr). */
    public void startgruppenVerteilen(long turnierId, java.util.Collection<Long> neue) {
        var vorher = protokoll.bild(turnierId);
        startgruppenVerteilen(turnier(turnierId), neue.stream().map(id -> laden(turnierId, id)).toList());
        teilnehmer.flush();
        protokoll.vergleiche(turnier(turnierId), vorher);
    }

    public Teilnehmer laden(long turnierId, long id) {
        return teilnehmer.findByIdAndTurnierId(id, turnierId)
                .orElseThrow(() -> new IllegalArgumentException("Diesen Teilnehmer gibt es nicht."));
    }

    /** Wer im reinen Mannschaftsturnier (07 H2) mitschießt, aber in keiner Mannschaft steht. Sonst leer. */
    @Transactional(readOnly = true)
    public List<Teilnehmer> ohneMannschaft(Turnier t) {
        if (!t.isNurMannschaften()) return List.of();
        Set<Long> dabei = mannschaften.alleImTurnier(t.getId()).stream().filter(m -> !m.isAutomatisch())
                .flatMap(m -> m.getMitglieder().stream()).map(Teilnehmer::getId).collect(Collectors.toSet());
        return teilnehmer.alleImTurnier(t.getId()).stream()
                .filter(x -> !x.isAbmeldungEinzel() && (x.isAbmeldungMannschaft() || !dabei.contains(x.getId()))).toList();
    }

    /** Hinweise, die in der Teilnehmerliste neben dem Namen stehen. */
    public List<String> hinweise(Teilnehmer tn) {
        List<String> h = new ArrayList<>();
        Schuetze s = tn.getSchuetze();
        Turnier t = tn.getTurnier();
        if (s.getGeburtsdatum() != null) {
            String ag = tn.getKlasse().kennung().altersgruppe();
            Altersklasse hoeher = hoehermeldung(s, t);
            if (!t.regeln().alterPasst(s.getGeburtsdatum(), t.getDatum(), t.isFolgendesSportjahr(), ag)
                    && !(hoeher != null && hoeher.name().equals(ag))) {
                h.add("Das Alter passt nicht zur Klasse " + tn.getKlasse().getName() + ".");
            } else if (t.getRegelwerk() != de.apollon.domain.regelwerk.Regelwerk.DSB
                    && !ag.equals(altersgruppeNachAlter(s, t))) {
                // DBSV und DFBV: Die Wahl einer älteren Klasse gilt nur für diesen Start (07 Aufgabe B7.4)
                h.add("Startet in diesem Turnier in einer älteren Klasse.");
            }
        } else if (t.isMeisterschaft() && !s.isGeloescht()) {
            h.add("Geburtsdatum fehlt.");
        }
        if (tn.verein() == null) h.add("Verein fehlt.");
        Integer soll = tn.getKlasse().getDurchgang();
        if (soll != null && soll != tn.getDurchgang()) {
            h.add("Die Klasse " + tn.getKlasse().getName() + " schießt in der " + soll + ". Startgruppe.");
        }
        if (tn.isAbmeldungEinzel()) h.add("Abgemeldet.");
        // DFBV 6.10.3: Ergebnisse zählen nur mit gültiger Mitgliedsnummer, nachgetragen wird nichts
        if (t.getRegelwerk() == de.apollon.domain.regelwerk.Regelwerk.IFAA && s.getPassnummer() == null) {
            h.add("Ohne Mitgliedsnummer kann das Ergebnis nicht in die Score Card eingetragen werden.");
        }
        if (tn.isGaststarter()) h.add("Gaststarter.");
        if (tn.isUnterLimit()) {
            h.add("Abgemeldet, weil die Vorleistung von " + tn.getVorleistung() + " Ringen unter dem Limit von "
                    + tn.getKlasse().getZulassungRinge() + " Ringen liegt.");
        }
        if (tn.getWeitermeldung() == de.apollon.domain.meldung.Weitermeldung.Wunsch.NEIN && weitermeldungFragen(t)) {
            h.add("Möchte nicht weitergemeldet werden.");
        }
        return h;
    }

    /** Setzt nur den Wunsch nach Weitermeldung (W8, 07 E1). Protokolliert wie jede Änderung am Teilnehmer. */
    public Teilnehmer weitermeldungSetzen(long turnierId, long id, de.apollon.domain.meldung.Weitermeldung.Wunsch wunsch) {
        if (wunsch == null) throw new IllegalArgumentException("Möchte die Person weitergemeldet werden?");
        var vorher = protokoll.bild(turnierId);
        Teilnehmer tn = laden(turnierId, id);
        if (!weitermeldungFragen(tn.getTurnier())) {
            throw new IllegalArgumentException("Bei diesem Turnier wird nicht an eine nächste Meisterschaft weitergemeldet.");
        }
        tn.setWeitermeldung(wunsch);
        teilnehmer.flush();
        protokoll.vergleiche(tn.getTurnier(), vorher);
        return tn;
    }

    /**
     * true, wenn W2 nach der Weitermeldung fragt (07 E1): nur bei Meisterschaften unterhalb der Deutschen Meisterschaft
     * und nur, wenn das Regelwerk weitermeldet (nicht beim DFBV).
     */
    public static boolean weitermeldungFragen(Turnier t) {
        return t.isMeisterschaft() && t.getEbene() != de.apollon.domain.model.Ebene.DEUTSCH && t.regeln().weitermeldung();
    }

    /** Höhermeldung des Schützen für das Sportjahr des Turniers oder null. */
    public Altersklasse hoehermeldung(Schuetze s, Turnier t) {
        // Höhermeldung gibt es nur beim DSB (07 Aufgabe B7.4)
        if (s.getId() == null || t.getRegelwerk() != de.apollon.domain.regelwerk.Regelwerk.DSB) return null;
        return hoehermeldungen.findBySchuetzeIdAndSportjahr(s.getId(), t.getSportjahr())
                .map(de.apollon.server.stamm.Hoehermeldung::getAltersklasse).orElse(null);
    }

    /** Altersklasse nach Alter, ohne Höhermeldung. Ohne Geburtsdatum null. */
    public static String altersgruppeNachAlter(Schuetze s, Turnier t) {
        if (s.getGeburtsdatum() == null) return null;
        return t.regeln().altersgruppe(s.getGeburtsdatum(), t.getDatum(), t.isFolgendesSportjahr()).schluessel();
    }

    /** Altersklassen, in die der Schütze höher gemeldet werden kann (DSB SpO 0.7.1.1). */
    public static List<Altersklasse> hoehermeldungWahl(Schuetze s, Turnier t) {
        String eigene = altersgruppeNachAlter(s, t);
        if (eigene == null || t.getRegelwerk() != de.apollon.domain.regelwerk.Regelwerk.DSB) return List.of();
        return t.regeln().hoehermeldungen(eigene).stream().map(Altersklasse::valueOf).toList();
    }

    /**
     * "Ist der Schütze für dieses Sportjahr höher gemeldet?" SpO 0.7.1.1: Die Höhermeldung gilt ein Sportjahr lang
     * in allen Wettbewerben, deshalb wechseln alle Starts des Schützen in diesem Turnier die Klasse.
     * Ein Wechsel der Klasse löscht den Startplatz.
     * Erst laufen alle Prüfungen, dann wird gespeichert (06_Umsetzung_Review Aufgabe 9):
     * SpO 0.7.1.1 sieht die Erklärung zu Beginn des Sportjahres vor, nach dem ersten Ergebnis wird nichts mehr
     * verschoben. SpO 0.7.2.2: Alle Schützen einer Mannschaft starten in derselben Klasse.
     *
     * @param altersklasse null = nicht höher gemeldet
     */
    public void hoehermeldungSetzen(long turnierId, long teilnehmerId, Altersklasse altersklasse) {
        Turnier t = turnier(turnierId);
        Teilnehmer tn = laden(turnierId, teilnehmerId);
        Schuetze s = tn.getSchuetze();
        int sportjahr = t.getSportjahr();
        if (altersklasse != null && !hoehermeldungWahl(s, t).contains(altersklasse)) {
            throw new IllegalArgumentException(s.getGeburtsdatum() == null
                    ? "Für eine Höhermeldung wird das Geburtsdatum gebraucht."
                    : altersklasse.bezeichnung(s.getGeschlecht()) + " ist für " + s.getVorname()
                    + " keine höhere Klasse.");
        }
        // 1. Prüfen, welche Starts wohin wechseln
        java.util.Map<Teilnehmer, Klasse> wechsel = new java.util.LinkedHashMap<>();
        for (Teilnehmer x : teilnehmer.alleImTurnier(turnierId)) {
            if (!x.getSchuetze().getId().equals(s.getId())) continue;
            Klasse alt = x.getKlasse();
            Klassenvorschlag v = klassenvorschlag(t, alt.getBogenklasse(), s.getGeschlecht(), s.getGeburtsdatum(), altersklasse);
            if (v.klasseNummer() == null) throw new IllegalArgumentException(v.hinweis());
            Klasse neu = t.klasse(v.klasseNummer());
            if (neu.getId().equals(alt.getId())) continue;
            pruefeWechsel(t, x, alt, neu);
            pruefeDublette(t, s, neu, x.getId());
            wechsel.put(x, neu);
        }
        // 2. Speichern
        var vorhanden = hoehermeldungen.findBySchuetzeIdAndSportjahr(s.getId(), sportjahr);
        if (altersklasse == null) {
            vorhanden.ifPresent(hoehermeldungen::delete);
        } else {
            vorhanden.ifPresentOrElse(h -> h.setAltersklasse(altersklasse),
                    () -> hoehermeldungen.save(new de.apollon.server.stamm.Hoehermeldung(s, sportjahr, altersklasse)));
        }
        wechsel.forEach(this::klasseWechseln);
    }

    /** Neue Klasse mit allem, was daran hängt. Vorher {@link #wechselHindernis} fragen, das Protokoll schreibt der Aufrufer. */
    void klasseWechseln(Teilnehmer x, Klasse neu) {
        Klasse alt = x.getKlasse();
        x.setKlasse(neu);
        x.startplatzLoeschen();
        if (neu.getDurchgang() != null) x.setDurchgang(neu.getDurchgang());
        if (x.getAuflage() != null && !Auflagen.wahl(x).contains(x.getAuflage())) x.setAuflage(null);
        // Stechen und Los galten für die alte Klasse, die Setzlisten beider Klassen stimmen nicht mehr
        x.setStechen(0);
        x.setLos(0);
        x.gleichstandBezugSetzen(null);
        setzungVerworfen(alt);
        setzungVerworfen(neu);
    }

    private void pruefeWechsel(Turnier t, Teilnehmer x, Klasse alt, Klasse neu) {
        String grund = hindernis(t, x, alt, neu, "Die Höhermeldung");
        if (grund != null) throw new IllegalArgumentException(grund);
    }

    /** Warum ein Schütze nicht in diese Klasse wechseln kann, null = er kann (04 Nr. 63). */
    @Transactional(readOnly = true)
    String wechselHindernis(Turnier t, Teilnehmer x, Klasse neu) {
        String grund = hindernis(t, x, x.getKlasse(), neu, "Die Klasse");
        return grund != null ? grund : dublette(t, x.getSchuetze(), neu, x.getId());
    }

    /** Ein Start darf die Klasse nur vor dem ersten Ergebnis, vor dem Finale und außerhalb fester Teams wechseln. */
    private String hindernis(Turnier t, Teilnehmer x, Klasse alt, Klasse neu, String was) {
        String name = x.anzeigename();
        if (ergebnisse.countByTeilnehmerId(x.getId()) > 0) {
            return "Für " + name + " sind schon Ergebnisse erfasst. " + was + " lässt sich nur vor dem ersten Ergebnis ändern.";
        }
        for (Klasse k : List.of(alt, neu)) {
            if (finaleBegonnen(t, k)) {
                return "Das Finale von " + k.getName() + " hat schon begonnen. " + was + " lässt sich nicht mehr ändern.";
            }
        }
        Mannschaftsregel regel = t.getMannschaftsregel() == null ? Mannschaftsregel.SPO
                : Mannschaftsregel.vonSchluessel(t.getMannschaftsregel());
        for (Mannschaft m : mannschaften.mitMitglied(x.getId())) {
            boolean mixed = m.getArt() == Mannschaft.Art.MIXED;
            if (m.isAutomatisch() && !mixed) continue;
            if (mixed || regel.gleicheKlasse()) {
                return name + " steht in " + (mixed ? "dem Mixed-Team " : "der Mannschaft ")
                        + m.getName() + ". Bitte zuerst aus " + (mixed ? "dem Team" : "der Mannschaft") + " nehmen."
                        + (mixed ? " Danach das Team neu zusammenstellen." : "");
            }
        }
        return null;
    }

    /** Einzel, Mannschaft oder Mixed dieser Klasse begonnen. Mixed hängt an der Klasse der Männer. */
    private boolean finaleBegonnen(Turnier t, Klasse k) {
        if (finalmatches.begonnen(k.getId(), Wettbewerb.EINZEL) || finalmatches.begonnen(k.getId(), Wettbewerb.MANNSCHAFT)) {
            return true;
        }
        return t.getKlassen().stream().filter(m -> m.gleicheGruppe(k) && m.getGeschlecht() != Geschlecht.WEIBLICH)
                .anyMatch(m -> finalmatches.begonnen(m.getId(), Wettbewerb.MIXED));
    }

    /** Noch nicht begonnene Finalmatches der Klasse löschen, Wizard 7 erstellt sie neu. */
    private void setzungVerworfen(Klasse k) {
        for (Wettbewerb w : Wettbewerb.values()) {
            var m = finalmatches.derKlasse(k.getId(), w);
            if (!m.isEmpty()) finalmatches.deleteAll(m);
        }
    }

    private Schuetze schuetzeFinden(Angaben a) {
        if (a.schuetzeId() != null) {
            return schuetzen.findById(a.schuetzeId()).filter(s -> !s.isGeloescht())
                    .orElseThrow(() -> new IllegalArgumentException("Diesen Schützen gibt es im Stamm nicht."));
        }
        Dubletten.Person p = new Dubletten.Person(a.vorname(), a.nachname(), a.geburtsdatum(), a.passnummer());
        Optional<Schuetze> vorhanden = a.passnummer() == null || a.passnummer().isBlank()
                ? Optional.empty()
                : schuetzen.findByPassnummer(a.passnummer().trim()).stream().findFirst();
        if (vorhanden.isEmpty() && a.nachname() != null) {
            vorhanden = schuetzen.findByNachnameIgnoreCase(a.nachname().trim()).stream()
                    .filter(s -> Dubletten.gleich(s.person(), p)).findFirst();
        }
        return vorhanden.orElseGet(() -> new Schuetze(a.vorname(), a.nachname(), a.geschlecht()));
    }

    private void schuetzeAktualisieren(Schuetze s, Angaben a) {
        if (a.vorname() != null || a.nachname() != null || a.geschlecht() != null) {
            s.aendern(a.vorname() != null ? a.vorname() : s.getVorname(),
                    a.nachname() != null ? a.nachname() : s.getNachname(),
                    a.geschlecht() != null ? a.geschlecht() : s.getGeschlecht());
        }
        if (a.geburtsdatum() != null) s.setGeburtsdatum(a.geburtsdatum());
        if (a.passnummer() != null) s.setPassnummer(a.passnummer());
        if (a.verein() != null) s.setVerein(verein(a.verein()));
        // Land nach IOC (07 C5), leerer Text löscht
        if (a.nation() != null) s.setNation(a.nation());
    }

    /** Bei Meisterschaften wird das Geburtsdatum für die Altersprüfung gebraucht (Funktionslandkarte 3.1). */
    private void pruefePflicht(Turnier t, Angaben a, Schuetze s) {
        if (t.isMeisterschaft() && a.geburtsdatum() == null && s.getGeburtsdatum() == null) {
            throw new IllegalArgumentException("Bei Meisterschaften wird das Geburtsdatum gebraucht.");
        }
        if (a.geburtsdatum() != null && a.geburtsdatum().isAfter(t.getDatum())) {
            throw new IllegalArgumentException("Das Geburtsdatum liegt nach dem Turnier.");
        }
    }

    private static de.apollon.domain.planung.Wettkampfvorgabe.Auflage pruefeAuflage(Turnier t, Klasse k,
                                                                                   de.apollon.domain.planung.Wettkampfvorgabe.Auflage a) {
        List<de.apollon.domain.planung.Wettkampfvorgabe.Auflage> wahl = Auflagen.wahl(t, k);
        if (!wahl.contains(a)) {
            throw new IllegalArgumentException("Die Auflage " + a.kurz() + " ist in der Klasse " + k.getName() + " nicht möglich."
                    + (wahl.size() == 1 ? " Vorgeschrieben ist " + wahl.get(0).kurz() + "." : ""));
        }
        return a;
    }

    /** Durchgang: angegeben, sonst der feste Durchgang der Klasse, sonst der erste. */
    private static int durchgang(Integer angegeben, Klasse k) {
        if (angegeben != null) return angegeben;
        return k.getDurchgang() != null ? k.getDurchgang() : 1;
    }

    /**
     * Dublette heißt: dieselbe Person schon in derselben Klasse. Mit anderem Bogen oder als zweiter Start
     * in einer anderen Klasse darf ein Schütze ohne Rückfrage mehrfach starten.
     */
    /**
     * Setzt einen Teilnehmer in eine andere Klasse, z. B. bei der Klasseneröffnung (07 Aufgabe B5). Er verliert
     * seinen Startplatz, folgt der Startgruppe der Klasse und fällt auf die Auflage der Klasse zurück, wenn seine
     * dort nicht wählbar ist. Ohne Protokoll, das schreibt der Aufrufer.
     */
    void umsetzen(Teilnehmer tn, Klasse neu) {
        if (tn.getKlasse().getId().equals(neu.getId())) return;
        pruefeDublette(tn.getTurnier(), tn.getSchuetze(), neu, tn.getId());
        tn.setKlasse(neu);
        tn.startplatzLoeschen();
        if (neu.getDurchgang() != null) tn.setDurchgang(neu.getDurchgang());
        if (tn.getAuflage() != null && !Auflagen.wahl(tn).contains(tn.getAuflage())) tn.setAuflage(null);
    }

    /** Wer durch ein anderes Turnierdatum die Klasse wechselt (14 M3). */
    public record Klassenwechsel(String name, String von, String nach) {
    }

    /** Vorgeschlagene Klasse je Teilnehmer nach dem heutigen Stand des Turniers, 0 = keine passende. */
    public java.util.Map<Long, Integer> klassenvorschlaege(Turnier t) {
        java.util.Map<Long, Integer> m = new java.util.HashMap<>();
        for (Teilnehmer x : teilnehmer.alleImTurnier(t.getId())) {
            Schuetze s = x.getSchuetze();
            Klassenvorschlag v = klassenvorschlag(t, x.getKlasse().getBogenklasse(), s.getGeschlecht(), s.getGeburtsdatum(),
                    hoehermeldung(s, t));
            m.put(x.getId(), v.klasseNummer() == null ? 0 : v.klasseNummer());
        }
        return m;
    }

    /**
     * Setzt nach einem neuen Datum die Schützen um, die in ihrer vorgeschlagenen Klasse waren und nun in eine andere
     * gehören. Wer von Hand in einer anderen Klasse steht, bleibt. Passt dort das Alter nicht mehr, gibt es einen Hinweis.
     *
     * @param vorher Vorschläge aus {@link #klassenvorschlaege} vor der Änderung
     */
    public List<Klassenwechsel> klassenNeuErmitteln(Turnier t, java.util.Map<Long, Integer> vorher, List<String> hinweise) {
        java.util.Map<Long, Integer> nachher = klassenvorschlaege(t);
        Mannschaftsregel regel = t.getMannschaftsregel() == null ? null : Mannschaftsregel.vonSchluessel(t.getMannschaftsregel());
        List<Klassenwechsel> wechsel = new ArrayList<>();
        for (Teilnehmer x : teilnehmer.alleImTurnier(t.getId())) {
            Klasse alt = x.getKlasse();
            int neu = nachher.getOrDefault(x.getId(), 0);
            if (Objects.equals(vorher.get(x.getId()), alt.getNummer()) && neu != 0 && neu != alt.getNummer()) {
                for (Mannschaft m : mannschaften.mitMitglied(x.getId())) {
                    if (m.getArt() == Mannschaft.Art.TEAM && (m.isAutomatisch() || regel == null || !regel.gleicheKlasse())) continue;
                    throw new IllegalArgumentException(x.anzeigename() + " wechselt durch das neue Datum die Klasse, steht aber in "
                            + m.getName() + ". Bitte zuerst dort herausnehmen.");
                }
                Klasse ziel = t.klasse(neu);
                umsetzen(x, ziel);
                wechsel.add(new Klassenwechsel(x.anzeigename(), alt.getName(), ziel.getName()));
            } else if (x.getSchuetze().getGeburtsdatum() != null && !t.regeln().alterPasst(x.getSchuetze().getGeburtsdatum(),
                    t.getDatum(), t.isFolgendesSportjahr(), alt.getAltersgruppe()) && hoehermeldung(x.getSchuetze(), t) == null) {
                hinweise.add(x.anzeigename() + ": Das Alter passt nicht zur Klasse " + alt.getName() + ".");
            }
        }
        return wechsel;
    }

    private void pruefeDublette(Turnier t, Schuetze s, Klasse k, Long ausser) {
        String meldung = dublette(t, s, k, ausser);
        if (meldung != null) throw new MoeglicheDublette(meldung);
    }

    /** Meldung, wenn der Schütze in der Klasse schon steht, sonst null. */
    private String dublette(Turnier t, Schuetze s, Klasse k, Long ausser) {
        for (Teilnehmer tn : teilnehmer.alleImTurnier(t.getId())) {
            if (tn.getId().equals(ausser) || !tn.getKlasse().getId().equals(k.getId())) continue;
            boolean gleich = s.getId() != null ? tn.getSchuetze().getId().equals(s.getId())
                    : Dubletten.gleich(tn.getSchuetze().person(), s.person());
            if (gleich) {
                return tn.anzeigename() + " ist in der Klasse " + tn.getKlasse().getName()
                        + " schon gemeldet (" + tn.getDurchgang() + ". Startgruppe).";
            }
        }
        return null;
    }

    private Klasse klasseWaehlen(Turnier t, Angaben a, Schuetze s) {
        if (a.klasseNummer() != null) return t.klasse(a.klasseNummer());
        String gewaehlt = a.bogen() != null ? a.bogen() : s.getBogenart();
        String bogen = gewaehlt;
        // Der Bogen aus dem Stamm kann aus einem anderen Regelwerk stammen
        if (bogen != null && t.regeln().bogenklassen(t.runde()).stream().noneMatch(b -> b.schluessel().equals(gewaehlt))) {
            if (a.bogen() != null) throw new IllegalArgumentException("Den Bogen " + VorjahrService.bogenName(t, bogen)
                    + " gibt es bei der Turnierart „" + t.runde().name() + "“ nicht.");
            // z. B. Blankbogen aus dem Stamm ist bei World Archery Barebow
            bogen = t.regeln().bogenklasseAusText(gewaehlt)
                    .filter(b -> t.regeln().bogenklassen(t.runde()).contains(b)).map(b -> b.schluessel()).orElse(null);
        }
        if (bogen == null) throw new IllegalArgumentException("Mit welchem Bogen schießt " + s.getVorname() + "?");
        Klassenvorschlag v = klassenvorschlag(t, bogen, s.getGeschlecht(),
                a.geburtsdatum() != null ? a.geburtsdatum() : s.getGeburtsdatum(), hoehermeldung(s, t));
        if (v.klasseNummer() == null) throw new IllegalArgumentException(v.hinweis());
        return t.klasse(v.klasseNummer());
    }

    private Verein verein(String name) {
        if (name == null || name.isBlank()) return null;
        return vereine.findFirstByNameIgnoreCase(name.trim()).orElseGet(() -> vereine.save(new Verein(name)));
    }
}
