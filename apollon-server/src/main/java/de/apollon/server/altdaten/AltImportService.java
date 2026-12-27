package de.apollon.server.altdaten;

import de.apollon.domain.altdaten.Altabgleich;
import de.apollon.domain.altdaten.Altbestand;
import de.apollon.domain.altdaten.Altklasse;
import de.apollon.domain.altdaten.Altmeldung;
import de.apollon.domain.altdaten.Altmeldung.Bereich;
import de.apollon.domain.altdaten.Altperson;
import de.apollon.domain.altdaten.Altrekorde;
import de.apollon.domain.altdaten.Altturnier;
import de.apollon.domain.altdaten.Altturnier.Starter;
import de.apollon.domain.altdaten.Altvergleich;
import de.apollon.domain.altdaten.Altzeile;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.rekord.Rekordebene;
import de.apollon.server.rekord.RekordService;
import de.apollon.server.sicherung.ZurueckspielService;
import de.apollon.server.stamm.Schuetze;
import de.apollon.server.stamm.SchuetzeRepository;
import de.apollon.server.stamm.Verein;
import de.apollon.server.stamm.VereinRepository;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Altes Apollon einlesen (14 M15, docs/15_Import_mdb.md): Dateien lesen, Probelauf mit Bericht, dann alles oder nichts
 * übernehmen, in der Reihenfolge Vereine, Schützen, Rekorde, Turnier.
 * <p>
 * Die Datei selbst liegt nur zum Lesen kurz im Datenordner und wird danach gelöscht. Der gelesene Inhalt bleibt bis zur
 * Übernahme im Speicher, in der Datenbank steht über den Import kein Name (04 Nr. 67).
 */
@Service
public class AltImportService {

    /** @param neueSchuetzen Schlüssel der Fragen, bei denen es nicht dieselbe Person ist */
    public record Angaben(String kennung, Map<String, String> namen, List<String> neueSchuetzen, RekordAngabe rekorde,
                          TurnierAngabe turnier) {
    }

    /**
     * @param runden  Nummer des Rekords zu seiner Runde, wo das Büro sie geändert hat
     * @param auswahl Nummern der Rekorde, die mitkommen. null = alle ohne Frage
     */
    public record RekordAngabe(Rekordebene ebene, String gebiet, Map<Integer, Turniertyp> runden, List<Integer> auswahl) {
    }

    /** @param ebene null = keine Meisterschaft */
    public record TurnierAngabe(boolean uebernehmen, String name, String ort, String veranstalter, LocalDate datum,
                                Turniertyp runde, Ebene ebene) {
    }

    public record Frage(String schluessel, String datei, String stamm, boolean gleich) {
    }

    public record RekordZeile(int nr, String klasse, boolean mannschaft, Turniertyp runde, int ringe, String inhaber,
                              String verein, String ort, LocalDate datum, String frage, String bemerkung, String fehler,
                              boolean vorhanden, boolean gewaehlt) {
    }

    public record RekordTeil(Rekordebene ebene, String gebiet, List<RekordZeile> zeilen, int platzhalterEinzel,
                             int platzhalterMannschaft) {
    }

    public record Abweichung(String name, int ringe, Integer platzAlt, Integer platzNeu, String grund) {
    }

    public record KlasseTeil(String name, int teilnehmer, List<Abweichung> abweichungen) {
    }

    public record GruppeTeil(int nummer, LocalDate datum, LocalTime uhrzeit, int teilnehmer) {
    }

    /**
     * @param hindernis warum es sich nicht übernehmen lässt, null = geht
     * @param aehnlich  gleicher Name und Tag wie ein vorhandenes Turnier, dann ist es nicht vorgewählt
     */
    public record TurnierTeil(TurnierAngabe angabe, int durchgaenge, List<GruppeTeil> startgruppen, int teilnehmer,
                              int mannschaften, List<KlasseTeil> klassen, String hindernis, String aehnlich) {
    }

    /**
     * Der Probelauf.
     *
     * @param schonEingelesen Satz, wenn genau diese Dateien schon übernommen wurden, sonst null
     * @param ohneKomma       Namen, die das Büro als „Nachname, Vorname“ ergänzen kann
     * @param neu             ob es überhaupt etwas zu übernehmen gibt
     */
    public record Vorschau(String kennung, List<String> dateien, String schonEingelesen, List<String> vereineNeu,
                           int vereineVorhanden, List<String> schuetzenNeu, int schuetzenVorhanden, List<Frage> fragen,
                           List<String> ohneKomma, RekordTeil rekorde, TurnierTeil turnier, List<Altmeldung> meldungen,
                           boolean neu) {
    }

    /** @param sicherung Name der Sicherung von vorher, null bei Datenbank im Speicher */
    public record Uebernahme(int vereine, int schuetzen, int rekorde, int rekordeVorhanden, Long turnierId, String turnier,
                             String sicherung) {
    }

    /** Die zuletzt gelesenen Dateien. Einer genügt, eingelesen wird nur am Laptop. */
    private record Gelesen(String kennung, Altbestand bestand, List<String> dateien, String fingerabdruck) {
    }

    private record Plan(AltAbgleich abgleich, Altturnier turnier, String turnierAbdruck,
                        List<RekordService.Eintrag> rekorde, Vorschau vorschau) {
    }

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    static final String ORDNER = "einlesen";

    private final VereinRepository vereine;
    private final SchuetzeRepository schuetzen;
    private final TurnierRepository turniere;
    private final RekordService rekorde;
    private final AltTurnierAnlage anlage;
    private final ZurueckspielService sicherung;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate schreiben;
    private final TransactionTemplate lesen;
    private final Path ordner;
    private final boolean mitSicherung;
    private Gelesen gelesen;

    AltImportService(VereinRepository vereine, SchuetzeRepository schuetzen, TurnierRepository turniere, RekordService rekorde,
                     AltTurnierAnlage anlage, ZurueckspielService sicherung, JdbcTemplate jdbc, PlatformTransactionManager tm,
                     @Value("${apollon.datenverzeichnis}") String daten, @Value("${spring.datasource.url}") String url) {
        this.vereine = vereine;
        this.schuetzen = schuetzen;
        this.turniere = turniere;
        this.rekorde = rekorde;
        this.anlage = anlage;
        this.sicherung = sicherung;
        this.jdbc = jdbc;
        this.schreiben = new TransactionTemplate(tm);
        this.lesen = new TransactionTemplate(tm);
        this.lesen.setReadOnly(true);
        this.ordner = Path.of(daten).resolve(ORDNER);
        this.mitSicherung = !url.contains(":mem:");
    }

    // ------------------------------------------------------------------ Lesen

    /** Liest eine oder mehrere Dateien desselben alten Apollon und zeigt, was daraus würde. */
    public synchronized Vorschau pruefen(List<MultipartFile> dateien) throws IOException {
        Altbestand b = new Altbestand();
        List<String> namen = new ArrayList<>();
        TreeSet<String> summen = new TreeSet<>();
        Files.createDirectories(ordner);
        for (MultipartFile m : dateien) {
            String name = m.getOriginalFilename() == null ? "Datei" : m.getOriginalFilename().replaceAll(".*[/\\\\]", "");
            Path kopie = ordner.resolve(UUID.randomUUID() + ".kopie");
            try {
                m.transferTo(kopie.toAbsolutePath());
                // Dieselbe Datei zweimal gewählt
                if (!summen.add(sha(Files.readAllBytes(kopie)))) continue;
                AltLeser.lies(kopie, name, b);
                namen.add(name);
            } finally {
                Files.deleteIfExists(kopie);
            }
        }
        gelesen = new Gelesen(UUID.randomUUID().toString(), b, List.copyOf(namen),
                sha(String.join("|", summen).getBytes(StandardCharsets.UTF_8)));
        return vorschau(new Angaben(gelesen.kennung(), null, null, null, null));
    }

    public synchronized Vorschau vorschau(Angaben a) {
        Gelesen g = geprueft(a);
        return lesen.execute(s -> plan(g, a).vorschau());
    }

    private Gelesen geprueft(Angaben a) {
        if (gelesen == null || !gelesen.kennung().equals(a.kennung())) {
            throw new IllegalArgumentException("Die gelesene Datei ist nicht mehr da. Bitte noch einmal wählen.");
        }
        return gelesen;
    }

    // ------------------------------------------------------------------ Übernehmen

    public synchronized Uebernahme uebernehmen(Angaben a) {
        Gelesen g = geprueft(a);
        String datei = sichern();
        Uebernahme u = schreiben.execute(s -> uebernehmen(g, a, datei));
        gelesen = null;
        return u;
    }

    private String sichern() {
        if (!mitSicherung) return null;
        try {
            return sicherung.sichern("vor-altes-apollon").getFileName().toString();
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("Vor dem Einlesen konnte nicht gesichert werden. Es wurde nichts geändert. "
                    + "Ist auf dem Laptop noch genug Platz?", e);
        }
    }

    private Uebernahme uebernehmen(Gelesen g, Angaben a, String datei) {
        Plan p = plan(g, a);
        if (!p.vorschau().neu()) throw new IllegalArgumentException("Es gibt nichts zu übernehmen. Alles steht schon in Apollon oder ist abgewählt.");

        int neueVereine = 0;
        for (AltAbgleich.VereinFund f : p.abgleich().vereine.values()) {
            if (f.stamm != null) continue;
            Verein v = new Verein(f.name);
            v.aendern(f.name, f.nummer, f.verband);
            f.stamm = vereine.save(v);
            neueVereine++;
        }
        int neueSchuetzen = 0;
        for (AltAbgleich.PersonFund f : p.abgleich().personen) {
            if (f.stamm != null) continue;
            Altperson x = f.person;
            Schuetze s = new Schuetze(x.vorname(), x.nachname(), x.geschlecht());
            s.setGeburtsdatum(x.geburtsdatum());
            s.setPassnummer(x.passnummer());
            AltAbgleich.VereinFund v = p.abgleich().verein(x);
            if (v != null) s.setVerein(v.stamm);
            f.stamm = schuetzen.save(s);
            neueSchuetzen++;
        }
        RekordService.Uebernahme r = p.rekorde().isEmpty() ? new RekordService.Uebernahme(0, 0) : rekorde.uebernehmen(p.rekorde());

        Long turnierId = null;
        String name = null;
        TurnierTeil tt = p.vorschau().turnier();
        if (tt != null && tt.angabe().uebernehmen()) {
            if (tt.hindernis() != null) throw new IllegalArgumentException(tt.hindernis());
            Map<Starter, Schuetze> jeStarter = new HashMap<>();
            for (Starter s : p.turnier().starter()) jeStarter.put(s, p.abgleich().person(s.person()).stamm);
            turnierId = anlage.anlegen(p.turnier(), tt.angabe(), jeStarter);
            name = tt.angabe().name().trim();
            for (Starter s : p.turnier().starter()) {
                Schuetze x = jeStarter.get(s);
                // Ein altes Turnier überschreibt nie den Bogen eines neueren Starts und blendet niemanden wieder ein
                LocalDate am = turniere.findById(turnierId).orElseThrow().getDatum();
                if (!x.isAusgeblendet() && (x.getZuletztAm() == null || x.getZuletztAm().isBefore(am))) x.gestartet(s.person().bogen(), am);
            }
        }
        jdbc.update("INSERT INTO alt_import (zeitpunkt, dateien, fingerabdruck, turnier_fingerabdruck, turnier_id, vereine, schuetzen, rekorde) VALUES (?,?,?,?,?,?,?,?)",
                LocalDateTime.now(), kurz(String.join(", ", g.dateien())), g.fingerabdruck(), turnierId == null ? null : p.turnierAbdruck(),
                turnierId, neueVereine, neueSchuetzen, r.neu());
        return new Uebernahme(neueVereine, neueSchuetzen, r.neu(), r.vorhanden(), turnierId, name, datei);
    }

    // ------------------------------------------------------------------ Probelauf

    private Plan plan(Gelesen g, Angaben a) {
        Altbestand b = g.bestand();
        List<Altmeldung> meldungen = new ArrayList<>();
        Map<String, String> namen = new HashMap<>();
        if (a.namen() != null) a.namen().forEach((k, v) -> { if (v != null && !v.isBlank()) namen.put(k, v); });

        Altperson.Namensliste liste = Altperson.lies(b, namen, meldungen);
        Turniertyp ausDatei = Altturnier.typ(b).orElse(null);
        Turniertyp typ = a.turnier() != null && a.turnier().runde() != null ? a.turnier().runde() : ausDatei == null ? Turniertyp.HALLE : ausDatei;
        Altturnier turnier = Altturnier.lies(b, typ, namen, meldungen);
        if (turnier != null && ausDatei == null) {
            meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, "Die Datei nennt keine Runde. Bitte wählen, ob in der Halle, im Freien, im Feld oder 3D geschossen wurde."));
        }

        List<String> ohneKomma = new ArrayList<>(liste.ohneKomma());
        List<Altperson> personen = new ArrayList<>(liste.personen());
        if (turnier != null) {
            turnier.ohneKomma().stream().filter(n -> !ohneKomma.contains(n)).forEach(ohneKomma::add);
            turnier.starter().forEach(s -> personen.add(s.person()));
        }
        ohneKomma.forEach(n -> meldungen.add(Altmeldung.fehlt(turnier != null && turnier.ohneKomma().contains(n) ? Bereich.TURNIER : Bereich.SCHUETZEN,
                n + ": Der Name steht nicht als „Nachname, Vorname“ in der Datei.")));

        Set<String> verbaende = new HashSet<>(jdbc.queryForList("SELECT kuerzel FROM landesverband", String.class));
        AltAbgleich ab = new AltAbgleich(b, personen, vereine.findAll(), schuetzen.findAll(), verbaende,
                a.neueSchuetzen() == null ? Set.of() : Set.copyOf(a.neueSchuetzen()), meldungen);

        List<RekordService.Eintrag> eintraege = new ArrayList<>();
        RekordTeil rt = rekorde(b, a.rekorde(), eintraege, meldungen);
        String abdruck = turnier == null ? null : abdruck(b);
        TurnierTeil tt = turnier == null ? null : turnier(turnier, a.turnier(), abdruck, meldungen);

        if (b.tabelle("Rekorde").isEmpty() && personen.isEmpty() && turnier == null && ab.vereine.isEmpty()) {
            meldungen.add(Altmeldung.hinweis(Bereich.DATEI, "In der Datei stehen keine Rekorde, keine Namen und kein Turnier. Alte Turniere liegen im Ordner Archivfiles neben dem alten Apollon."));
        } else if (turnier == null) {
            meldungen.add(Altmeldung.hinweis(Bereich.DATEI, "In der Datei steht kein Turnier mit Teilnehmern. Alte Turniere liegen im Ordner Archivfiles neben dem alten Apollon."));
        }

        List<String> vNeu = ab.vereine.values().stream().filter(f -> f.stamm == null).map(f -> f.name).sorted().toList();
        List<String> sNeu = ab.personen.stream().filter(f -> f.stamm == null).map(f -> anzeige(f.person)).sorted().toList();
        List<Frage> fragen = ab.personen.stream().filter(f -> f.frage != null)
                .map(f -> new Frage(f.schluessel(), anzeige(f.person), anzeige(f.frage), f.stamm != null)).toList();
        boolean neu = !vNeu.isEmpty() || !sNeu.isEmpty() || !eintraege.isEmpty() || (tt != null && tt.angabe().uebernehmen());
        Vorschau v = new Vorschau(g.kennung(), g.dateien(), schonEingelesen(g), vNeu, ab.vereine.size() - vNeu.size(), sNeu,
                ab.personen.size() - sNeu.size(), fragen, ohneKomma, rt, tt, meldungen.stream().distinct().toList(), neu);
        return new Plan(ab, turnier, abdruck, eintraege, v);
    }

    private String schonEingelesen(Gelesen g) {
        return jdbc.query("SELECT MAX(zeitpunkt) FROM alt_import WHERE fingerabdruck = ?", rs -> {
            rs.next();
            var z = rs.getTimestamp(1);
            return z == null ? null : "Genau diese Datei wurde schon am " + TAG.format(z.toLocalDateTime()) + " eingelesen. Was schon da ist, kommt nicht noch einmal.";
        }, g.fingerabdruck());
    }

    private RekordTeil rekorde(Altbestand b, RekordAngabe a, List<RekordService.Eintrag> eintraege, List<Altmeldung> meldungen) {
        if (b.tabelle("Rekorde").isEmpty()) return null;
        Altrekorde.Ergebnis alt = Altrekorde.lies(b);
        // Handbuch 13.1: Die Tabelle enthält die Deutschen Rekorde
        Rekordebene ebene = a == null || a.ebene() == null ? Rekordebene.DEUTSCH : a.ebene();
        String gebiet = a == null || a.gebiet() == null || a.gebiet().isBlank() ? null : a.gebiet().trim();
        Map<Integer, RekordService.Eintrag> moeglich = new java.util.LinkedHashMap<>();
        Map<Integer, String> fehler = new HashMap<>();
        Map<Integer, Turniertyp> runden = new HashMap<>();
        for (Altrekorde.Rekord r : alt.rekorde()) {
            Turniertyp runde = a == null || a.runden() == null ? r.runde() : a.runden().getOrDefault(r.nr(), r.runde());
            runden.put(r.nr(), runde);
            if (r.klasse() == null) {
                fehler.put(r.nr(), "Diese Klasse gibt es in Apollon Neu nicht.");
                meldungen.add(Altmeldung.fehlt(Bereich.REKORDE, "Rekord " + r.nr() + ", " + r.klassenname() + ", " + r.ringe() + " Ringe: Diese Klasse gibt es in Apollon Neu nicht."));
                continue;
            }
            int hoechstens = Altklasse.hoechstens(runde, r.klasse().art());
            if (r.ringe() > hoechstens) {
                fehler.put(r.nr(), "In dieser Runde sind höchstens " + hoechstens + " Ringe möglich.");
                meldungen.add(Altmeldung.fehlt(Bereich.REKORDE, "Rekord " + r.nr() + ", " + r.klassenname() + ": " + r.ringe() + " Ringe, möglich sind höchstens " + hoechstens + "."));
                continue;
            }
            Klassenkennung k = r.klasse().kennung();
            moeglich.put(r.nr(), new RekordService.Eintrag(Regelwerk.DSB.name(), runde.name(), runde.standardDistanzen(), k.bogenklasse(),
                    k.altersgruppe(), k.geschlecht().name(), r.klasse().art() != Altklasse.Art.EINZEL, ebene.name(), gebiet, r.ringe(),
                    r.inhaber(), r.verein(), r.ort(), r.datum(), null));
        }
        // Ohne Gebiet lässt sich noch nicht vergleichen, die Übernahme fragt dann danach
        Set<Integer> da = new HashSet<>();
        if (!ebene.mitGebiet() || gebiet != null) {
            List<Integer> nummern = List.copyOf(moeglich.keySet());
            List<Boolean> v = rekorde.vorhanden(List.copyOf(moeglich.values()));
            for (int i = 0; i < nummern.size(); i++) if (v.get(i)) da.add(nummern.get(i));
        }
        List<RekordZeile> zeilen = new ArrayList<>();
        for (Altrekorde.Rekord r : alt.rekorde()) {
            boolean gewaehlt = moeglich.containsKey(r.nr()) && !da.contains(r.nr())
                    && (a == null || a.auswahl() == null ? r.frage() == null : a.auswahl().contains(r.nr()));
            if (gewaehlt) eintraege.add(moeglich.get(r.nr()));
            else if (moeglich.containsKey(r.nr()) && !da.contains(r.nr())) {
                meldungen.add(Altmeldung.fehlt(Bereich.REKORDE, "Rekord " + r.nr() + ", " + r.klassenname() + ", " + r.ringe() + " Ringe, " + r.inhaber() + ": nicht ausgewählt." + (r.frage() == null ? "" : " " + r.frage())));
            }
            zeilen.add(new RekordZeile(r.nr(), r.klassenname(), r.klasse() != null && r.klasse().art() != Altklasse.Art.EINZEL, runden.get(r.nr()),
                    r.ringe(), r.inhaber(), r.verein(), r.ort(), r.datum(), r.frage(), r.bemerkung(), fehler.get(r.nr()), da.contains(r.nr()), gewaehlt));
        }
        if (alt.platzhalterEinzel() + alt.platzhalterMannschaft() > 0) {
            meldungen.add(Altmeldung.fehlt(Bereich.REKORDE, "Platzhalter ohne Inhaber: " + alt.platzhalterEinzel() + " Einzel und "
                    + alt.platzhalterMannschaft() + " Mannschaft."));
        }
        return new RekordTeil(ebene, gebiet, zeilen, alt.platzhalterEinzel(), alt.platzhalterMannschaft());
    }

    private TurnierTeil turnier(Altturnier t, TurnierAngabe a, String abdruck, List<Altmeldung> meldungen) {
        Altturnier.Vorschlag v = t.vorschlag();
        String name = a == null ? v.name() : a.name();
        LocalDate datum = a == null ? v.datum() : a.datum();
        String hindernis = jdbc.query("SELECT t.name, t.datum FROM alt_import i JOIN turnier t ON t.id = i.turnier_id WHERE i.turnier_fingerabdruck = ? ORDER BY i.id DESC",
                rs -> rs.next() ? "Dieses Turnier ist schon eingelesen: „" + rs.getString(1) + "“ vom " + TAG.format(rs.getDate(2).toLocalDate()) + "." : null, abdruck);
        if (hindernis == null) hindernis = t.hindernis();
        if (hindernis == null && t.starter().isEmpty()) hindernis = "Kein Teilnehmer lässt sich übernehmen. Die Gründe stehen im Bericht.";
        String aehnlich = hindernis != null || name == null || datum == null ? null
                : jdbc.query("SELECT name FROM turnier WHERE LOWER(name) = LOWER(?) AND datum = ?",
                rs -> rs.next() ? "Es gibt schon ein Turnier „" + rs.getString(1) + "“ am selben Tag. Ist es wirklich ein anderes?" : null, name.trim(), datum);
        boolean uebernehmen = hindernis == null && (a == null ? aehnlich == null : a.uebernehmen());
        TurnierAngabe angabe = a == null ? new TurnierAngabe(uebernehmen, name, v.ort(), v.veranstalter(), datum, t.typ(), v.ebene())
                : new TurnierAngabe(uebernehmen, a.name(), a.ort(), a.veranstalter(), a.datum(), t.typ(), a.ebene());

        meldungen.addAll(Altabgleich.mannschaften(t.teams()));
        meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, "Finalrunden stehen nicht in den Dateien des alten Apollon. Es kommen die Ergebnisse der Qualifikation."));
        if (hindernis != null) meldungen.add(Altmeldung.fehlt(Bereich.TURNIER, hindernis));

        var regeln = Regelwerk.DSB.definition();
        List<KlasseTeil> klassen = new ArrayList<>();
        Altvergleich.vergleiche(t.typ(), t.starter()).forEach((k, plaetze) -> {
            List<Abweichung> anders = plaetze.stream().filter(p -> !p.gleich()).map(p -> new Abweichung(p.starter().person().name(),
                    p.starter().summe().ringe(), p.platzAlt(), p.platzNeu(), p.grund())).toList();
            klassen.add(new KlasseTeil(regeln.klasse(regeln.runde(t.typ().name()), k).name(), plaetze.size(), anders));
        });
        List<GruppeTeil> gruppen = t.startgruppen().stream().map(s -> new GruppeTeil(s.nummer(), s.datum(), s.uhrzeit(),
                (int) t.starter().stream().filter(x -> x.gruppe() == s.nummer()).count())).toList();
        return new TurnierTeil(angabe, t.distanzen(), gruppen, t.starter().size(), t.teams().size(), klassen, hindernis, aehnlich);
    }

    /**
     * Fingerabdruck des Turniers, unabhängig von der Datei: Dasselbe Turnier aus Datenbank und Archiv ist dasselbe. Name
     * und Runde gehören nicht dazu, die ändert das Büro.
     */
    private static String abdruck(Altbestand b) {
        TreeSet<String> zeilen = new TreeSet<>();
        for (int n = 1; n <= 6; n++) {
            int gruppe = n;
            boolean leer = true;
            for (Altzeile z : b.tabelle("eGruppe" + n)) {
                if (z.text("Name") == null) continue;
                zeilen.add(zeile(gruppe, z));
                leer = false;
            }
            if (leer) b.tabelle("Grundtabelle").stream().filter(z -> z.text("Name") != null && z.zahl("Gruppe") == gruppe).forEach(z -> zeilen.add(zeile(gruppe, z)));
        }
        return sha(String.join("\n", zeilen).getBytes(StandardCharsets.UTF_8));
    }

    private static String zeile(int gruppe, Altzeile z) {
        StringBuilder sb = new StringBuilder(gruppe + "|" + z.text("Start_Nr") + "|" + z.text("Name") + "|" + z.zahl("Klasse"));
        for (int d = 1; d <= 4; d++) sb.append('|').append(z.zahl("Ring" + d)).append('|').append(z.zahl("Zehn" + d)).append('|').append(z.zahl("Neun" + d));
        return sb.toString();
    }

    private static String anzeige(Altperson p) {
        return anzeige(p.nachname(), p.vorname(), p.verein(), p.geburtsdatum());
    }

    private static String anzeige(Schuetze s) {
        return anzeige(s.getNachname(), s.getVorname(), s.vereinsname(), s.getGeburtsdatum());
    }

    private static String anzeige(String nachname, String vorname, String verein, LocalDate geburt) {
        return nachname + ", " + vorname + (verein == null ? "" : ", " + verein) + (geburt == null ? ", ohne Geburtsdatum" : ", geboren " + TAG.format(geburt));
    }

    private static String kurz(String s) {
        return s.length() <= 500 ? s : s.substring(0, 500);
    }

    private static String sha(byte[] daten) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(daten));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
