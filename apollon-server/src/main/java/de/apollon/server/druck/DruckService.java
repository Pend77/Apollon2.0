package de.apollon.server.druck;

import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.planung.ScheibenplanService;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Wizard 4 "Drucken vor dem Turnier": Daten für alle Listen, Vollständigkeitsampel und Häkchen. */
@Service
@Transactional
public class DruckService {

    /** Die Drucksachen. Pflicht sind die, ohne die der Turniertag nicht läuft. */
    public enum Dokument {
        STARTLISTE("Startliste", true, false),
        VEREINSLISTE("Vereinsliste", false, false),
        ALPHABETISCH("Startliste alphabetisch", false, false),
        SCHIESSZETTEL("Schießzettel", true, false),
        MANNSCHAFTEN("Mannschaftsliste", false, false),
        AUFLAGENPLAN("Auflagenplan für die Helfer", false, false),
        QRCODES("QR-Codes für die Scheiben", false, false),
        /** Ein Blatt je Finalmatch, nur als PDF, gedruckt in W7 (07 D2). */
        FINALZETTEL("Finalzettel", false, false),
        STARTKARTEN("Startkarten", false, true),
        STARTGELD("Startgeld je Verein", false, true),
        // Nur als PDF (14 M10)
        EINLADUNG("Vereinseinladung", false, true),
        VERBANDSLISTE("Verbandsliste", false, true),
        ABRECHNUNG("Abrechnung mit dem Landesverband", false, true);

        final String titel;
        final boolean pflicht;
        final boolean nurMeisterschaft;

        Dokument(String titel, boolean pflicht, boolean nurMeisterschaft) {
            this.titel = titel;
            this.pflicht = pflicht;
            this.nurMeisterschaft = nurMeisterschaft;
        }

        public String titel() { return titel; }
    }

    public record DokumentDaten(String schluessel, String titel, boolean pflicht, boolean gedruckt) {
    }

    public record TurnierKopf(String name, String gesamttitel, String typ, String typBezeichnung, LocalDate datum, String ort,
                              String veranstalter, String zaehler1, String zaehler2, int pfeileProDistanz, int pfeileProPasse,
                              String scheibenwort, boolean meisterschaft, String einladung, String bankverbindung, String startkarte,
                              String entfernungEinheit, boolean international, BigDecimal startgeldMannschaft) {
    }

    public record Durchgang(int nummer, String titel, String titelZettel, LocalDate datum, LocalDateTime startzeit) {
    }

    /** @param verband Kürzel des Landesverbands, verbandName sein Name, beide null, wenn beim Verein nichts eingetragen ist */
    public record Person(long id, Integer startnummer, String vorname, String nachname, String verein, String klasse,
                         int klasseNummer, int durchgang, Integer scheibe, Character position, int distanzen,
                         LocalDate geburtsdatum, String passnummer, BigDecimal startgeld, String mannschaft,
                         String auflage, Integer entfernung, String nation, String flagge,
                         de.apollon.domain.regelwerk.Pflock pflock, String vereinsnummer, String verband, String verbandName) {
    }

    public record MannschaftDaten(String name, String klasse, String verein, List<String> mitglieder) {
    }

    /** Was vor dem Druck fehlt, mit den Namen der Teilnehmer oder Vereine (14 M10). */
    public record Luecke(String text, List<String> namen) {
    }

    /** @param warnungen kurze Meldungen mit Zahl, luecken dieselben Angaben mit Namen */
    public record Druckdaten(TurnierKopf turnier, List<Durchgang> durchgaenge, List<Person> teilnehmer,
                             List<MannschaftDaten> mannschaften, List<DokumentDaten> dokumente, List<String> warnungen,
                             List<Luecke> luecken) {
    }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final MannschaftRepository mannschaften;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public DruckService(TurnierRepository turniere, TeilnehmerRepository teilnehmer, MannschaftRepository mannschaften,
                        org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.mannschaften = mannschaften;
    }

    @Transactional(readOnly = true)
    public Druckdaten daten(long turnierId) {
        Turnier t = turnier(turnierId);
        List<Mannschaft> ms = mannschaften.alleImTurnier(turnierId);
        List<Teilnehmer> aktive = teilnehmer.alleImTurnier(turnierId).stream().filter(x -> !x.isAbmeldungEinzel()).toList();
        java.util.Map<String, String> verbaende = new java.util.HashMap<>();
        jdbc.query("SELECT kuerzel, name FROM landesverband", rs -> { verbaende.put(rs.getString(1), rs.getString(2)); });
        List<Person> personen = aktive.stream().map(x -> {
            String mannschaft = ms.stream().filter(m -> !m.isAutomatisch() && m.getMitglieder().stream().anyMatch(y -> y.getId().equals(x.getId())))
                    .map(Mannschaft::getName).findFirst().orElse(null);
            var s = x.getSchuetze();
            var v = x.verein();
            String lv = v == null ? null : v.getLandesverband();
            return new Person(x.getId(), x.getStartnummer(), x.vorname(), x.nachname(), x.vereinsname(),
                    x.getKlasse().getName(), x.getKlasse().getNummer(), x.getDurchgang(), x.getScheibe(), x.getPosition(),
                    Auswertung.distanzen(x), t.isMeisterschaft() ? s.getGeburtsdatum() : null,
                    t.isMeisterschaft() ? s.getPassnummer() : null, x.getKlasse().getStartgeld(), mannschaft,
                    de.apollon.server.teilnehmer.Auflagen.kurz(x),
                    de.apollon.server.teilnehmer.Auflagen.vorgabe(x).map(de.apollon.domain.planung.Wettkampfvorgabe::entfernungMeter).orElse(null),
                    t.nation(x), de.apollon.domain.model.Nationen.flagge(t.nation(x)), x.getKlasse().pflock(),
                    v == null || v.getVereinsnummer() == null || v.getVereinsnummer().isBlank() ? null : v.getVereinsnummer().trim(),
                    lv, lv == null ? null : verbaende.get(lv));
        }).sorted(Comparator.comparing(Person::durchgang).thenComparing(Person::scheibe, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Person::position, Comparator.nullsLast(Comparator.naturalOrder()))).toList();

        List<MannschaftDaten> mannschaftDaten = ms.stream().filter(m -> !m.isAutomatisch())
                .map(m -> new MannschaftDaten(m.getName(), m.klassenname(), m.vereinsname(),
                        m.getMitglieder().stream().map(Teilnehmer::anzeigename).sorted().toList())).toList();

        Set<String> gedruckt = t.getGedruckt();
        List<DokumentDaten> dokumente = new ArrayList<>();
        for (Dokument d : Dokument.values()) {
            if (d.nurMeisterschaft && !t.isMeisterschaft()) continue;
            if (d == Dokument.MANNSCHAFTEN && !t.isMannschaften()) continue;
            if (d == Dokument.AUFLAGENPLAN && t.runde().parcours()) continue;
            if (d == Dokument.FINALZETTEL) continue;
            dokumente.add(new DokumentDaten(d.name(), d.titel, d.pflicht, gedruckt.contains(d.name())));
        }

        String wort = ScheibenplanService.wort(t);
        TurnierKopf kopf = new TurnierKopf(t.getName(), t.getGesamttitel(), t.getTyp().name(), t.runde().name(), t.getDatum(),
                t.getOrt(), t.getVeranstalter(), t.gleichstand().bezeichnung(1), t.gleichstand().bezeichnung(2),
                t.runde().pfeileProDistanz(), t.runde().pfeileProPasse(), wort, t.isMeisterschaft(),
                t.getEinladungText(), t.getBankverbindung(), t.getStartkartenText(), t.runde().einheit().kurz(), t.isInternational(), t.getStartgeldMannschaft());
        List<Durchgang> dgs = t.getDurchgangsplan().stream()
                .map(d -> new Durchgang(d.getNummer(), d.getTitel(), d.getTitelZettel(), d.getDatum(), d.getStartzeit())).toList();
        List<String> warnungen = warnungen(t, aktive, wort);
        long ohneMannschaft = !t.isNurMannschaften() ? 0 : personen.stream().filter(x -> x.mannschaft() == null).count();
        if (ohneMannschaft > 0) warnungen.add(ohneMannschaft + " Teilnehmer ohne Mannschaft.");
        return new Druckdaten(kopf, dgs, personen, mannschaftDaten, dokumente, warnungen, luecken(t, aktive, wort));
    }

    /** Dieselbe Ampel mit Namen. Vereinsnummer und Landesverband fragt sie nur bei Meisterschaften. */
    private static List<Luecke> luecken(Turnier t, List<Teilnehmer> aktive, String wort) {
        List<Luecke> l = new ArrayList<>();
        luecke(l, "Noch keine " + wort, aktive, x -> x.startplatz() == null);
        luecke(l, "Kein Verein eingetragen", aktive, x -> x.verein() == null);
        if (!t.isMeisterschaft()) return l;
        luecke(l, "Kein Geburtsdatum eingetragen", aktive, x -> x.getSchuetze().getGeburtsdatum() == null);
        luecke(l, "Keine Passnummer eingetragen", aktive, x -> x.getSchuetze().getPassnummer() == null);
        vereinsluecke(l, "Vereine ohne Vereinsnummer", aktive, v -> v.getVereinsnummer());
        vereinsluecke(l, "Vereine ohne Landesverband", aktive, v -> v.getLandesverband());
        return l;
    }

    private static void luecke(List<Luecke> l, String text, List<Teilnehmer> aktive, java.util.function.Predicate<Teilnehmer> fehlt) {
        List<String> namen = aktive.stream().filter(fehlt).map(Teilnehmer::anzeigename).distinct().sorted().toList();
        if (!namen.isEmpty()) l.add(new Luecke(text, namen));
    }

    private static void vereinsluecke(List<Luecke> l, String text, List<Teilnehmer> aktive,
                                      java.util.function.Function<de.apollon.server.stamm.Verein, String> angabe) {
        List<String> namen = aktive.stream().filter(x -> x.verein() != null)
                .filter(x -> angabe.apply(x.verein()) == null || angabe.apply(x.verein()).isBlank())
                .map(Teilnehmer::vereinsname).distinct().sorted().toList();
        if (!namen.isEmpty()) l.add(new Luecke(text, namen));
    }

    /** Vollständigkeitsampel vor dem Druck (Funktionslandkarte 19.6). */
    private static List<String> warnungen(Turnier t, List<Teilnehmer> aktive, String wort) {
        List<String> w = new ArrayList<>();
        if (aktive.isEmpty()) w.add("Es ist noch niemand gemeldet.");
        long ohnePlatz = aktive.stream().filter(x -> x.startplatz() == null).count();
        if (ohnePlatz > 0) w.add(ohnePlatz + (ohnePlatz == 1 ? " Teilnehmer hat" : " Teilnehmer haben") + " noch keine " + wort + ".");
        long ohneVerein = aktive.stream().filter(x -> x.verein() == null).count();
        if (ohneVerein > 0) w.add(ohneVerein + " Teilnehmer ohne Verein.");
        if (t.isMeisterschaft()) {
            long ohneGeb = aktive.stream().filter(x -> x.getSchuetze().getGeburtsdatum() == null).count();
            if (ohneGeb > 0) w.add(ohneGeb + " Teilnehmer ohne Geburtsdatum.");
            long ohnePass = aktive.stream().filter(x -> x.getSchuetze().getPassnummer() == null).count();
            if (ohnePass > 0) w.add(ohnePass + " Teilnehmer ohne Passnummer.");
        }
        return w;
    }

    public Druckdaten abhaken(long turnierId, String dokument, boolean erledigt) {
        Turnier t = turnier(turnierId);
        if (java.util.Arrays.stream(Dokument.values()).noneMatch(d -> d.name().equals(dokument))) {
            throw new IllegalArgumentException("Diese Drucksache gibt es nicht.");
        }
        t.setGedruckt(dokument, erledigt);
        return daten(turnierId);
    }

    public record Stand(boolean pflichtErledigt, boolean begonnen) {
    }

    /** Fertig, wenn alle Pflichtdokumente abgehakt sind. */
    @Transactional(readOnly = true)
    public Stand stand(long turnierId) {
        List<DokumentDaten> d = daten(turnierId).dokumente();
        return new Stand(d.stream().filter(DokumentDaten::pflicht).allMatch(DokumentDaten::gedruckt),
                d.stream().anyMatch(DokumentDaten::gedruckt));
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
